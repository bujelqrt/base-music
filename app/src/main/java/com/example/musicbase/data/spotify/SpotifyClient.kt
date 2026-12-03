package com.example.musicbase.data.spotify

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Klien pencarian metadata Spotify untuk web player.
 *
 * Alur:
 * 1. Minta access token web player dengan TOTP (`open.spotify.com/api/token`).
 * 2. Tukar dengan client token (`clienttoken.spotify.com`).
 * 3. Panggil GraphQL `searchDesktop` di `api-partner.spotify.com` memakai persisted
 *    query hash yang di-discover dari bundle web player (dengan hash cadangan).
 *
 * Hanya metadata yang diambil; pemutaran audio dilakukan lewat YouTube Music.
 */
class SpotifyClient(
    private val timeoutMs: Int = DEFAULT_TIMEOUT_MS,
) {
    private data class AuthSession(
        val accessToken: String,
        val clientToken: String,
        val expiresAtMs: Long,
    )

    private data class HttpResponse(
        val code: Int,
        val body: String,
    )

    private val authMutex = Mutex()

    @Volatile
    private var authSession: AuthSession? = null

    @Volatile
    private var discoveredHash: String? = null

    suspend fun searchTracks(
        query: String,
        limit: Int = DEFAULT_LIMIT,
    ): List<SpotifyTrack> = withContext(Dispatchers.IO) {
        val term = query.trim()
        if (term.isEmpty()) return@withContext emptyList()
        val cappedLimit = limit.coerceIn(1, MAX_LIMIT)

        val searchData = fetchSearchData(term, cappedLimit)
            ?: throw SpotifyException("Pencarian Spotify tidak mengembalikan hasil")
        parseTracks(searchData, cappedLimit)
    }

    private suspend fun fetchSearchData(term: String, limit: Int): JSONObject? {
        var session = currentAuth(forceRefresh = false)
        val cached = discoveredHash
        val primaryHashes = buildList {
            if (!cached.isNullOrBlank()) add(cached)
            FALLBACK_HASHES.forEach { hash -> if (hash !in this) add(hash) }
        }

        val tryHashes: suspend (List<String>) -> JSONObject? = { hashes ->
            var found: JSONObject? = null
            for (hash in hashes) {
                var response = runSearchQuery(term, limit, hash, session)
                if (response.code == 401) {
                    session = currentAuth(forceRefresh = true)
                    response = runSearchQuery(term, limit, hash, session)
                }
                val json = runCatching { JSONObject(response.body) }.getOrNull()
                val data = json
                    ?.optJSONObject("data")
                    ?.optJSONObject("searchV2")
                if (data != null) {
                    found = data
                    break
                }
            }
            found
        }

        tryHashes(primaryHashes)?.let { return it }

        val fresh = discoverSearchHash()
        if (fresh != null && fresh !in primaryHashes) {
            return tryHashes(listOf(fresh))
        }
        return null
    }

    private suspend fun currentAuth(forceRefresh: Boolean): AuthSession = authMutex.withLock {
        getAuth(forceRefresh)
    }

    private fun parseTracks(data: JSONObject, limit: Int): List<SpotifyTrack> {
        val items = data
            .optJSONObject("tracksV2")
            ?.optJSONArray("items")
            ?: return emptyList()

        val tracks = ArrayList<SpotifyTrack>(items.length())
        for (index in 0 until items.length()) {
            if (tracks.size >= limit) break
            val item = items.optJSONObject(index)?.optJSONObject("item") ?: continue
            val payload = item.optJSONObject("data") ?: continue
            val parsed = parseTrack(payload) ?: continue
            tracks.add(parsed)
        }
        return tracks
    }

    private fun parseTrack(payload: JSONObject): SpotifyTrack? {
        val title = payload.optString("name").trim()
        if (title.isEmpty()) return null

        val id = payload.optString("uri").substringAfterLast(':').trim()
        if (id.isEmpty()) return null

        val artistsArray = payload
            .optJSONObject("artists")
            ?.optJSONArray("items")
        val artist = buildArtistName(artistsArray)

        val durationMs = payload
            .optJSONObject("duration")
            ?.optLong("totalMilliseconds", 0L)
            ?: 0L

        val thumbnail = largestCoverUrl(payload)

        return SpotifyTrack(
            id = id,
            title = title,
            artist = artist.ifBlank { "-" },
            durationMs = durationMs.coerceAtLeast(0L),
            thumbnailUrl = thumbnail,
            url = "https://open.spotify.com/track/$id",
        )
    }

    private fun buildArtistName(artistsArray: JSONArray?): String {
        if (artistsArray == null) return ""
        val names = ArrayList<String>(artistsArray.length())
        for (index in 0 until artistsArray.length()) {
            val name = artistsArray
                .optJSONObject(index)
                ?.optJSONObject("profile")
                ?.optString("name")
                .orEmpty()
                .trim()
            if (name.isNotEmpty()) names.add(name)
        }
        return names.joinToString(", ")
    }

    private fun largestCoverUrl(payload: JSONObject): String {
        val sources = payload
            .optJSONObject("albumOfTrack")
            ?.optJSONObject("coverArt")
            ?.optJSONArray("sources")
            ?: return ""
        var bestUrl = ""
        var bestWidth = -1
        for (index in 0 until sources.length()) {
            val source = sources.optJSONObject(index) ?: continue
            val width = source.optInt("width", 0)
            val url = source.optString("url").trim()
            if (url.isNotEmpty() && width > bestWidth) {
                bestWidth = width
                bestUrl = url
            }
        }
        return bestUrl
    }

    private fun runSearchQuery(
        term: String,
        limit: Int,
        hash: String,
        auth: AuthSession,
    ): HttpResponse {
        val variables = JSONObject().apply {
            put("searchTerm", term)
            put("offset", 0)
            put("limit", limit)
            put("numberOfTopResults", 1)
            put("includeAudiobooks", false)
        }
        val extensions = JSONObject().apply {
            put(
                "persistedQuery",
                JSONObject().apply {
                    put("version", 1)
                    put("sha256Hash", hash)
                },
            )
        }
        val endpoint = "$SEARCH_ENDPOINT" +
            "?operationName=searchDesktop" +
            "&variables=${urlEncode(variables.toString())}" +
            "&extensions=${urlEncode(extensions.toString())}"

        return request(
            url = endpoint,
            headers = baseHeaders() + mapOf(
                "Accept" to "application/json",
                "app-platform" to "WebPlayer",
                "authorization" to "Bearer ${auth.accessToken}",
                "client-token" to auth.clientToken,
                "spotify-app-version" to APP_VERSION,
            ),
        )
    }

    private fun getAuth(forceRefresh: Boolean): AuthSession {
        val cached = authSession
        if (!forceRefresh && cached != null && System.currentTimeMillis() < cached.expiresAtMs - 60_000L) {
            return cached
        }
        val fresh = requestAuth()
        authSession = fresh
        return fresh
    }

    private fun requestAuth(): AuthSession {
        val now = System.currentTimeMillis()
        val code = totp(now)
        val tokenEndpoint = "$TOKEN_ENDPOINT" +
            "?reason=init&productType=web-player" +
            "&totp=$code&totpServer=$code&totpVer=$TOTP_VERSION"

        val tokenResponse = request(url = tokenEndpoint, headers = baseHeaders())
        if (tokenResponse.code !in 200..299) {
            throw SpotifyException("Gagal mengambil token Spotify (HTTP ${tokenResponse.code})")
        }
        val tokenJson = runCatching { JSONObject(tokenResponse.body) }.getOrElse { error ->
            throw SpotifyException("Respons token Spotify tidak valid", error)
        }
        val accessToken = tokenJson.optString("accessToken").trim()
        if (accessToken.isEmpty()) {
            throw SpotifyException("Token akses Spotify kosong")
        }
        val clientId = tokenJson.optString("clientId").trim()
        val expiresAtMs = tokenJson.optLong("accessTokenExpirationTimestampMs", now + 3_000_000L)

        val clientPayload = JSONObject().apply {
            put(
                "client_data",
                JSONObject().apply {
                    put("client_version", APP_VERSION)
                    put("client_id", clientId)
                    put(
                        "js_sdk_data",
                        JSONObject().apply {
                            put("device_brand", "unknown")
                            put("device_model", "unknown")
                            put("os", "windows")
                            put("os_version", "NT 10.0")
                            put("device_id", UUID.randomUUID().toString())
                            put("device_type", "computer")
                        },
                    )
                },
            )
        }
        val clientResponse = request(
            url = CLIENT_TOKEN_ENDPOINT,
            method = "POST",
            body = clientPayload.toString(),
            headers = baseHeaders() + mapOf(
                "Content-Type" to "application/json",
                "Accept" to "application/json",
            ),
        )
        if (clientResponse.code !in 200..299) {
            throw SpotifyException("Gagal mengambil client token Spotify (HTTP ${clientResponse.code})")
        }
        val clientToken = runCatching { JSONObject(clientResponse.body) }
            .getOrNull()
            ?.optJSONObject("granted_token")
            ?.optString("token")
            .orEmpty()
            .trim()
        if (clientToken.isEmpty()) {
            throw SpotifyException("Client token Spotify kosong")
        }

        return AuthSession(
            accessToken = accessToken,
            clientToken = clientToken,
            expiresAtMs = expiresAtMs,
        )
    }

    private fun discoverSearchHash(): String? {
        val cached = discoveredHash
        if (!cached.isNullOrBlank()) return cached

        val discovered = runCatching {
            val home = request(url = HOME_URL, headers = mapOf("User-Agent" to USER_AGENT))
            if (home.code != 200) return@runCatching null
            val mainUrl = MAIN_BUNDLE_REGEX.find(home.body)?.value
                ?: return@runCatching null
            val mainJs = request(
                url = mainUrl,
                headers = mapOf(
                    "User-Agent" to USER_AGENT,
                    "Referer" to HOME_URL,
                ),
            )
            if (mainJs.code != 200) return@runCatching null

            val chunkUrls = SEARCH_CHUNK_REGEX.findAll(mainJs.body)
                .map { it.value }
                .distinct()
                .take(MAX_SEARCH_CHUNKS)
                .toList()

            for (chunkUrl in chunkUrls) {
                val chunk = request(
                    url = chunkUrl,
                    headers = mapOf(
                        "User-Agent" to USER_AGENT,
                        "Referer" to HOME_URL,
                    ),
                )
                if (chunk.code != 200) continue
                val hash = SEARCH_HASH_REGEX.find(chunk.body)?.groupValues?.getOrNull(1)
                if (!hash.isNullOrBlank()) return@runCatching hash
            }
            null
        }.getOrNull()

        discoveredHash = discovered
        return discovered
    }

    private fun baseHeaders(): Map<String, String> = mapOf(
        "User-Agent" to USER_AGENT,
        "Referer" to HOME_URL,
        "Origin" to HOME_URL.trimEnd('/'),
        "Accept-Language" to "en",
    )

    private fun request(
        url: String,
        headers: Map<String, String>,
        method: String = "GET",
        body: String? = null,
    ): HttpResponse {
        var connection: HttpURLConnection? = null
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                setRequestProperty("Accept-Encoding", "identity")
                headers.forEach { (key, value) -> setRequestProperty(key, value) }
            }
            connection = conn
            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { stream ->
                    stream.write(body.toByteArray(StandardCharsets.UTF_8))
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            HttpResponse(code = code, body = text)
        } catch (error: IOException) {
            throw SpotifyException("Koneksi ke Spotify gagal", error)
        } finally {
            connection?.disconnect()
        }
    }

    private fun totp(nowMs: Long): String {
        val counter = nowMs / 1000L / 30L
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()

        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(SECRET.toByteArray(StandardCharsets.UTF_8), "HmacSHA1"))
        val digest = mac.doFinal(counterBytes)

        val offset = digest.last().toInt() and 0x0f
        val binary = ((digest[offset].toInt() and 0xff) shl 24) or
            ((digest[offset + 1].toInt() and 0xff) shl 16) or
            ((digest[offset + 2].toInt() and 0xff) shl 8) or
            (digest[offset + 3].toInt() and 0xff)

        val code = (binary and 0x7fffffff) % 1_000_000
        return code.toString().padStart(6, '0')
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    companion object {
        private const val DEFAULT_TIMEOUT_MS = 20_000
        private const val DEFAULT_LIMIT = 8
        private const val MAX_LIMIT = 20
        private const val MAX_SEARCH_CHUNKS = 8

        private const val HOME_URL = "https://open.spotify.com/"
        private const val TOKEN_ENDPOINT = "https://open.spotify.com/api/token"
        private const val CLIENT_TOKEN_ENDPOINT = "https://clienttoken.spotify.com/v1/clienttoken"
        private const val SEARCH_ENDPOINT = "https://api-partner.spotify.com/pathfinder/v1/query"

        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36 Edg/148.0.0.0"

        private const val SECRET = "376136387538459893883312310911992847112448894410210511297108"
        private const val TOTP_VERSION = 61
        private const val APP_VERSION = "1.2.92.50.g97692e81"

        private val FALLBACK_HASHES = listOf(
            "eff59fa0a3d026b88b56fddbcf4bdfa16a186b8175a5c1a358c072e053c2e5b0",
            "21b3fe49546912ba782db5c47e9ef5a7dbd20329520ba0c7d0fcfadee671d24e",
        )

        private val MAIN_BUNDLE_REGEX = Regex(
            """https://open\.spotifycdn\.com/cdn/build/web-player/web-player\.[0-9a-f]+\.js""",
        )
        private val SEARCH_CHUNK_REGEX = Regex(
            """https://open\.spotifycdn\.com/cdn/build/web-player/[\w.\-]*search[\w.\-]*\.js""",
        )
        private val SEARCH_HASH_REGEX = Regex(
            "\"searchDesktop\",\"query\",\"([a-f0-9]{64})\"",
        )
    }
}
