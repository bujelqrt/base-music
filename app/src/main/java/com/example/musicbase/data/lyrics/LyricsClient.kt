package com.example.musicbase.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

class LyricsClient(
    private val timeoutMs: Int = 10_000,
) {
    private sealed interface CacheEntry {
        data class Found(val lyrics: TrackLyrics) : CacheEntry
        data object Missing : CacheEntry
    }

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    suspend fun fetchLyrics(
        cacheKey: String,
        rawTitle: String,
        rawArtist: String,
        durationSec: Long,
    ): TrackLyrics? = withContext(Dispatchers.IO) {
        when (val cached = cache[cacheKey]) {
            is CacheEntry.Found -> return@withContext cached.lyrics
            is CacheEntry.Missing -> return@withContext null
            null -> Unit
        }

        val (cleanTitle, cleanArtist) = LyricsParser.cleanQueryMetadata(rawTitle, rawArtist)
        if (cleanTitle.isBlank()) {
            cache[cacheKey] = CacheEntry.Missing
            return@withContext null
        }

        // 1. Try LRCLIB exact-match /api/get first (returns duration-matched `lyricsfile` with word-level sync!)
        if (cleanArtist.isNotBlank() && durationSec > 0L) {
            val exactUrl =
                "$GET_ENDPOINT?track_name=${encode(cleanTitle)}&artist_name=${encode(cleanArtist)}&duration=$durationSec"
            val exactCandidate = querySingleCandidate(exactUrl)
            if (exactCandidate != null) {
                val exactLyrics = LyricsParser.pickBestLyrics(
                    candidates = listOf(exactCandidate),
                    expectedDurationSec = durationSec,
                    expectedTitle = cleanTitle,
                    expectedArtist = cleanArtist,
                )
                if (exactLyrics != null && exactLyrics.isSynced) {
                    cache[cacheKey] = CacheEntry.Found(exactLyrics)
                    return@withContext exactLyrics
                }
            }
        }

        // 2. Fallback to /api/search with strict duration + title/artist ranking
        val queries = buildList {
            if (cleanArtist.isNotBlank()) {
                add(
                    "$SEARCH_ENDPOINT?track_name=${encode(cleanTitle)}&artist_name=${encode(cleanArtist)}",
                )
                add("$SEARCH_ENDPOINT?q=${encode("$cleanTitle $cleanArtist")}")
            }
            add("$SEARCH_ENDPOINT?q=${encode(cleanTitle)}")
        }

        for (endpoint in queries) {
            val candidates = queryCandidates(endpoint)
            val best = LyricsParser.pickBestLyrics(
                candidates = candidates,
                expectedDurationSec = durationSec,
                expectedTitle = cleanTitle,
                expectedArtist = cleanArtist,
            )
            if (best != null) {
                cache[cacheKey] = CacheEntry.Found(best)
                return@withContext best
            }
        }

        cache[cacheKey] = CacheEntry.Missing
        null
    }

    private fun querySingleCandidate(endpoint: String): LyricsCandidate? {
        val conn = openJsonConnection(endpoint)
        return try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            parseCandidateObject(JSONObject(body))
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun queryCandidates(endpoint: String): List<LyricsCandidate> {
        val conn = openJsonConnection(endpoint)
        return try {
            if (conn.responseCode !in 200..299) return emptyList()
            val body = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            val array = JSONArray(body)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(parseCandidateObject(obj))
                }
            }
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn.disconnect()
        }
    }

    private fun parseCandidateObject(obj: JSONObject): LyricsCandidate {
        return LyricsCandidate(
            trackName = obj.optCleanString("trackName"),
            artistName = obj.optCleanString("artistName"),
            durationSec = obj.optDouble("duration", 0.0).toLong().coerceAtLeast(0L),
            syncedLyrics = obj.optCleanString("syncedLyrics"),
            plainLyrics = obj.optCleanString("plainLyrics"),
            lyricsFile = obj.optCleanString("lyricsfile"),
        )
    }

    private fun openJsonConnection(endpoint: String): HttpURLConnection {
        return (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", "MusicBase/1.0 (Android)")
            setRequestProperty("Accept", "application/json")
        }
    }

    private fun encode(value: String): String {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.name())
    }

    private fun JSONObject.optCleanString(key: String): String {
        return if (isNull(key)) "" else optString(key, "")
    }

    companion object {
        private const val GET_ENDPOINT = "https://lrclib.net/api/get"
        private const val SEARCH_ENDPOINT = "https://lrclib.net/api/search"
    }
}
