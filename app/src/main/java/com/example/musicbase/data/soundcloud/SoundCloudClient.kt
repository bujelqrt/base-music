package com.example.musicbase.data.soundcloud

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Klien SoundCloud untuk mencari track dan mengambil URL audio progresif.
 *
 * `client_id` di-discover dari halaman utama / bundle JavaScript SoundCloud lalu
 * di-cache 6 jam. Bila API membalas 401/403, client_id di-refresh dan permintaan
 * diulang sekali.
 */
class SoundCloudClient(
    private val timeoutMs: Int = DEFAULT_TIMEOUT_MS,
) {
    private data class CachedClientId(
        val value: String,
        val expiresAtMs: Long,
    )

    private data class Transcoding(
        val url: String,
        val protocol: String,
        val mimeType: String,
        val preset: String,
        val snipped: Boolean,
    )

    private data class HttpResponse(
        val code: Int,
        val body: String,
    )

    private val clientIdMutex = Mutex()

    @Volatile
    private var cachedClientId: CachedClientId? = null

    suspend fun searchTracks(
        query: String,
        limit: Int = DEFAULT_SEARCH_LIMIT,
    ): List<SoundCloudSearchHit> = withContext(Dispatchers.IO) {
        val term = query.trim()
        if (term.isEmpty()) return@withContext emptyList()
        val cappedLimit = limit.coerceIn(1, MAX_SEARCH_LIMIT)

        val payload = withClientIdRetry { clientId ->
            val endpoint = "$SEARCH_ENDPOINT" +
                "?q=${urlEncode(term)}" +
                "&client_id=${urlEncode(clientId)}" +
                "&limit=$cappedLimit" +
                "&offset=0" +
                "&app_locale=en"
            parseJson(requireOk(get(endpoint), "API SoundCloud"))
        }

        val collection = payload.optJSONArray("collection") ?: return@withContext emptyList()
        val hits = ArrayList<SoundCloudSearchHit>(collection.length())
        for (index in 0 until collection.length()) {
            val item = collection.optJSONObject(index) ?: continue
            parseSearchHit(item)?.let(hits::add)
        }
        hits
    }

    suspend fun resolveAudio(trackId: Long): SoundCloudResolvedAudio = withContext(Dispatchers.IO) {
        withClientIdRetry { clientId ->
            val detailEndpoint = "$TRACK_ENDPOINT$trackId?client_id=${urlEncode(clientId)}"
            val detail = parseJson(requireOk(get(detailEndpoint), "detail track SoundCloud"))

            if (detail.optString("policy").equals("SNIP", ignoreCase = true)) {
                throw SoundCloudException("Track SoundCloud ini hanya tersedia sebagai preview 30 detik")
            }

            val trackAuth = detail.optString("track_authorization").trim()
            val transcoding = pickTranscoding(
                detail.optJSONObject("media")?.optJSONArray("transcodings"),
            ) ?: throw SoundCloudException("Track SoundCloud ini tidak menyediakan audio yang bisa diputar")

            val streamUrl = resolveTranscodingUrl(transcoding.url, clientId, trackAuth)
            val artist = detail
                .optJSONObject("user")
                ?.optString("username")
                .orEmpty()
                .trim()
                .ifBlank { "-" }

            SoundCloudResolvedAudio(
                trackId = trackId,
                title = detail.optString("title").trim(),
                artist = artist,
                durationMs = detail.optLong("duration", 0L).coerceAtLeast(0L),
                artworkUrl = artworkUrl(detail),
                permalinkUrl = detail.optString("permalink_url").trim(),
                streamUrl = streamUrl,
                mimeType = transcoding.mimeType,
                quality = describeQuality(transcoding),
                isHls = transcoding.protocol == "hls",
            )
        }
    }

    private fun parseSearchHit(item: JSONObject): SoundCloudSearchHit? {
        val trackId = item.optLong("id", 0L)
        if (trackId <= 0L) return null
        if (item.optString("access").equals("blocked", ignoreCase = true)) return null
        if (item.has("streamable") && !item.optBoolean("streamable", true)) return null
        val policy = item.optString("policy").trim()
        if (policy.equals("BLOCK", ignoreCase = true)) return null
        val isPreview = policy.equals("SNIP", ignoreCase = true)

        val title = item.optString("title").trim()
        if (title.isEmpty()) return null

        val artist = item
            .optJSONObject("user")
            ?.optString("username")
            .orEmpty()
            .trim()
            .ifBlank { "-" }

        return SoundCloudSearchHit(
            trackId = trackId,
            title = title,
            artist = artist,
            durationMs = item.optLong("duration", 0L).coerceAtLeast(0L),
            artworkUrl = artworkUrl(item),
            permalinkUrl = item.optString("permalink_url").trim(),
            isPreview = isPreview,
        )
    }

    private fun artworkUrl(payload: JSONObject): String {
        val raw = payload.optString("artwork_url").trim()
        if (raw.isNotEmpty() && raw != "null") return upgradeArtwork(raw)
        return payload
            .optJSONObject("user")
            ?.optString("avatar_url")
            .orEmpty()
            .trim()
            .takeIf { it.isNotEmpty() && it != "null" }
            ?.let(::upgradeArtwork)
            .orEmpty()
    }

    private fun upgradeArtwork(raw: String): String = raw.replace("-large", "-t500x500")

    private fun pickTranscoding(transcodings: JSONArray?): Transcoding? {
        if (transcodings == null) return null
        var best: Transcoding? = null
        var bestScore = -1

        for (index in 0 until transcodings.length()) {
            val item = transcodings.optJSONObject(index) ?: continue
            val url = item.optString("url").trim()
            if (url.isEmpty()) continue

            val format = item.optJSONObject("format")
            val protocol = format?.optString("protocol").orEmpty().lowercase(Locale.US)
            val mimeType = format?.optString("mime_type").orEmpty().lowercase(Locale.US)
            val preset = item.optString("preset").lowercase(Locale.US)
            val snipped = item.optBoolean("snipped", false)

            // Stream terenkripsi dan manifest multi-varian tidak bisa diputar langsung.
            if (protocol.contains("encrypted") || mimeType.contains("mpegurl")) continue
            if (protocol != "progressive" && protocol != "hls") continue

            var score = if (snipped) 0 else 100
            score += when {
                protocol == "progressive" && mimeType.startsWith("audio/mpeg") -> 90
                protocol == "progressive" -> 80
                protocol == "hls" && mimeType.startsWith("audio/mp4") ->
                    if (preset.contains("160")) 75 else 70
                protocol == "hls" && mimeType.startsWith("audio/mpeg") -> 60
                protocol == "hls" && mimeType.contains("mpegurl") -> 55
                protocol == "hls" -> 40
                else -> 0
            }

            if (score > bestScore) {
                bestScore = score
                best = Transcoding(
                    url = url,
                    protocol = protocol,
                    mimeType = mimeType.ifBlank { "audio/mpeg" },
                    preset = preset,
                    snipped = snipped,
                )
            }
        }

        return best
    }

    private fun describeQuality(transcoding: Transcoding): String {
        if (transcoding.protocol == "hls" && transcoding.mimeType.contains("mpegurl")) {
            return "HLS"
        }
        val isMp4 = transcoding.mimeType.startsWith("audio/mp4")
        val kbps = when {
            transcoding.preset.contains("160") -> 160
            transcoding.preset.contains("96") -> 96
            isMp4 -> 128
            else -> 128
        }
        return if (transcoding.protocol == "hls") {
            "$kbps kbps AAC"
        } else {
            "$kbps kbps ${if (isMp4) "M4A" else "MP3"}"
        }
    }

    private fun resolveTranscodingUrl(
        transcodingUrl: String,
        clientId: String,
        trackAuthorization: String,
    ): String {
        val separator = if (transcodingUrl.contains("?")) "&" else "?"
        var target = "$transcodingUrl$separator" + "client_id=${urlEncode(clientId)}"
        if (trackAuthorization.isNotEmpty()) {
            target += "&track_authorization=${urlEncode(trackAuthorization)}"
        }
        val payload = parseJson(requireOk(get(target), "transcoding SoundCloud"))
        val mediaUrl = payload.optString("url").trim()
        if (mediaUrl.isEmpty()) {
            throw SoundCloudException("URL media SoundCloud kosong")
        }
        return mediaUrl
    }

    private suspend fun getClientId(forceRefresh: Boolean): String {
        val cached = cachedClientId
        if (!forceRefresh && cached != null && System.currentTimeMillis() < cached.expiresAtMs) {
            return cached.value
        }
        return clientIdMutex.withLock {
            val recheck = cachedClientId
            if (!forceRefresh && recheck != null && System.currentTimeMillis() < recheck.expiresAtMs) {
                return@withLock recheck.value
            }
            val discovered = discoverClientId()
            cachedClientId = CachedClientId(
                value = discovered,
                expiresAtMs = System.currentTimeMillis() + CLIENT_ID_TTL_MS,
            )
            discovered
        }
    }

    private suspend fun discoverClientId(): String {
        val home = get(HOME_URL, referer = HOME_URL)
        if (home.code != 200) {
            throw SoundCloudException("Halaman SoundCloud membalas HTTP ${home.code}")
        }

        CLIENT_ID_REGEX.find(home.body)?.groupValues?.getOrNull(1)?.let { return it }

        val assets = ASSET_REGEX.findAll(home.body)
            .map { it.value }
            .distinct()
            .take(MAX_ASSETS_TO_SCAN)
            .toList()
        if (assets.isEmpty()) {
            throw SoundCloudException("Bundle JavaScript SoundCloud tidak ditemukan")
        }

        // Ambil seluruh kandidat bundle secara paralel: satu aset yang lambat tidak
        // menahan aset lain, sehingga pencarian client_id tidak menggantung lama.
        val responses = coroutineScope {
            assets.map { assetUrl ->
                async(Dispatchers.IO) {
                    runCatching { get(assetUrl, referer = HOME_URL) }.getOrNull()
                }
            }
        }
        for (response in responses) {
            val asset = response.await() ?: continue
            if (asset.code != 200) continue
            val match = CLIENT_ID_REGEX.find(asset.body)?.groupValues?.getOrNull(1)
            if (!match.isNullOrBlank()) return match
        }
        throw SoundCloudException("client_id SoundCloud tidak ditemukan")
    }

    private suspend fun <T> withClientIdRetry(block: suspend (String) -> T): T {
        var lastError: Exception? = null
        repeat(MAX_CLIENT_ID_ATTEMPTS) { attempt ->
            val clientId = try {
                getClientId(forceRefresh = attempt > 0)
            } catch (error: Exception) {
                lastError = error
                return@repeat
            }
            try {
                return block(clientId)
            } catch (error: InvalidClientIdException) {
                lastError = error
            }
        }
        throw lastError ?: SoundCloudException("Permintaan SoundCloud gagal")
    }

    private fun parseJson(body: String): JSONObject = runCatching { JSONObject(body) }
        .getOrElse { error -> throw SoundCloudException("Respons SoundCloud tidak valid", error) }

    private fun requireOk(response: HttpResponse, label: String): String {
        when (response.code) {
            401, 403 -> throw InvalidClientIdException()
            in 200..299 -> return response.body
            else -> throw SoundCloudException("$label membalas HTTP ${response.code}")
        }
    }

    private fun get(url: String, referer: String = HOME_URL): HttpResponse = request(url, referer)

    private fun request(url: String, referer: String): HttpResponse {
        var connection: HttpURLConnection? = null
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                setRequestProperty("Accept-Encoding", "identity")
                if (referer.isNotBlank()) setRequestProperty("Referer", referer)
            }
            connection = conn
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            HttpResponse(code = code, body = text)
        } catch (error: IOException) {
            throw SoundCloudException("Koneksi ke SoundCloud gagal", error)
        } finally {
            connection?.disconnect()
        }
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"

        private const val DEFAULT_TIMEOUT_MS = 10_000
        private const val DEFAULT_SEARCH_LIMIT = 8
        private const val MAX_SEARCH_LIMIT = 15
        private const val CLIENT_ID_TTL_MS = 6 * 60 * 60 * 1000L
        private const val MAX_ASSETS_TO_SCAN = 12
        private const val MAX_CLIENT_ID_ATTEMPTS = 2

        private const val HOME_URL = "https://soundcloud.com/"
        private const val SEARCH_ENDPOINT = "https://api-v2.soundcloud.com/search/tracks"
        private const val TRACK_ENDPOINT = "https://api-v2.soundcloud.com/tracks/"

        private val ASSET_REGEX = Regex("""https://a-v2\.sndcdn\.com/assets/[^"'\s]+\.js""")
        private val CLIENT_ID_REGEX = Regex("""client_id["']?\s*[:=]\s*["']?([A-Za-z0-9]{32})""")
    }
}
