package com.example.musicbase.data.youtube

import java.util.Locale
import kotlin.math.roundToLong

object YouTubeMusicParser {

    private val WATCH_PARAM_REGEX = Regex("""[?&]v=([A-Za-z0-9_-]{11})""")
    private val SHORT_URL_REGEX = Regex("""youtu\.be/([A-Za-z0-9_-]{11})""")
    private val PATH_VIDEO_REGEX = Regex("""/(?:shorts|embed|live)/([A-Za-z0-9_-]{11})""")
    private val RAW_ID_REGEX = Regex("""^[A-Za-z0-9_-]{11}$""")
    private val VISITOR_DATA_REGEX = Regex(""""visitorData":"([^"]+)"""")
    private val BOT_REASON_REGEX = Regex("""not a bot|reload""", RegexOption.IGNORE_CASE)

    fun extractVideoId(input: String): String? {
        val raw = input.trim()
        if (raw.isEmpty()) return null

        WATCH_PARAM_REGEX.find(raw)?.groupValues?.get(1)?.let { return it }
        SHORT_URL_REGEX.find(raw)?.groupValues?.get(1)?.let { return it }
        PATH_VIDEO_REGEX.find(raw)?.groupValues?.get(1)?.let { return it }
        if (RAW_ID_REGEX.matches(raw)) return raw
        return null
    }

    fun extractVisitorData(html: String): String? {
        return VISITOR_DATA_REGEX.find(html)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
    }

    fun extractVisitorCookie(setCookieHeaders: List<String>): String {
        return setCookieHeaders
            .asSequence()
            .filter { it.contains("VISITOR_INFO1_LIVE") }
            .map { it.substringBefore(';').trim() }
            .filter { it.isNotEmpty() }
            .joinToString("; ")
    }

    fun isBotCheckError(status: String, reason: String): Boolean {
        return status == "LOGIN_REQUIRED" || BOT_REASON_REGEX.containsMatchIn(reason)
    }

    fun computeBitrateKbps(audioBitrate: Int?, bitrate: Long?): Int {
        if (audioBitrate != null && audioBitrate > 0) return audioBitrate
        if (bitrate != null && bitrate > 0L) {
            return (bitrate / 1000.0).roundToLong().toInt()
        }
        return 0
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val tenths = (bytes / 104_857.6).roundToLong()
        val whole = tenths / 10L
        val frac = tenths % 10L
        return if (frac == 0L) "$whole MB" else "$whole.$frac MB"
    }

    fun formatSecondsDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val secs = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, secs)
        }
    }

    fun parseDurationTextToSeconds(text: String): Long {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0L
        val parts = trimmed.split(':', '.').map { it.trim() }
        if (parts.size !in 2..3) return 0L
        val numbers = parts.map { it.toLongOrNull() ?: return 0L }
        if (numbers.any { it < 0L }) return 0L
        return when (numbers.size) {
            2 -> numbers[0] * 60L + numbers[1]
            3 -> numbers[0] * 3600L + numbers[1] * 60L + numbers[2]
            else -> 0L
        }
    }

    fun selectAudioStreams(
        rawFormats: List<RawAudioFormat>,
        userAgent: String = YouTubeMusicClient.USER_AGENT,
        clientTag: String = "VISIONOS",
    ): List<YouTubeAudioStream> {
        return rawFormats
            .asSequence()
            .filter { format ->
                val url = format.url.trim()
                val mimeLower = format.mimeType.lowercase(Locale.US)
                val isSupportedAudio = mimeLower.startsWith("audio/") && !isUnsupportedAudioCodec(mimeLower)
                val isProgressiveFallback = mimeLower.startsWith("video/mp4") && mimeLower.contains("mp4a")
                url.isNotEmpty() &&
                    !isManifestUrl(url) &&
                    (isSupportedAudio || isProgressiveFallback)
            }
            .map { format ->
                val mimeLower = format.mimeType.lowercase(Locale.US)
                val mime = format.mimeType.substringBefore(';').trim()
                val ext = if (mimeLower.contains("webm")) "opus" else "m4a"
                val kbps = computeBitrateKbps(format.audioBitrate, format.bitrate)
                val bytes = (format.contentLength ?: 0L).coerceAtLeast(0L)
                val stream = YouTubeAudioStream(
                    quality = "${kbps}kbps",
                    ext = ext,
                    mime = mime,
                    size = formatByteSize(bytes),
                    url = format.url.trim(),
                    bitrateKbps = kbps,
                    bytes = bytes,
                    userAgent = userAgent,
                    clientTag = clientTag,
                )
                stream to codecPriorityScore(mimeLower, kbps)
            }
            .sortedByDescending { (_, score) -> score }
            .map { (stream, _) -> stream }
            .toList()
    }

    private fun isManifestUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return lower.contains(".m3u8") || lower.contains("manifest.googlevideo.com")
    }

    private fun isUnsupportedAudioCodec(mimeLower: String): Boolean {
        return mimeLower.contains("ec-3") ||
            mimeLower.contains("ac-3") ||
            mimeLower.contains("ac-4") ||
            mimeLower.contains("dtsc") ||
            mimeLower.contains("flac")
    }

    private fun codecPriorityScore(mimeLower: String, bitrateKbps: Int): Int {
        val tierBonus = when {
            mimeLower.startsWith("audio/mp4") && mimeLower.contains("mp4a") -> 3_000_000
            mimeLower.startsWith("audio/mp4") -> 2_500_000
            mimeLower.startsWith("audio/webm") && mimeLower.contains("opus") -> 2_000_000
            mimeLower.startsWith("audio/") -> 1_000_000
            else -> 100_000 // progressive video/mp4 (e.g. itag 18) last-resort fallback
        }
        return tierBonus + bitrateKbps
    }

    /**
     * Parses Firefox-client autocomplete response: `["query", ["s1", "s2", ...], ...]`.
     */
    fun parseSearchSuggestions(rawJson: String, limit: Int = 5): List<String> {
        if (rawJson.isBlank() || limit <= 0) return emptyList()
        val startBracket = rawJson.indexOf('[')
        if (startBracket < 0) return emptyList()
        val secondBracket = rawJson.indexOf('[', startBracket + 1)
        if (secondBracket < 0) return emptyList()
        val endBracket = rawJson.indexOf(']', secondBracket + 1)
        if (endBracket <= secondBracket) return emptyList()

        val inner = rawJson.substring(secondBracket + 1, endBracket)
        val result = mutableListOf<String>()
        val seen = HashSet<String>()
        val sb = StringBuilder()
        var inString = false
        var escaped = false

        for (ch in inner) {
            if (!inString) {
                if (ch == '"') {
                    inString = true
                    sb.setLength(0)
                }
                continue
            }
            if (escaped) {
                when (ch) {
                    '"', '\\', '/' -> sb.append(ch)
                    'n' -> sb.append(' ')
                    't' -> sb.append(' ')
                    else -> sb.append(ch)
                }
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == '"') {
                inString = false
                val item = sb.toString().trim()
                if (item.isNotEmpty() && seen.add(item.lowercase(Locale.US))) {
                    result.add(item)
                    if (result.size >= limit) break
                }
            } else {
                sb.append(ch)
            }
        }
        return result
    }

    /**
     * Generates a deterministic negative ID for remote YouTube tracks so they never
     * collide with positive MediaStore audio IDs.
     */
    fun toStableNegativeTrackId(videoId: String): Long {
        var hash = 1125899906842597L
        for (ch in videoId) {
            hash = 31L * hash + ch.code.toLong()
        }
        val positive = hash and Long.MAX_VALUE
        return if (positive == 0L) -1L else -positive
    }
}
