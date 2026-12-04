package com.example.musicbase.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.example.musicbase.data.youtube.YouTubeAudioStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class PlaybackCacheEntry(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationSec: Long,
    val thumbnailUrl: String,
    val cacheKey: String,
    val expectedBytes: Long,
    val cachedAtMs: Long,
)

/**
 * Cache audio streaming 24 jam. Key dibuat stabil per video/kualitas supaya URL googlevideo
 * yang berubah-ubah tetap menunjuk ke isi cache yang sama.
 */
@OptIn(UnstableApi::class)
class PlaybackCache(context: Context) {

    private val appContext = context.applicationContext
    private val cacheDir = File(appContext.cacheDir, "playback-cache").apply { mkdirs() }
    private val indexFile = File(appContext.cacheDir, "playback-cache-index.json")
    private val indexTmpFile = File(appContext.cacheDir, "playback-cache-index.json.tmp")
    private val cache = SimpleCache(cacheDir, LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES))
    private val indexLock = Any()
    private val prefetchLock = Mutex()
    private val cacheBypassed = AtomicBoolean(false)

    private val upstreamDataSourceFactory = YouTubeRangeHttpDataSource.Factory()
    private val cacheKeyFactory = CacheKeyFactory { dataSpec ->
        dataSpec.key ?: dataSpec.uri.toString()
    }

    /**
     * Playback hanya membaca cache. Penulisan dilakukan oleh [prefetch] lewat factory
     * terpisah supaya penutupan data source saat ganti lagu tidak pernah menulis/commit
     * cache di tengah playback.
     */
    private val readOnlyCacheDataSourceFactory = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(upstreamDataSourceFactory)
        .setCacheKeyFactory(cacheKeyFactory)
        .setCacheWriteDataSinkFactory(null)
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    private val writeCacheDataSourceFactory = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(upstreamDataSourceFactory)
        .setCacheKeyFactory(cacheKeyFactory)
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    /**
     * Playback normal memakai cache read-only. Bila Media3 melempar error runtime yang berasal
     * dari cache, [bypassCache] memaksa jalur jaringan murni agar lagu tetap bisa diputar.
     */
    private val networkDataSourceFactory = YouTubeRangeHttpDataSource.Factory()

    val dataSourceFactory: DataSource.Factory = DataSource.Factory {
        if (cacheBypassed.get()) {
            networkDataSourceFactory.createDataSource()
        } else {
            readOnlyCacheDataSourceFactory.createDataSource()
        }
    }

    fun bypassCache() {
        cacheBypassed.set(true)
    }

    fun isCacheBypassed(): Boolean = cacheBypassed.get()

    fun cacheKeyFor(videoId: String, stream: YouTubeAudioStream): String {
        val ext = stream.ext.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "audio" }
        val bitrate = stream.bitrateKbps.coerceAtLeast(0)
        val size = stream.bytes.takeIf { it > 0L }?.let { "-$it" }.orEmpty()
        return "yt-$videoId-$bitrate-$ext$size"
    }

    fun cachedUri(videoId: String): Uri = Uri.parse("musicbase-cache://$videoId")

    suspend fun findPlayable(videoId: String): PlaybackCacheEntry? = withContext(Dispatchers.IO) {
        try {
            synchronized(indexLock) {
                val now = System.currentTimeMillis()
                val entries = readIndexLocked().toMutableList()
                val pruned = pruneExpiredLocked(entries, now)
                val entry = entries.firstOrNull { it.videoId == videoId }
                if (pruned) writeIndexLocked(entries)
                entry?.takeIf {
                    it.expectedBytes > 0L &&
                        cache.isCached(it.cacheKey, 0L, it.expectedBytes)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun recordResolvedTrack(
        videoId: String,
        title: String,
        artist: String,
        durationSec: Long,
        thumbnailUrl: String,
        cacheKey: String,
        expectedBytes: Long,
    ) = withContext(Dispatchers.IO) {
        if (videoId.isBlank() || cacheKey.isBlank() || expectedBytes <= 0L) return@withContext
        try {
            synchronized(indexLock) {
                val now = System.currentTimeMillis()
                val entries = readIndexLocked().toMutableList()
                pruneExpiredLocked(entries, now)
                val oldKeys = entries
                    .filter { it.videoId == videoId }
                    .map { it.cacheKey }
                    .toSet()
                val existing = entries.firstOrNull {
                    it.videoId == videoId && it.cacheKey == cacheKey
                }
                entries.removeAll { it.videoId == videoId }
                entries.add(
                    PlaybackCacheEntry(
                        videoId = videoId,
                        title = title,
                        artist = artist,
                        durationSec = durationSec.coerceAtLeast(0L),
                        thumbnailUrl = thumbnailUrl,
                        cacheKey = cacheKey,
                        expectedBytes = expectedBytes,
                        cachedAtMs = existing?.cachedAtMs ?: now,
                    ),
                )
                writeIndexLocked(entries)
                oldKeys.filter { it != cacheKey }.forEach(::removeCacheKey)
            }
        } catch (_: Exception) {
            // Cache bersifat best-effort; kegagalan index tidak boleh menghentikan playback.
        }
    }

    suspend fun cleanupExpired() = withContext(Dispatchers.IO) {
        try {
            synchronized(indexLock) {
                val now = System.currentTimeMillis()
                val entries = readIndexLocked().toMutableList()
                pruneExpiredLocked(entries, now)
                writeIndexLocked(entries)
                val keepKeys = entries.map { it.cacheKey }.toSet()
                cache.keys.toList()
                    .filter { it !in keepKeys }
                    .forEach(::removeCacheKey)
            }
        } catch (_: Exception) {
        }
    }

    suspend fun prefetch(
        streamUrl: String,
        cacheKey: String,
        expectedBytes: Long,
    ): Boolean = withContext(Dispatchers.IO) {
        if (streamUrl.isBlank() || cacheKey.isBlank() || expectedBytes <= 0L) {
            return@withContext false
        }
        prefetchLock.withLock {
            if (cache.isCached(cacheKey, 0L, expectedBytes)) return@withLock true
            try {
                val dataSource = writeCacheDataSourceFactory.createDataSourceForDownloading()
                val dataSpec = DataSpec.Builder()
                    .setUri(Uri.parse(streamUrl))
                    .setKey(cacheKey)
                    .setLength(expectedBytes)
                    .build()
                CacheWriter(dataSource, dataSpec, null, null).cache()
                cache.isCached(cacheKey, 0L, expectedBytes)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun pruneExpiredLocked(
        entries: MutableList<PlaybackCacheEntry>,
        now: Long,
    ): Boolean {
        val expired = entries.filter { now - it.cachedAtMs > TTL_MS }
        if (expired.isEmpty()) return false
        entries.removeAll(expired.toSet())
        expired.forEach { removeCacheKey(it.cacheKey) }
        return true
    }

    private fun removeCacheKey(cacheKey: String) {
        try {
            if (cache.keys.contains(cacheKey)) {
                cache.removeResource(cacheKey)
            }
        } catch (_: Exception) {
        }
    }

    private fun readIndexLocked(): List<PlaybackCacheEntry> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val array = JSONArray(indexFile.readText(StandardCharsets.UTF_8))
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val videoId = item.optClean("videoId")
                    val cacheKey = item.optClean("cacheKey")
                    val expectedBytes = item.optLong("expectedBytes", 0L)
                    if (videoId.isBlank() || cacheKey.isBlank() || expectedBytes <= 0L) continue
                    add(
                        PlaybackCacheEntry(
                            videoId = videoId,
                            title = item.optClean("title"),
                            artist = item.optClean("artist"),
                            durationSec = item.optLong("durationSec", 0L).coerceAtLeast(0L),
                            thumbnailUrl = item.optClean("thumbnailUrl"),
                            cacheKey = cacheKey,
                            expectedBytes = expectedBytes,
                            cachedAtMs = item.optLong("cachedAtMs", 0L),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeIndexLocked(entries: List<PlaybackCacheEntry>) {
        try {
            val array = JSONArray()
            entries.forEach { item ->
                array.put(
                    JSONObject().apply {
                        put("videoId", item.videoId)
                        put("title", item.title)
                        put("artist", item.artist)
                        put("durationSec", item.durationSec)
                        put("thumbnailUrl", item.thumbnailUrl)
                        put("cacheKey", item.cacheKey)
                        put("expectedBytes", item.expectedBytes)
                        put("cachedAtMs", item.cachedAtMs)
                    },
                )
            }
            indexTmpFile.writeText(array.toString(), StandardCharsets.UTF_8)
            if (!indexTmpFile.renameTo(indexFile)) {
                indexFile.writeText(array.toString(), StandardCharsets.UTF_8)
                indexTmpFile.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun JSONObject.optClean(key: String): String {
        return if (isNull(key)) "" else optString(key, "")
    }

    private companion object {
        const val TTL_MS = 24L * 60L * 60L * 1000L
        const val MAX_CACHE_BYTES = 512L * 1024L * 1024L
    }
}
