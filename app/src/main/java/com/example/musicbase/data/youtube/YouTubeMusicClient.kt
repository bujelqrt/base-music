package com.example.musicbase.data.youtube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

class YouTubeMusicClient(
    private val timeoutMs: Int = DEFAULT_TIMEOUT_MS,
) {
    private data class CachedSession(
        val session: YouTubeSession,
        val harvestedAtMs: Long,
    )

    private data class SessionLookup(
        val session: YouTubeSession,
        val fromCache: Boolean,
    )

    private sealed interface PlayerOutcome {
        data class Success(
            val payload: JSONObject,
            val streams: List<YouTubeAudioStream>,
        ) : PlayerOutcome

        data class Failure(
            val reason: String,
            val isBotCheck: Boolean = false,
        ) : PlayerOutcome
    }

    @Volatile
    private var cachedSession: CachedSession? = null

    suspend fun resolve(input: String): YouTubeTrackResult = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val raw = input.trim()
        if (raw.isEmpty()) {
            throw YouTubeMusicException("Input tidak boleh kosong")
        }

        var lookup = getOrHarvestSession(forceRefresh = false)
        var session = lookup.session
        var videoId = YouTubeMusicParser.extractVideoId(raw)
        var searched = false

        if (videoId == null) {
            videoId = try {
                searchVideoId(session, raw)
            } catch (firstError: YouTubeMusicException) {
                if (!lookup.fromCache) throw firstError
                lookup = getOrHarvestSession(forceRefresh = true)
                session = lookup.session
                searchVideoId(session, raw)
            }
            searched = true
        }

        var outcome = fetchPlayer(session, videoId)
        if (outcome is PlayerOutcome.Failure && outcome.isBotCheck) {
            lookup = getOrHarvestSession(forceRefresh = true)
            session = lookup.session
            outcome = fetchPlayer(session, videoId)
        }

        val success = when (outcome) {
            is PlayerOutcome.Success -> outcome
            is PlayerOutcome.Failure -> {
                val target = if (searched) raw else videoId
                throw YouTubeMusicException("YouTube player ${outcome.reason} untuk: $target")
            }
        }

        val audio = success.streams
        val best = audio.firstOrNull()
            ?: throw YouTubeMusicException("Tidak ada URL audio langsung yang tersedia untuk: $videoId")

        val videoDetails = success.payload.optJSONObject("videoDetails") ?: JSONObject()
        val microformat = success.payload
            .optJSONObject("microformat")
            ?.optJSONObject("playerMicroformatRenderer")
            ?: JSONObject()

        val thumbs = videoDetails
            .optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        val thumbnail = extractLastThumbnailUrl(thumbs)
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val durationSec = videoDetails.optNonNullString("lengthSeconds").toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val views = videoDetails.optNonNullString("viewCount").toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val title = videoDetails.optNonNullString("title").trim().ifEmpty { "-" }
        val artist = videoDetails.optNonNullString("author").trim()
            .ifEmpty { microformat.optNonNullString("ownerChannelName").trim() }
            .ifEmpty { "-" }
        val channelId = videoDetails.optNonNullString("channelId").trim()
        val published = microformat.optNonNullString("publishDate").trim().take(10)
        val category = microformat.optNonNullString("category").trim()

        YouTubeTrackResult(
            id = videoId,
            title = title,
            artist = artist,
            channelId = channelId,
            duration = YouTubeMusicParser.formatSecondsDuration(durationSec),
            durationSec = durationSec,
            views = views,
            published = published,
            category = category,
            thumbnail = thumbnail,
            permalink = "https://music.youtube.com/watch?v=$videoId",
            searched = if (searched) raw else null,
            audio = audio,
            best = best,
            elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L),
        )
    }

    private fun getOrHarvestSession(forceRefresh: Boolean): SessionLookup {
        val now = System.currentTimeMillis()
        val current = cachedSession
        if (!forceRefresh && current != null && (now - current.harvestedAtMs) < SESSION_TTL_MS) {
            return SessionLookup(session = current.session, fromCache = true)
        }
        val fresh = harvestSession()
        cachedSession = CachedSession(fresh, now)
        return SessionLookup(session = fresh, fromCache = false)
    }

    private fun harvestSession(): YouTubeSession {
        val conn = openConnection(WATCH_URL, method = "GET")
        try {
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept-Language", "en-US,en;q=0.9")

            val code = conn.responseCode
            if (code !in 200..299) {
                throw YouTubeMusicException("YouTube session harvest gagal: HTTP $code")
            }

            val setCookies = conn.headerFields.entries
                .filter { (key, _) -> key != null && key.equals("set-cookie", ignoreCase = true) }
                .flatMap { (_, values) -> values }
            val cookie = YouTubeMusicParser.extractVisitorCookie(setCookies)

            val html = readBody(conn)
            val visitorData = YouTubeMusicParser.extractVisitorData(html)
                ?: throw YouTubeMusicException("YouTube session harvest gagal: visitorData tidak ditemukan")

            return YouTubeSession(visitorData = visitorData, cookie = cookie)
        } catch (e: IOException) {
            throw YouTubeMusicException("YouTube session harvest network: ${e.message ?: e}", e)
        } finally {
            conn.disconnect()
        }
    }

    private fun searchVideoId(session: YouTubeSession, query: String): String {
        val requestBody = JSONObject().apply {
            put("query", query)
            put("context", buildContextJson(session.visitorData))
        }

        val responseText = postInnerTube(SEARCH_URL, session, requestBody)
        val json = try {
            JSONObject(responseText)
        } catch (e: Exception) {
            throw YouTubeMusicException("YouTube search respons tidak valid", e)
        }

        return findVideoId(json)
            ?: throw YouTubeMusicException("YouTube search tidak menemukan hasil untuk: $query")
    }

    private fun fetchPlayer(session: YouTubeSession, videoId: String): PlayerOutcome {
        val requestBody = JSONObject().apply {
            put("videoId", videoId)
            put("racyCheckOk", true)
            put("contentCheckOk", true)
            put("context", buildContextJson(session.visitorData))
        }

        val responseText = try {
            postInnerTube(PLAYER_URL, session, requestBody)
        } catch (e: YouTubeMusicException) {
            return PlayerOutcome.Failure(reason = e.message ?: "network error")
        }

        val json = try {
            JSONObject(responseText)
        } catch (_: Exception) {
            return PlayerOutcome.Failure(reason = "respons player tidak valid")
        }

        val playabilityStatus = json.optJSONObject("playabilityStatus") ?: JSONObject()
        val status = playabilityStatus.optNonNullString("status")
        if (status != "OK") {
            val reason = playabilityStatus.optNonNullString("reason").take(80)
            return PlayerOutcome.Failure(
                reason = "$status: $reason",
                isBotCheck = YouTubeMusicParser.isBotCheckError(status, reason),
            )
        }

        val adaptiveFormats = json
            .optJSONObject("streamingData")
            ?.optJSONArray("adaptiveFormats")
            ?: return PlayerOutcome.Failure(reason = "tidak ada format audio")

        val rawFormats = buildList(adaptiveFormats.length()) {
            for (i in 0 until adaptiveFormats.length()) {
                val item = adaptiveFormats.optJSONObject(i) ?: continue
                val mimeType = item.optNonNullString("mimeType")
                if (!mimeType.startsWith("audio/")) continue
                add(
                    RawAudioFormat(
                        url = item.optNonNullString("url"),
                        mimeType = mimeType,
                        audioBitrate = item.optNonNullString("audioBitrate").toIntOrNull(),
                        bitrate = item.optNonNullString("bitrate").toLongOrNull(),
                        contentLength = item.optNonNullString("contentLength").toLongOrNull(),
                    ),
                )
            }
        }

        val streams = YouTubeMusicParser.selectAudioStreams(rawFormats)
        if (streams.isEmpty()) {
            return PlayerOutcome.Failure(reason = "tidak ada format audio dengan URL langsung")
        }

        return PlayerOutcome.Success(payload = json, streams = streams)
    }

    private fun postInnerTube(
        endpoint: String,
        session: YouTubeSession,
        body: JSONObject,
    ): String {
        val conn = openConnection(endpoint, method = "POST")
        try {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("x-youtube-client-name", CLIENT_NAME_HEADER)
            conn.setRequestProperty("x-youtube-client-version", CLIENT_VERSION)
            conn.setRequestProperty("Origin", ORIGIN)
            conn.setRequestProperty("x-goog-visitor-id", session.visitorData)
            if (session.cookie.isNotEmpty()) {
                conn.setRequestProperty("Cookie", session.cookie)
            }

            val bytes = body.toString().toByteArray(StandardCharsets.UTF_8)
            conn.setFixedLengthStreamingMode(bytes.size)
            conn.outputStream.use { out ->
                out.write(bytes)
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                throw YouTubeMusicException("HTTP $code")
            }

            return readBody(conn)
        } catch (e: IOException) {
            throw YouTubeMusicException("network: ${e.message ?: e}", e)
        } finally {
            conn.disconnect()
        }
    }

    private fun buildContextJson(visitorData: String): JSONObject {
        val client = JSONObject().apply {
            put("clientName", CLIENT_NAME)
            put("clientVersion", CLIENT_VERSION)
            put("deviceMake", DEVICE_MAKE)
            put("deviceModel", DEVICE_MODEL)
            put("userAgent", USER_AGENT)
            put("osName", OS_NAME)
            put("osVersion", OS_VERSION)
            put("hl", HL)
            put("gl", GL)
            put("visitorData", visitorData)
        }
        return JSONObject().apply {
            put("client", client)
        }
    }

    private fun openConnection(url: String, method: String): HttpURLConnection {
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
        }
    }

    private fun readBody(conn: HttpURLConnection): String {
        val stream = conn.inputStream ?: conn.errorStream ?: return ""
        return stream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
    }

    private fun extractLastThumbnailUrl(thumbs: JSONArray?): String? {
        if (thumbs == null || thumbs.length() == 0) return null
        for (i in thumbs.length() - 1 downTo 0) {
            val url = thumbs.optJSONObject(i)?.optNonNullString("url")?.trim()
            if (!url.isNullOrEmpty()) return url
        }
        return null
    }

    private fun findVideoId(node: Any?): String? {
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findVideoId(node.opt(i))?.let { return it }
                }
            }

            is JSONObject -> {
                node.optJSONObject("videoRenderer")
                    ?.optNonNullString("videoId")
                    ?.takeIf { it.isNotBlank() }
                    ?.let { return it }

                node.optJSONObject("videoWithContextRenderer")
                    ?.optNonNullString("videoId")
                    ?.takeIf { it.isNotBlank() }
                    ?.let { return it }

                node.optJSONObject("compactVideoRenderer")?.let { cvr ->
                    val videoId = cvr.optNonNullString("videoId")
                    val isLiveNow = cvr.optBoolean("isLiveNow", false)
                    if (videoId.isNotBlank() && !isLiveNow) return videoId
                }

                node.optJSONObject("lockupViewModel")?.let { lvm ->
                    val contentId = lvm.optNonNullString("contentId")
                    val contentType = lvm.optNonNullString("contentType")
                    if (contentId.isNotBlank() && contentType == "LOCKUP_CONTENT_TYPE_VIDEO") {
                        return contentId
                    }
                }

                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    findVideoId(node.opt(key))?.let { return it }
                }
            }
        }
        return null
    }

    private fun JSONObject.optNonNullString(key: String): String {
        return if (isNull(key)) "" else optString(key, "")
    }

    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"

        private const val WATCH_URL = "https://www.youtube.com/watch"
        private const val SEARCH_URL = "https://www.youtube.com/youtubei/v1/search?prettyPrint=false"
        private const val PLAYER_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
        private const val ORIGIN = "https://www.youtube.com"

        private const val CLIENT_NAME = "VISIONOS"
        private const val CLIENT_NAME_HEADER = "101"
        private const val CLIENT_VERSION = "1.02"
        private const val DEVICE_MAKE = "Apple"
        private const val DEVICE_MODEL = "RealityDevice17,1"
        private const val OS_NAME = "visionOS"
        private const val OS_VERSION = "26.5.23O471"
        private const val HL = "en"
        private const val GL = "US"

        private const val DEFAULT_TIMEOUT_MS = 15_000
        private const val SESSION_TTL_MS = 10L * 60L * 1000L
    }
}
