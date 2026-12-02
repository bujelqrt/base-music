package com.example.musicbase.data.youtube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

    private data class ShelfSpec(
        val id: String,
        val title: String,
        val query: String,
        val limit: Int,
    )

    private data class PlayerClientProfile(
        val name: String,
        val headerId: String,
        val version: String,
        val userAgent: String,
        val deviceMake: String? = null,
        val deviceModel: String? = null,
        val osName: String,
        val osVersion: String,
        val androidSdkVersion: Int? = null,
    )

    private sealed interface PlayerOutcome {
        data class Success(
            val payload: JSONObject,
            val streams: List<YouTubeAudioStream>,
            val profile: PlayerClientProfile,
        ) : PlayerOutcome

        data class Failure(
            val reason: String,
            val isBotCheck: Boolean = false,
        ) : PlayerOutcome
    }

    @Volatile
    private var cachedSession: CachedSession? = null

    suspend fun loadHomeSections(): List<YouTubeHomeSection> = withContext(Dispatchers.IO) {
        val lookup = getOrHarvestSession(forceRefresh = false)
        val session = lookup.session

        val specs = listOf(
            ShelfSpec(
                id = "quick_picks",
                title = "Pilihan cepat",
                query = "indie indonesia official music video",
                limit = 14,
            ),
            ShelfSpec(
                id = "pop_indonesia",
                title = "Pop Indonesia",
                query = "pop indonesia official music video",
                limit = 14,
            ),
            ShelfSpec(
                id = "global_hits",
                title = "Hits Global",
                query = "pop song official music video vevo",
                limit = 14,
            ),
        )

        val sections = coroutineScope {
            specs.map { spec ->
                async {
                    val items = try {
                        fetchSearchItems(
                            session = session,
                            query = spec.query,
                            limit = spec.limit,
                            shortSongsOnly = true,
                        )
                    } catch (_: Exception) {
                        emptyList()
                    }
                    YouTubeHomeSection(
                        id = spec.id,
                        title = spec.title,
                        items = items,
                    )
                }
            }.awaitAll()
        }.filter { it.items.isNotEmpty() }

        if (sections.isEmpty()) {
            throw YouTubeMusicException("Gagal memuat daftar rekomendasi musik dari YouTube")
        }
        sections
    }

    suspend fun searchTracks(
        query: String,
        limit: Int = 15,
        shortSongsOnly: Boolean = false,
    ): List<YouTubeSearchItem> = withContext(Dispatchers.IO) {
        val raw = query.trim()
        if (raw.isEmpty()) return@withContext emptyList()

        val lookup = getOrHarvestSession(forceRefresh = false)
        try {
            fetchSearchItems(
                session = lookup.session,
                query = raw,
                limit = limit,
                shortSongsOnly = shortSongsOnly,
            )
        } catch (firstError: YouTubeMusicException) {
            if (!lookup.fromCache) throw firstError
            val fresh = getOrHarvestSession(forceRefresh = true)
            fetchSearchItems(
                session = fresh.session,
                query = raw,
                limit = limit,
                shortSongsOnly = shortSongsOnly,
            )
        }
    }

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

        var bestSuccess: PlayerOutcome.Success? = null
        var verifiedStreams: List<YouTubeAudioStream> = emptyList()
        var lastFailureReason = "tidak ada format audio"
        var hasRefreshedForBot = false

        for (profile in PLAYER_PROFILES) {
            var outcome = fetchPlayer(session, videoId, profile)
            if (outcome is PlayerOutcome.Failure && outcome.isBotCheck && !hasRefreshedForBot) {
                hasRefreshedForBot = true
                lookup = getOrHarvestSession(forceRefresh = true)
                session = lookup.session
                outcome = fetchPlayer(session, videoId, profile)
            }

            when (outcome) {
                is PlayerOutcome.Failure -> {
                    lastFailureReason = "${profile.name} ${outcome.reason}"
                }

                is PlayerOutcome.Success -> {
                    if (bestSuccess == null) {
                        bestSuccess = outcome
                    }
                    val working = findWorkingStreams(outcome.streams, session.cookie)
                    if (working.isNotEmpty()) {
                        bestSuccess = outcome
                        verifiedStreams = working
                        break
                    } else {
                        lastFailureReason = "${profile.name} HTTP 403 pada stream audio"
                    }
                }
            }
        }

        val finalSuccess = bestSuccess ?: run {
            val target = if (searched) raw else videoId
            throw YouTubeMusicException("YouTube player $lastFailureReason untuk: $target")
        }

        val audio = if (verifiedStreams.isNotEmpty()) verifiedStreams else finalSuccess.streams
        val best = audio.firstOrNull()
            ?: throw YouTubeMusicException("Tidak ada URL audio langsung yang tersedia untuk: $videoId")

        // Synchronize ExoPlayer's DataSource headers with the winning client profile
        YouTubeStreamHeaderRegistry.update(
            userAgent = best.userAgent,
            cookie = session.cookie,
        )

        val videoDetails = finalSuccess.payload.optJSONObject("videoDetails") ?: JSONObject()
        val microformat = finalSuccess.payload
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

    private fun findWorkingStreams(
        candidates: List<YouTubeAudioStream>,
        cookie: String,
    ): List<YouTubeAudioStream> {
        val working = mutableListOf<YouTubeAudioStream>()
        val probeLimit = candidates.take(4)
        for (stream in probeLimit) {
            if (probeStreamPlayable(stream, cookie)) {
                working.add(stream)
                // Keep remaining candidates behind the verified working stream as fallbacks
                candidates.filterTo(working) { it.url != stream.url }
                return working
            }
        }
        return emptyList()
    }

    private fun probeStreamPlayable(stream: YouTubeAudioStream, cookie: String): Boolean {
        val conn = openConnection(stream.url, method = "GET")
        return try {
            conn.connectTimeout = 6_000
            conn.readTimeout = 6_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", stream.userAgent)
            conn.setRequestProperty("Origin", ORIGIN)
            conn.setRequestProperty("Referer", "$ORIGIN/")
            conn.setRequestProperty("Range", "bytes=0-63")
            if (cookie.isNotBlank()) {
                conn.setRequestProperty("Cookie", cookie)
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                false
            } else {
                val buf = ByteArray(16)
                val read = conn.inputStream.use { it.read(buf) }
                read > 0
            }
        } catch (_: Exception) {
            false
        } finally {
            conn.disconnect()
        }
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

    private fun fetchSearchItems(
        session: YouTubeSession,
        query: String,
        limit: Int,
        shortSongsOnly: Boolean,
    ): List<YouTubeSearchItem> {
        val requestBody = JSONObject().apply {
            put("query", query)
            put("context", buildContextJson(VISIONOS_PROFILE, session.visitorData, gl = "ID"))
        }

        val responseText = postInnerTube(SEARCH_URL, session, VISIONOS_PROFILE, requestBody)
        val json = try {
            JSONObject(responseText)
        } catch (e: Exception) {
            throw YouTubeMusicException("YouTube search respons tidak valid", e)
        }

        val seen = HashSet<String>()
        val collected = mutableListOf<YouTubeSearchItem>()
        collectSearchItems(json, seen, collected)

        val filtered = if (shortSongsOnly) {
            val songsOnly = collected.filter { it.durationSec in 60L..600L }
            if (songsOnly.isNotEmpty()) songsOnly else collected
        } else {
            collected
        }
        return filtered.take(limit.coerceAtLeast(1))
    }

    private fun searchVideoId(session: YouTubeSession, query: String): String {
        val requestBody = JSONObject().apply {
            put("query", query)
            put("context", buildContextJson(VISIONOS_PROFILE, session.visitorData))
        }

        val responseText = postInnerTube(SEARCH_URL, session, VISIONOS_PROFILE, requestBody)
        val json = try {
            JSONObject(responseText)
        } catch (e: Exception) {
            throw YouTubeMusicException("YouTube search respons tidak valid", e)
        }

        return findVideoId(json)
            ?: throw YouTubeMusicException("YouTube search tidak menemukan hasil untuk: $query")
    }

    private fun fetchPlayer(
        session: YouTubeSession,
        videoId: String,
        profile: PlayerClientProfile,
    ): PlayerOutcome {
        val requestBody = JSONObject().apply {
            put("videoId", videoId)
            put("racyCheckOk", true)
            put("contentCheckOk", true)
            put("context", buildContextJson(profile, session.visitorData))
        }

        val responseText = try {
            postInnerTube(PLAYER_URL, session, profile, requestBody)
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

        val streamingData = json.optJSONObject("streamingData")
            ?: return PlayerOutcome.Failure(reason = "tidak ada streamingData")

        val rawFormats = buildList {
            collectRawFormats(streamingData.optJSONArray("adaptiveFormats"), this)
            collectRawFormats(streamingData.optJSONArray("formats"), this)
        }

        val streams = YouTubeMusicParser.selectAudioStreams(
            rawFormats = rawFormats,
            userAgent = profile.userAgent,
            clientTag = profile.name,
        )
        if (streams.isEmpty()) {
            return PlayerOutcome.Failure(reason = "tidak ada format audio dengan URL langsung")
        }

        return PlayerOutcome.Success(payload = json, streams = streams, profile = profile)
    }

    private fun collectRawFormats(array: JSONArray?, out: MutableList<RawAudioFormat>) {
        if (array == null) return
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val mimeType = item.optNonNullString("mimeType")
            val url = item.optNonNullString("url")
            if (url.isBlank() || mimeType.isBlank()) continue
            out.add(
                RawAudioFormat(
                    url = url,
                    mimeType = mimeType,
                    audioBitrate = item.optNonNullString("audioBitrate").toIntOrNull(),
                    bitrate = item.optNonNullString("bitrate").toLongOrNull(),
                    contentLength = item.optNonNullString("contentLength").toLongOrNull(),
                ),
            )
        }
    }

    private fun postInnerTube(
        endpoint: String,
        session: YouTubeSession,
        profile: PlayerClientProfile,
        body: JSONObject,
    ): String {
        val conn = openConnection(endpoint, method = "POST")
        try {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("User-Agent", profile.userAgent)
            conn.setRequestProperty("x-youtube-client-name", profile.headerId)
            conn.setRequestProperty("x-youtube-client-version", profile.version)
            conn.setRequestProperty("Origin", ORIGIN)
            conn.setRequestProperty("Referer", "$ORIGIN/")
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

    private fun buildContextJson(
        profile: PlayerClientProfile,
        visitorData: String,
        gl: String = GL,
    ): JSONObject {
        val client = JSONObject().apply {
            put("clientName", profile.name)
            put("clientVersion", profile.version)
            profile.deviceMake?.let { put("deviceMake", it) }
            profile.deviceModel?.let { put("deviceModel", it) }
            put("userAgent", profile.userAgent)
            put("osName", profile.osName)
            put("osVersion", profile.osVersion)
            profile.androidSdkVersion?.let { put("androidSdkVersion", it) }
            put("hl", HL)
            put("gl", gl)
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

    private fun extractMediumThumbnailUrl(thumbs: JSONArray?, videoId: String): String {
        if (thumbs != null && thumbs.length() > 0) {
            val first = thumbs.optJSONObject(0)?.optNonNullString("url")?.trim()
            if (!first.isNullOrEmpty()) return first
        }
        return "https://i.ytimg.com/vi/$videoId/mqdefault.jpg"
    }

    private fun extractText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optNonNullString("simpleText").trim()
        if (simple.isNotEmpty()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            val part = runs.optJSONObject(i)?.optNonNullString("text").orEmpty()
            sb.append(part)
        }
        return sb.toString().trim()
    }

    private fun parseVideoRenderer(renderer: JSONObject): YouTubeSearchItem? {
        val videoId = renderer.optNonNullString("videoId").trim()
        if (videoId.isEmpty()) return null
        if (renderer.optBoolean("isLiveNow", false)) return null

        val title = extractText(renderer.optJSONObject("title")).ifEmpty { return null }
        val artist = extractText(renderer.optJSONObject("shortBylineText"))
            .ifEmpty { extractText(renderer.optJSONObject("longBylineText")) }
            .ifEmpty { extractText(renderer.optJSONObject("ownerText")) }
            .ifEmpty { "YouTube" }
        val durationText = extractText(renderer.optJSONObject("lengthText"))
        val durationSec = YouTubeMusicParser.parseDurationTextToSeconds(durationText)
        val thumbs = renderer.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val thumbnailUrl = extractMediumThumbnailUrl(thumbs, videoId)

        return YouTubeSearchItem(
            videoId = videoId,
            title = title,
            artist = artist,
            durationText = if (durationSec > 0L) {
                YouTubeMusicParser.formatSecondsDuration(durationSec)
            } else {
                durationText
            },
            durationSec = durationSec,
            thumbnailUrl = thumbnailUrl,
        )
    }

    private fun collectSearchItems(
        node: Any?,
        seen: MutableSet<String>,
        out: MutableList<YouTubeSearchItem>,
    ) {
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectSearchItems(node.opt(i), seen, out)
                }
            }

            is JSONObject -> {
                val renderer = node.optJSONObject("compactVideoRenderer")
                    ?: node.optJSONObject("videoRenderer")
                    ?: node.optJSONObject("videoWithContextRenderer")
                if (renderer != null) {
                    val item = parseVideoRenderer(renderer)
                    if (item != null && seen.add(item.videoId)) {
                        out.add(item)
                    }
                }

                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    collectSearchItems(node.opt(key), seen, out)
                }
            }
        }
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
        private const val HL = "en"
        private const val GL = "US"

        private const val DEFAULT_TIMEOUT_MS = 15_000
        private const val SESSION_TTL_MS = 10L * 60L * 1000L

        private val VISIONOS_PROFILE = PlayerClientProfile(
            name = "VISIONOS",
            headerId = "101",
            version = "1.02",
            userAgent = USER_AGENT,
            deviceMake = "Apple",
            deviceModel = "RealityDevice17,1",
            osName = "visionOS",
            osVersion = "26.5.23O471",
        )

        private val ANDROID_VR_PROFILE = PlayerClientProfile(
            name = "ANDROID_VR",
            headerId = "28",
            version = "1.65.10",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            deviceMake = "Oculus",
            deviceModel = "Quest 3",
            osName = "Android",
            osVersion = "12L",
            androidSdkVersion = 32,
        )

        private val IOS_PROFILE = PlayerClientProfile(
            name = "IOS",
            headerId = "5",
            version = "20.10.4",
            userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.3.2.22D82",
        )

        private val ANDROID_PROFILE = PlayerClientProfile(
            name = "ANDROID",
            headerId = "3",
            version = "20.10.38",
            userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip",
            osName = "Android",
            osVersion = "14",
            androidSdkVersion = 34,
        )

        private val PLAYER_PROFILES = listOf(
            ANDROID_VR_PROFILE,
            VISIONOS_PROFILE,
            IOS_PROFILE,
            ANDROID_PROFILE,
        )
    }
}
