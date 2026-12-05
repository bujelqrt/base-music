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
import java.net.URLEncoder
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
        val sendWebHeaders: Boolean = false,
        val embedUrl: String? = null,
    )

    private data class StreamProbeResult(
        val ok: Boolean,
        val useQueryRange: Boolean = false,
        val contentLengthBytes: Long = -1L,
        val httpCode: Int = 0,
    )

    private data class VerifiedStreamSelection(
        val streams: List<YouTubeAudioStream>,
        val useQueryRange: Boolean,
        val probedContentLength: Long,
        val lastHttpCode: Int,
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

    suspend fun fetchSearchSuggestions(
        query: String,
        limit: Int = 5,
    ): List<String> = withContext(Dispatchers.IO) {
        val raw = query.trim()
        if (raw.isEmpty()) return@withContext emptyList()
        val encoded = URLEncoder.encode(raw, StandardCharsets.UTF_8.name())
        val endpoint = "$SUGGEST_URL$encoded"
        val conn = openConnection(endpoint, method = "GET")
        try {
            conn.connectTimeout = 4_000
            conn.readTimeout = 4_000
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "application/json")
            if (conn.responseCode !in 200..299) return@withContext emptyList()
            val body = readBody(conn)
            YouTubeMusicParser.parseSearchSuggestions(body, limit = limit)
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn.disconnect()
        }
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

    suspend fun searchCollections(
        query: String,
        limitPerKind: Int = 6,
        playlistLimit: Int = limitPerKind,
    ): YouTubeCollectionSearchResult = withContext(Dispatchers.IO) {
        val raw = query.trim()
        if (raw.isEmpty()) return@withContext YouTubeCollectionSearchResult()

        val lookup = getOrHarvestSession(forceRefresh = false)
        val firstTry = fetchCollectionSearch(lookup.session, raw, limitPerKind, playlistLimit)
        if (firstTry.albums.isNotEmpty() || firstTry.playlists.isNotEmpty() || !lookup.fromCache) {
            return@withContext firstTry
        }
        fetchCollectionSearch(
            getOrHarvestSession(forceRefresh = true).session,
            raw,
            limitPerKind,
            playlistLimit,
        )
    }

    suspend fun fetchCollectionTracks(
        collection: YouTubeCollectionItem,
    ): List<YouTubeSearchItem> = withContext(Dispatchers.IO) {
        if (collection.browseId.isBlank()) return@withContext emptyList()
        val lookup = getOrHarvestSession(forceRefresh = false)
        try {
            fetchCollectionTracks(lookup.session, collection)
        } catch (firstError: YouTubeMusicException) {
            if (!lookup.fromCache) throw firstError
            fetchCollectionTracks(getOrHarvestSession(forceRefresh = true).session, collection)
        }
    }

    private fun fetchCollectionSearch(
        session: YouTubeSession,
        query: String,
        limitPerKind: Int,
        playlistLimit: Int,
    ): YouTubeCollectionSearchResult {
        val albums = runCatching {
            fetchCollectionItems(session, query, ALBUM_FILTER_PARAMS, KIND_ALBUM, limitPerKind)
        }.getOrDefault(emptyList())
        val playlists = runCatching {
            fetchCollectionItems(session, query, PLAYLIST_FILTER_PARAMS, KIND_PLAYLIST, playlistLimit)
        }.getOrDefault(emptyList())
        return YouTubeCollectionSearchResult(albums = albums, playlists = playlists)
    }

    private fun fetchCollectionItems(
        session: YouTubeSession,
        query: String,
        filterParams: String,
        kind: String,
        limit: Int,
    ): List<YouTubeCollectionItem> {
        val requestBody = JSONObject().apply {
            put("query", query)
            put("params", filterParams)
            put("context", buildContextJson(MUSIC_PROFILE, session.visitorData, gl = "ID"))
        }
        val responseText = postInnerTube(MUSIC_SEARCH_URL, session, MUSIC_PROFILE, requestBody)
        val json = try {
            JSONObject(responseText)
        } catch (e: Exception) {
            throw YouTubeMusicException("YouTube Music search respons tidak valid", e)
        }

        val shelf = findFirstObject(json, "musicShelfRenderer") ?: return emptyList()
        val contents = shelf.optJSONArray("contents") ?: return emptyList()
        val seen = HashSet<String>()
        val out = mutableListOf<YouTubeCollectionItem>()
        for (i in 0 until contents.length()) {
            val renderer = contents.optJSONObject(i)?.optJSONObject("musicResponsiveListItemRenderer")
                ?: continue
            val item = parseCollectionItem(renderer, kind) ?: continue
            if (seen.add(item.browseId)) out.add(item)
            if (out.size >= limit) break
        }
        return out
    }

    private fun fetchCollectionTracks(
        session: YouTubeSession,
        collection: YouTubeCollectionItem,
    ): List<YouTubeSearchItem> {
        val requestBody = JSONObject().apply {
            put("browseId", collection.browseId)
            put("context", buildContextJson(MUSIC_PROFILE, session.visitorData, gl = "ID"))
        }
        val responseText = postInnerTube(MUSIC_BROWSE_URL, session, MUSIC_PROFILE, requestBody)
        val json = try {
            JSONObject(responseText)
        } catch (e: Exception) {
            throw YouTubeMusicException("YouTube Music browse respons tidak valid", e)
        }

        val shelf = findFirstObject(json, "musicPlaylistShelfRenderer")
            ?: findFirstObject(json, "musicShelfRenderer")
            ?: return emptyList()
        val contents = shelf.optJSONArray("contents") ?: return emptyList()
        val fallbackArtist = collectionSubtitleArtist(collection)
        val seen = HashSet<String>()
        val out = mutableListOf<YouTubeSearchItem>()

        for (i in 0 until contents.length()) {
            val renderer = contents.optJSONObject(i)?.optJSONObject("musicResponsiveListItemRenderer")
                ?: continue
            val videoId = renderer.optJSONObject("playlistItemData")
                ?.optNonNullString("videoId")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: findWatchVideoId(renderer)
                ?: continue
            if (!seen.add(videoId)) continue

            val title = musicFlexColumnText(renderer.optJSONArray("flexColumns"), 0)
            if (title.isEmpty()) continue
            val subtitle = musicFlexColumnText(renderer.optJSONArray("flexColumns"), 1)
                .takeUnless { looksLikePlayCount(it) }
                .orEmpty()
            val artist = subtitle.ifBlank { fallbackArtist }.ifBlank { collection.title }
            val durationText = musicFixedColumnText(renderer.optJSONArray("fixedColumns"), 0)
            val durationSec = YouTubeMusicParser.parseDurationTextToSeconds(durationText)
            val thumbnail = extractMusicThumbnail(renderer) ?: collection.thumbnailUrl

            out.add(
                YouTubeSearchItem(
                    videoId = videoId,
                    title = title,
                    artist = artist,
                    durationText = if (durationSec > 0L) {
                        YouTubeMusicParser.formatSecondsDuration(durationSec)
                    } else {
                        durationText
                    },
                    durationSec = durationSec,
                    thumbnailUrl = thumbnail,
                ),
            )
        }
        return out
    }

    private fun parseCollectionItem(
        renderer: JSONObject,
        kind: String,
    ): YouTubeCollectionItem? {
        val browseId = renderer.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
            ?.optNonNullString("browseId")
            ?.trim()
            .orEmpty()
        if (browseId.isEmpty()) return null
        val validBrowseId = when (kind) {
            KIND_ALBUM -> browseId.startsWith("MPRE")
            KIND_PLAYLIST -> browseId.startsWith("VL") || browseId.startsWith("PL")
            else -> true
        }
        if (!validBrowseId) return null

        val title = musicFlexColumnText(renderer.optJSONArray("flexColumns"), 0).ifEmpty { return null }
        val subtitle = musicFlexColumnText(renderer.optJSONArray("flexColumns"), 1)
        val thumbnail = extractMusicThumbnail(renderer).orEmpty()
        return YouTubeCollectionItem(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnail,
            kind = kind,
        )
    }

    private fun musicFlexColumnText(columns: JSONArray?, index: Int): String {
        val column = columns?.optJSONObject(index) ?: return ""
        val text = column.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
        return extractText(text)
    }

    private fun musicFixedColumnText(columns: JSONArray?, index: Int): String {
        val column = columns?.optJSONObject(index) ?: return ""
        val text = column.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
            ?.optJSONObject("text")
        return extractText(text)
    }

    private fun extractMusicThumbnail(renderer: JSONObject): String? {
        val thumbRenderer = renderer.optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
        val nested = thumbRenderer?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ?: renderer.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        return extractLastThumbnailUrl(nested)
    }

    private fun collectionSubtitleArtist(collection: YouTubeCollectionItem): String {
        if (collection.kind != KIND_ALBUM) return ""
        val parts = collection.subtitle.split("•").map { it.trim() }
        if (parts.size < 2 || !parts[0].equals("Album", ignoreCase = true)) return ""
        val candidate = parts[1]
        return candidate.takeUnless { value -> value.isNotEmpty() && value.all { ch -> ch.isDigit() } }.orEmpty()
    }

    private fun looksLikePlayCount(text: String): Boolean {
        val lower = text.lowercase()
        return lower.endsWith(" plays") || lower.endsWith(" views") || lower.endsWith(" like")
    }

    private fun findWatchVideoId(node: Any?): String? {
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findWatchVideoId(node.opt(i))?.let { return it }
                }
            }

            is JSONObject -> {
                node.optJSONObject("watchEndpoint")
                    ?.optNonNullString("videoId")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { return it }

                val keys = node.keys()
                while (keys.hasNext()) {
                    findWatchVideoId(node.opt(keys.next()))?.let { return it }
                }
            }
        }
        return null
    }

    private fun findFirstObject(node: Any?, key: String): JSONObject? {
        when (node) {
            is JSONObject -> {
                node.optJSONObject(key)?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findFirstObject(node.opt(keys.next()), key)?.let { return it }
                }
            }

            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findFirstObject(node.opt(i), key)?.let { return it }
                }
            }
        }
        return null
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
        var verifiedSelection: VerifiedStreamSelection? = null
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
                    val selection = findWorkingStreams(outcome.streams, profile, session.cookie)
                    if (selection.streams.isNotEmpty()) {
                        bestSuccess = outcome
                        verifiedSelection = selection
                        break
                    } else {
                        val codeHint = if (selection.lastHttpCode > 0) "HTTP ${selection.lastHttpCode}" else "gagal baca stream"
                        lastFailureReason = "${profile.name} $codeHint"
                    }
                }
            }
        }

        val finalSuccess = bestSuccess ?: run {
            val target = if (searched) raw else videoId
            throw YouTubeMusicException("YouTube player $lastFailureReason untuk: $target")
        }

        val audio = if (verifiedSelection != null && verifiedSelection.streams.isNotEmpty()) {
            verifiedSelection.streams
        } else {
            finalSuccess.streams
        }
        val best = audio.firstOrNull()
            ?: throw YouTubeMusicException("Tidak ada URL audio langsung yang tersedia untuk: $videoId")

        // Register exact per-URL headers, known size, and range mode for ExoPlayer's YouTubeRangeHttpDataSource
        val winningHeaders = YouTubeStreamHeaderRegistry.buildHeaders(
            userAgent = finalSuccess.profile.userAgent,
            sendWebHeaders = finalSuccess.profile.sendWebHeaders,
            cookie = session.cookie,
        )
        val useQueryRange = verifiedSelection?.useQueryRange ?: false
        val probeSucceeded = verifiedSelection != null && verifiedSelection.streams.isNotEmpty()
        audio.forEachIndexed { idx, stream ->
            val knownSize = when {
                idx == 0 && verifiedSelection != null && verifiedSelection.probedContentLength > 0L ->
                    verifiedSelection.probedContentLength
                stream.bytes > 0L -> stream.bytes
                else -> -1L
            }
            YouTubeStreamHeaderRegistry.register(
                url = stream.url,
                config = YouTubeStreamRequestConfig(
                    headers = winningHeaders,
                    contentLengthBytes = knownSize,
                    useQueryRange = useQueryRange,
                    clientTag = finalSuccess.profile.name,
                    probeSucceeded = probeSucceeded,
                ),
            )
        }
        // Keep primary stream as fallback default
        YouTubeStreamHeaderRegistry.register(
            url = best.url,
            config = YouTubeStreamHeaderRegistry.configFor(best.url),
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
        profile: PlayerClientProfile,
        cookie: String,
    ): VerifiedStreamSelection {
        val headers = YouTubeStreamHeaderRegistry.buildHeaders(
            userAgent = profile.userAgent,
            sendWebHeaders = profile.sendWebHeaders,
            cookie = cookie,
        )
        var lastHttpCode = 0
        val probeLimit = candidates.take(4)
        for (stream in probeLimit) {
            val probe = probeStreamPlayable(stream, headers)
            if (probe.httpCode > 0) {
                lastHttpCode = probe.httpCode
            }
            if (probe.ok) {
                val ordered = mutableListOf(stream)
                candidates.filterTo(ordered) { it.url != stream.url }
                return VerifiedStreamSelection(
                    streams = ordered,
                    useQueryRange = probe.useQueryRange,
                    probedContentLength = probe.contentLengthBytes,
                    lastHttpCode = probe.httpCode,
                )
            }
        }
        return VerifiedStreamSelection(
            streams = emptyList(),
            useQueryRange = false,
            probedContentLength = -1L,
            lastHttpCode = lastHttpCode,
        )
    }

    private fun probeStreamPlayable(
        stream: YouTubeAudioStream,
        headers: Map<String, String>,
    ): StreamProbeResult {
        val headerProbe = probeSingleRange(
            url = stream.url,
            headers = headers,
            rangeHeader = "bytes=0-65535",
            useQueryRange = false,
            fallbackSize = stream.bytes,
        )
        if (headerProbe.ok) return headerProbe

        val queryUrl = YouTubeRangeUtils.appendQueryRange(stream.url, 0L, 65535L)
        val queryProbe = probeSingleRange(
            url = queryUrl,
            headers = headers,
            rangeHeader = null,
            useQueryRange = true,
            fallbackSize = stream.bytes,
        )
        if (queryProbe.ok) return queryProbe

        return if (queryProbe.httpCode > 0) queryProbe else headerProbe
    }

    private fun probeSingleRange(
        url: String,
        headers: Map<String, String>,
        rangeHeader: String?,
        useQueryRange: Boolean,
        fallbackSize: Long,
    ): StreamProbeResult {
        var currentUrl = url
        for (hop in 0..4) {
            val conn = openConnection(currentUrl, method = "GET")
            try {
                conn.connectTimeout = 6_000
                conn.readTimeout = 6_000
                conn.instanceFollowRedirects = false
                conn.setRequestProperty("Accept-Encoding", "identity")
                headers.forEach { (key, value) -> conn.setRequestProperty(key, value) }
                if (rangeHeader != null) {
                    conn.setRequestProperty("Range", rangeHeader)
                }
                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")
                    if (loc.isNullOrBlank() || hop == 4) {
                        return StreamProbeResult(ok = false, useQueryRange = useQueryRange, httpCode = code)
                    }
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    continue
                }
                if (code !in 200..299) {
                    return StreamProbeResult(ok = false, useQueryRange = useQueryRange, httpCode = code)
                }
                val buf = ByteArray(16)
                val read = conn.inputStream.use { it.read(buf) }
                if (read <= 0 || buf[0] == '<'.code.toByte()) {
                    return StreamProbeResult(ok = false, useQueryRange = useQueryRange, httpCode = code)
                }
                val parsedTotal = YouTubeRangeUtils.parseContentRangeTotalLength(
                    conn.getHeaderField("Content-Range"),
                )
                val resolvedSize = parsedTotal ?: fallbackSize.takeIf { it > 0L } ?: -1L
                return StreamProbeResult(
                    ok = true,
                    useQueryRange = useQueryRange,
                    contentLengthBytes = resolvedSize,
                    httpCode = code,
                )
            } catch (_: Exception) {
                return StreamProbeResult(ok = false, useQueryRange = useQueryRange, httpCode = 0)
            } finally {
                conn.disconnect()
            }
        }
        return StreamProbeResult(ok = false, useQueryRange = useQueryRange, httpCode = 0)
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
            conn.setRequestProperty("x-goog-visitor-id", session.visitorData)
            if (profile.sendWebHeaders) {
                conn.setRequestProperty("Origin", ORIGIN)
                conn.setRequestProperty("Referer", "$ORIGIN/")
                if (session.cookie.isNotEmpty()) {
                    conn.setRequestProperty("Cookie", session.cookie)
                }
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
            profile.embedUrl?.let { url ->
                put("thirdParty", JSONObject().apply { put("embedUrl", url) })
            }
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
        private const val MUSIC_SEARCH_URL = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false"
        private const val MUSIC_BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false"
        private const val ALBUM_FILTER_PARAMS = "EgWKAQIYAWoKEAkQChAFEAMQChgB"
        private const val PLAYLIST_FILTER_PARAMS = "EgWKAQIoAWoKEAkQChAFEAMQChgB"
        private const val KIND_ALBUM = "album"
        private const val KIND_PLAYLIST = "playlist"
        private const val MUSIC_CLIENT_VERSION = "1.20261130.07.00"
        private const val SUGGEST_URL =
            "https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&hl=id&gl=id&q="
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
            sendWebHeaders = true,
        )

        private val MUSIC_PROFILE = PlayerClientProfile(
            name = "WEB_REMIX",
            headerId = "67",
            version = MUSIC_CLIENT_VERSION,
            userAgent = USER_AGENT,
            deviceMake = "Apple",
            deviceModel = "Macintosh",
            osName = "Macintosh",
            osVersion = "10_15_7",
            sendWebHeaders = true,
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
            sendWebHeaders = false,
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
            sendWebHeaders = false,
        )

        private val ANDROID_PROFILE = PlayerClientProfile(
            name = "ANDROID",
            headerId = "3",
            version = "20.10.38",
            userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip",
            osName = "Android",
            osVersion = "14",
            androidSdkVersion = 34,
            sendWebHeaders = false,
        )

        private val TV_EMBEDDED_PROFILE = PlayerClientProfile(
            name = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            headerId = "85",
            version = "2.0",
            userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
            osName = "Cobalt",
            osVersion = "22",
            sendWebHeaders = true,
            embedUrl = "https://www.youtube.com/",
        )

        private val PLAYER_PROFILES = listOf(
            VISIONOS_PROFILE,
            ANDROID_VR_PROFILE,
            IOS_PROFILE,
            ANDROID_PROFILE,
            TV_EMBEDDED_PROFILE,
        )
    }
}
