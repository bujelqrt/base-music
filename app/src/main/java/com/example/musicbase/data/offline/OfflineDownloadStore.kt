package com.example.musicbase.data.offline

import android.content.Context
import android.net.Uri
import com.example.musicbase.data.youtube.YouTubeMusicClient
import com.example.musicbase.data.youtube.YouTubeRangeUtils
import com.example.musicbase.data.youtube.YouTubeStreamHeaderRegistry
import com.example.musicbase.data.youtube.YouTubeStreamRequestConfig
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class DownloadedTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationSec: Long,
    val thumbnailUrl: String,
    val fileName: String,
    val sizeBytes: Long,
    val downloadedAtMs: Long,
)

class OfflineDownloadStore(context: Context) {

    private val offlineDir = File(context.applicationContext.filesDir, "offline").apply { mkdirs() }
    private val indexFile = File(offlineDir, "downloads_index.json")

    suspend fun loadAll(): List<DownloadedTrack> = withContext(Dispatchers.IO) {
        if (!indexFile.exists()) return@withContext emptyList()
        try {
            val arr = JSONArray(indexFile.readText(StandardCharsets.UTF_8))
            val valid = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val vid = obj.optClean("videoId")
                    val fileName = obj.optClean("fileName")
                    if (vid.isBlank() || fileName.isBlank()) continue
                    val audioFile = File(offlineDir, fileName)
                    if (!audioFile.exists() || audioFile.length() <= 0L) continue
                    add(
                        DownloadedTrack(
                            videoId = vid,
                            title = obj.optClean("title"),
                            artist = obj.optClean("artist"),
                            durationSec = obj.optLong("durationSec", 0L).coerceAtLeast(0L),
                            thumbnailUrl = obj.optClean("thumbnailUrl"),
                            fileName = fileName,
                            sizeBytes = audioFile.length(),
                            downloadedAtMs = obj.optLong("downloadedAtMs", 0L),
                        ),
                    )
                }
            }
            valid.sortedByDescending { it.downloadedAtMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getLocalAudioFile(videoId: String): File? {
        val safe = sanitizeFileName(videoId)
        val file = File(offlineDir, "$safe.audio")
        return file.takeIf { it.exists() && it.length() > 1024L }
    }

    fun getLocalArtworkUri(videoId: String): Uri? {
        val safe = sanitizeFileName(videoId)
        val file = File(offlineDir, "$safe.jpg")
        return if (file.exists() && file.length() > 0L) Uri.fromFile(file) else null
    }

    suspend fun downloadTrack(
        videoId: String,
        title: String,
        artist: String,
        durationSec: Long,
        thumbnailUrl: String,
        streamUrl: String,
        ext: String,
        expectedBytes: Long,
    ): DownloadedTrack = withContext(Dispatchers.IO) {
        offlineDir.mkdirs()
        val safe = sanitizeFileName(videoId)
        val fileName = "$safe.audio"
        val finalFile = File(offlineDir, fileName)
        val tempFile = File(offlineDir, "$safe.audio.tmp")

        val config = YouTubeStreamHeaderRegistry.configFor(streamUrl)
        val knownTotal = expectedBytes.takeIf { it > 0L }
            ?: config.contentLengthBytes.takeIf { it > 0L }

        try {
            downloadChunkedToFile(
                initialUrl = streamUrl,
                config = config,
                knownTotalBytes = knownTotal,
                targetFile = tempFile,
            )
            if (tempFile.length() <= 1024L) {
                throw IOException("File audio unduhan terlalu kecil atau kosong")
            }
            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        }

        // Best-effort cache artwork locally so offline tracks keep album art in airplane mode
        if (thumbnailUrl.startsWith("http")) {
            try {
                downloadArtworkFile(thumbnailUrl, File(offlineDir, "$safe.jpg"))
            } catch (_: Exception) {
            }
        }

        val entry = DownloadedTrack(
            videoId = videoId,
            title = title,
            artist = artist,
            durationSec = durationSec,
            thumbnailUrl = thumbnailUrl,
            fileName = fileName,
            sizeBytes = finalFile.length(),
            downloadedAtMs = System.currentTimeMillis(),
        )
        val current = loadAll().filter { it.videoId != videoId }
        saveIndex(listOf(entry) + current)
        entry
    }

    suspend fun deleteTrack(videoId: String): List<DownloadedTrack> = withContext(Dispatchers.IO) {
        val safe = sanitizeFileName(videoId)
        File(offlineDir, "$safe.audio").delete()
        File(offlineDir, "$safe.jpg").delete()
        val remaining = loadAll().filter { it.videoId != videoId }
        saveIndex(remaining)
        remaining
    }

    suspend fun clearAll(): List<DownloadedTrack> = withContext(Dispatchers.IO) {
        offlineDir.listFiles()?.forEach { it.delete() }
        emptyList()
    }

    private fun downloadChunkedToFile(
        initialUrl: String,
        config: YouTubeStreamRequestConfig,
        knownTotalBytes: Long?,
        targetFile: File,
    ) {
        var position = 0L
        var totalLength = knownTotalBytes
        var baseUrl = initialUrl
        val buffer = ByteArray(16 * 1024)

        FileOutputStream(targetFile).use { output ->
            while (true) {
                if (totalLength != null && totalLength > 0L && position >= totalLength) break
                val range = YouTubeRangeUtils.computeChunkRange(
                    position = position,
                    requestedRemaining = -1L,
                    totalLength = totalLength,
                    chunkSizeBytes = CHUNK_SIZE_BYTES,
                ) ?: break
                val (start, end) = range
                var chosenConn: HttpURLConnection? = null
                var chosenUrl = baseUrl
                var chosenCode = 0
                var usedQueryMode = config.useQueryRange

                // Sebagian URL googlevideo menolak satu mode range (403). Coba mode lainnya
                // sebelum menyatakan unduhan gagal, supaya URL yang masih valid tetap terpakai.
                for (mode in listOf(config.useQueryRange, !config.useQueryRange).distinct()) {
                    val attemptUrl = if (mode) {
                        YouTubeRangeUtils.appendQueryRange(baseUrl, start, end)
                    } else {
                        baseUrl
                    }
                    val (candidate, resolvedUrl) = openWithRedirects(
                        initialUrl = attemptUrl,
                        config = config,
                        rangeHeader = if (mode) null else "bytes=$start-$end",
                    )
                    val candidateCode = candidate.responseCode
                    if (candidateCode in 200..299 || candidateCode == 416) {
                        chosenConn = candidate
                        chosenUrl = resolvedUrl
                        chosenCode = candidateCode
                        usedQueryMode = mode
                        break
                    }
                    candidate.disconnect()
                    chosenCode = candidateCode
                }
                val conn = chosenConn ?: throw IOException("Unduh gagal: HTTP $chosenCode")
                if (!usedQueryMode) {
                    baseUrl = chosenUrl
                }
                try {
                    val code = chosenCode
                    if (code == 416) break
                    if (code !in 200..299) {
                        throw IOException("Unduh gagal: HTTP $code")
                    }
                    if (code == 200 && start > 0L) {
                        throw IOException("Server mengabaikan Range (HTTP 200)")
                    }
                    if (code == 206) {
                        val parsedTotal = YouTubeRangeUtils.parseContentRangeTotalLength(
                            conn.getHeaderField("Content-Range"),
                        )
                        if (parsedTotal != null) totalLength = parsedTotal
                    }
                    var chunkBytes = 0L
                    conn.inputStream.use { input ->
                        while (true) {
                            val n = input.read(buffer)
                            if (n == -1) break
                            output.write(buffer, 0, n)
                            chunkBytes += n
                            position += n
                        }
                    }
                    if (chunkBytes == 0L) break
                    if (code == 200) {
                        // Server sent full body in one response
                        break
                    }
                    if (totalLength == null && chunkBytes < CHUNK_SIZE_BYTES) {
                        break
                    }
                } finally {
                    conn.disconnect()
                }
            }
            output.flush()
        }
    }

    private fun openWithRedirects(
        initialUrl: String,
        config: YouTubeStreamRequestConfig,
        rangeHeader: String?,
    ): Pair<HttpURLConnection, String> {
        var currentUrl = initialUrl
        for (hop in 0..5) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                instanceFollowRedirects = false
                setRequestProperty("Accept-Encoding", "identity")
                config.headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (rangeHeader != null) setRequestProperty("Range", rangeHeader)
            }
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank() || hop == 5) {
                    throw IOException("Redirect tidak valid saat mengunduh")
                }
                currentUrl = URL(URL(currentUrl), loc).toString()
                continue
            }
            return conn to currentUrl
        }
        throw IOException("Terlalu banyak redirect saat mengunduh")
    }

    private fun downloadArtworkFile(url: String, dest: File) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", YouTubeMusicClient.USER_AGENT)
        }
        try {
            if (conn.responseCode in 200..299) {
                val bytes = conn.inputStream.use { it.readBytes() }
                if (bytes.isNotEmpty()) {
                    dest.writeBytes(bytes)
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun saveIndex(list: List<DownloadedTrack>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("videoId", item.videoId)
                    put("title", item.title)
                    put("artist", item.artist)
                    put("durationSec", item.durationSec)
                    put("thumbnailUrl", item.thumbnailUrl)
                    put("fileName", item.fileName)
                    put("sizeBytes", item.sizeBytes)
                    put("downloadedAtMs", item.downloadedAtMs)
                },
            )
        }
        val tmp = File(offlineDir, "downloads_index.json.tmp")
        tmp.writeText(arr.toString(), StandardCharsets.UTF_8)
        if (!tmp.renameTo(indexFile)) {
            indexFile.writeText(arr.toString(), StandardCharsets.UTF_8)
            tmp.delete()
        }
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64).ifBlank { "track" }
    }

    private fun JSONObject.optClean(key: String): String {
        return if (isNull(key)) "" else optString(key, "")
    }

    companion object {
        private const val CHUNK_SIZE_BYTES = 512L * 1024L
    }
}
