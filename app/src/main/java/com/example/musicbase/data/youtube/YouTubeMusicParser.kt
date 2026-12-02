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

    fun selectAudioStreams(rawFormats: List<RawAudioFormat>): List<YouTubeAudioStream> {
        return rawFormats
            .asSequence()
            .filter { it.mimeType.startsWith("audio/") && it.url.isNotBlank() }
            .map { format ->
                val mime = format.mimeType.substringBefore(';').trim()
                val ext = if (format.mimeType.contains("webm", ignoreCase = true)) "opus" else "m4a"
                val kbps = computeBitrateKbps(format.audioBitrate, format.bitrate)
                val bytes = (format.contentLength ?: 0L).coerceAtLeast(0L)
                YouTubeAudioStream(
                    quality = "${kbps}kbps",
                    ext = ext,
                    mime = mime,
                    size = formatByteSize(bytes),
                    url = format.url.trim(),
                    bitrateKbps = kbps,
                    bytes = bytes,
                )
            }
            .sortedByDescending { stream ->
                val mp4Bonus = if (stream.mime == "audio/mp4") 1_000_000 else 0
                mp4Bonus + stream.bitrateKbps
            }
            .toList()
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
