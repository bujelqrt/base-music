package com.example.musicbase.data.lyrics

import kotlin.math.abs

object LyricsParser {

    private val LRC_TAG_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val PAREN_NOISE_REGEX = Regex(
        """[\[(][^)\]]*(?:official|music\s*video|lyric|lirik|visualizer|audio|live|mv|hd|4k|video|remaster|version|feat\.?|ft\.?)[^)\]]*[\])]""",
        RegexOption.IGNORE_CASE,
    )
    private val PIPE_SUFFIX_REGEX = Regex("""\s*\|.*$""")
    private val CHANNEL_NOISE_REGEX = Regex(
        """\s*(?:-\s*topic|official|vevo|channel|music|records|entertainment)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    fun cleanQueryMetadata(rawTitle: String, rawArtist: String): Pair<String, String> {
        var title = rawTitle
            .replace(PAREN_NOISE_REGEX, " ")
            .replace(PIPE_SUFFIX_REGEX, "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .trim('-', ' ')

        var artist = rawArtist
            .replace(CHANNEL_NOISE_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .trim('-', ' ')

        // Many YouTube music videos format titles as "Artist - Song Title"
        val dashIdx = title.indexOf(" - ")
        if (dashIdx in 1 until (title.length - 3)) {
            val left = title.substring(0, dashIdx).trim()
            val right = title.substring(dashIdx + 3).trim()
            if (right.isNotEmpty()) {
                if (artist.isEmpty() || artist.equals("-", ignoreCase = true) ||
                    left.contains(artist, ignoreCase = true) ||
                    artist.contains(left, ignoreCase = true) ||
                    left.length <= 32
                ) {
                    artist = left
                    title = right
                }
            }
        }

        return title.ifEmpty { rawTitle.trim() } to artist
    }

    fun parseLrc(lrc: String): List<LyricsLine> {
        if (lrc.isBlank()) return emptyList()
        val result = mutableListOf<LyricsLine>()
        for (rawLine in lrc.lineSequence()) {
            val matches = LRC_TAG_REGEX.findAll(rawLine).toList()
            if (matches.isEmpty()) continue
            val text = rawLine.replace(LRC_TAG_REGEX, "").trim()
            if (text.isEmpty()) continue
            for (match in matches) {
                val minutes = match.groupValues[1].toLongOrNull() ?: continue
                val seconds = match.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = match.groupValues[3]
                val millis = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = minutes * 60_000L + seconds * 1_000L + millis
                result.add(LyricsLine(timeMs = totalMs, text = text))
            }
        }
        return result.sortedBy { it.timeMs }
    }

    fun parsePlainLyrics(plain: String): List<LyricsLine> {
        if (plain.isBlank()) return emptyList()
        return plain
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { LyricsLine(timeMs = -1L, text = it) }
            .toList()
    }

    fun pickBestLyrics(
        candidates: List<LyricsCandidate>,
        expectedDurationSec: Long,
    ): TrackLyrics? {
        if (candidates.isEmpty()) return null
        val ranked = candidates.sortedByDescending { candidate ->
            val hasSynced = candidate.syncedLyrics.isNotBlank()
            val hasPlain = candidate.plainLyrics.isNotBlank()
            var score = when {
                hasSynced -> 1_000_000
                hasPlain -> 100_000
                else -> 0
            }
            if (expectedDurationSec > 0L && candidate.durationSec > 0L) {
                val diff = abs(candidate.durationSec - expectedDurationSec)
                score -= (diff.coerceAtMost(300L) * 100L).toInt()
            }
            score
        }

        for (candidate in ranked) {
            if (candidate.syncedLyrics.isNotBlank()) {
                val parsed = parseLrc(candidate.syncedLyrics)
                if (parsed.isNotEmpty()) {
                    return TrackLyrics(lines = parsed, isSynced = true)
                }
            }
            if (candidate.plainLyrics.isNotBlank()) {
                val parsed = parsePlainLyrics(candidate.plainLyrics)
                if (parsed.isNotEmpty()) {
                    return TrackLyrics(lines = parsed, isSynced = false)
                }
            }
        }
        return null
    }

    fun findActiveLineIndex(lines: List<LyricsLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
