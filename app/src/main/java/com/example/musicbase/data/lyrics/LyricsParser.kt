package com.example.musicbase.data.lyrics

import java.util.Locale
import kotlin.math.abs

object LyricsParser {

    private val LRC_TAG_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val LRC_OFFSET_REGEX = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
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

    /**
     * Parses LRCLIB's YAML-like `lyricsfile` payload containing millisecond-exact
     * per-line and per-word timestamps (`start_ms`, `end_ms`, `words`).
     */
    fun parseLyricsFile(yaml: String): List<LyricsLine> {
        if (yaml.isBlank()) return emptyList()

        data class MutableWord(var text: String, var startMs: Long = -1L, var endMs: Long = -1L)
        data class MutableLine(
            var text: String = "",
            var startMs: Long = -1L,
            var endMs: Long = -1L,
            val words: MutableList<MutableWord> = mutableListOf(),
        )

        val parsed = mutableListOf<MutableLine>()
        var inLines = false
        var inWords = false
        var currentLine: MutableLine? = null
        var currentWord: MutableWord? = null

        for (raw in yaml.lineSequence()) {
            val line = raw.trimEnd('\r')
            if (line.isBlank()) continue
            if (!inLines) {
                if (line.trim() == "lines:") {
                    inLines = true
                }
                continue
            }

            val indent = line.indexOfFirst { it != ' ' }.let { if (it < 0) line.length else it }
            val trimmed = line.trim()

            when {
                indent == 0 && !trimmed.startsWith("-") -> {
                    // Exited `lines:` block into another top-level YAML key
                    break
                }

                indent <= 1 && trimmed.startsWith("- ") -> {
                    inWords = false
                    currentWord = null
                    val next = MutableLine()
                    parsed.add(next)
                    currentLine = next
                    val rest = trimmed.removePrefix("- ").trim()
                    when {
                        rest.startsWith("text:") -> next.text = unquoteYaml(rest.removePrefix("text:"))
                        rest.startsWith("start_ms:") -> next.startMs = rest.removePrefix("start_ms:").trim().toLongOrNull() ?: -1L
                        rest.startsWith("end_ms:") -> next.endMs = rest.removePrefix("end_ms:").trim().toLongOrNull() ?: -1L
                    }
                }

                indent in 2..3 && trimmed.startsWith("words:") -> {
                    inWords = true
                    currentWord = null
                }

                indent in 2..3 && trimmed.startsWith("- ") && inWords -> {
                    val activeLine = currentLine ?: continue
                    val nextWord = MutableWord(text = "")
                    activeLine.words.add(nextWord)
                    currentWord = nextWord
                    val rest = trimmed.removePrefix("- ").trim()
                    when {
                        rest.startsWith("text:") -> nextWord.text = unquoteYaml(rest.removePrefix("text:"))
                        rest.startsWith("start_ms:") -> nextWord.startMs = rest.removePrefix("start_ms:").trim().toLongOrNull() ?: -1L
                        rest.startsWith("end_ms:") -> nextWord.endMs = rest.removePrefix("end_ms:").trim().toLongOrNull() ?: -1L
                    }
                }

                indent in 2..3 && !inWords -> {
                    val activeLine = currentLine ?: continue
                    when {
                        trimmed.startsWith("text:") -> activeLine.text = unquoteYaml(trimmed.removePrefix("text:"))
                        trimmed.startsWith("start_ms:") -> activeLine.startMs = trimmed.removePrefix("start_ms:").trim().toLongOrNull() ?: -1L
                        trimmed.startsWith("end_ms:") -> activeLine.endMs = trimmed.removePrefix("end_ms:").trim().toLongOrNull() ?: -1L
                    }
                }

                indent >= 4 && inWords -> {
                    val activeWord = currentWord ?: continue
                    when {
                        trimmed.startsWith("text:") -> activeWord.text = unquoteYaml(trimmed.removePrefix("text:"))
                        trimmed.startsWith("start_ms:") -> activeWord.startMs = trimmed.removePrefix("start_ms:").trim().toLongOrNull() ?: -1L
                        trimmed.startsWith("end_ms:") -> activeWord.endMs = trimmed.removePrefix("end_ms:").trim().toLongOrNull() ?: -1L
                    }
                }
            }
        }

        return parsed
            .asSequence()
            .filter { it.startMs >= 0L && it.text.isNotBlank() }
            .sortedBy { it.startMs }
            .map { entry ->
                val validWords = entry.words.filter { it.text.isNotEmpty() && it.startMs >= 0L }
                val finalWords = validWords.mapIndexed { idx, w ->
                    val resolvedEnd = when {
                        w.endMs > w.startMs -> w.endMs
                        idx + 1 < validWords.size && validWords[idx + 1].startMs > w.startMs ->
                            validWords[idx + 1].startMs
                        entry.endMs > w.startMs -> entry.endMs
                        else -> w.startMs + 450L
                    }
                    LyricsWord(
                        text = w.text,
                        startMs = w.startMs,
                        endMs = resolvedEnd,
                    )
                }
                LyricsLine(
                    timeMs = entry.startMs,
                    text = entry.text.trim(),
                    endTimeMs = entry.endMs.takeIf { it > entry.startMs } ?: -1L,
                    words = finalWords,
                )
            }
            .toList()
    }

    private fun unquoteYaml(rawValue: String): String {
        val trimmed = rawValue.trim()
        if (trimmed.length >= 2 && trimmed.startsWith("'") && trimmed.endsWith("'")) {
            return trimmed.substring(1, trimmed.length - 1).replace("''", "'")
        }
        if (trimmed.length >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            return trimmed.substring(1, trimmed.length - 1)
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
        }
        return trimmed
    }

    fun parseLrc(lrc: String): List<LyricsLine> {
        if (lrc.isBlank()) return emptyList()

        // Standard LRC [offset:+/-ms]: positive offset shifts lyrics earlier
        val offsetMs = LRC_OFFSET_REGEX.find(lrc)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L

        data class RawStamp(val timeMs: Long, val text: String)

        val stamps = mutableListOf<RawStamp>()
        for (rawLine in lrc.lineSequence()) {
            val matches = LRC_TAG_REGEX.findAll(rawLine).toList()
            if (matches.isEmpty()) continue
            val text = rawLine.replace(LRC_TAG_REGEX, "").trim()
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
                val totalMs = (minutes * 60_000L + seconds * 1_000L + millis - offsetMs).coerceAtLeast(0L)
                stamps.add(RawStamp(timeMs = totalMs, text = text))
            }
        }

        val sorted = stamps.sortedBy { it.timeMs }
        val result = mutableListOf<LyricsLine>()
        for (i in sorted.indices) {
            val current = sorted[i]
            if (current.text.isEmpty()) continue
            val nextStamp = sorted.getOrNull(i + 1)
            // Preserve exact end timestamp when an empty interlude stamp follows
            val endTime = if (nextStamp != null && nextStamp.text.isEmpty() && nextStamp.timeMs > current.timeMs) {
                nextStamp.timeMs
            } else {
                -1L
            }
            result.add(
                LyricsLine(
                    timeMs = current.timeMs,
                    text = current.text,
                    endTimeMs = endTime,
                ),
            )
        }
        return result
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
        expectedTitle: String = "",
        expectedArtist: String = "",
    ): TrackLyrics? {
        if (candidates.isEmpty()) return null
        val normTitle = expectedTitle.lowercase(Locale.US).trim()
        val normArtist = expectedArtist.lowercase(Locale.US).trim()

        val ranked = candidates.sortedByDescending { candidate ->
            val hasWordFile = candidate.lyricsFile.isNotBlank() && candidate.lyricsFile.contains("words:")
            val hasSynced = candidate.syncedLyrics.isNotBlank()
            val hasPlain = candidate.plainLyrics.isNotBlank()
            var score = when {
                hasWordFile -> 2_000_000
                hasSynced -> 1_000_000
                hasPlain -> 100_000
                else -> 0
            }
            if (expectedDurationSec > 0L && candidate.durationSec > 0L) {
                val diff = abs(candidate.durationSec - expectedDurationSec)
                // Strongly reward exact duration matches (<= 3s) and heavily penalize big drifts
                score -= (diff.coerceAtMost(300L) * 1_500L).toInt()
                if (diff <= 3L) score += 25_000
            }
            if (normTitle.isNotEmpty() && candidate.trackName.lowercase(Locale.US).contains(normTitle)) {
                score += 15_000
            }
            if (normArtist.isNotEmpty() && candidate.artistName.lowercase(Locale.US).contains(normArtist)) {
                score += 12_000
            }
            score
        }

        for (candidate in ranked) {
            if (candidate.lyricsFile.isNotBlank()) {
                val parsedWordLines = parseLyricsFile(candidate.lyricsFile)
                if (parsedWordLines.isNotEmpty()) {
                    val hasWords = parsedWordLines.any { it.words.isNotEmpty() }
                    return TrackLyrics(
                        lines = parsedWordLines,
                        isSynced = true,
                        hasWordSync = hasWords,
                    )
                }
            }
            if (candidate.syncedLyrics.isNotBlank()) {
                val parsed = parseLrc(candidate.syncedLyrics)
                if (parsed.isNotEmpty()) {
                    return TrackLyrics(lines = parsed, isSynced = true, hasWordSync = false)
                }
            }
            if (candidate.plainLyrics.isNotBlank()) {
                val parsed = parsePlainLyrics(candidate.plainLyrics)
                if (parsed.isNotEmpty()) {
                    return TrackLyrics(lines = parsed, isSynced = false, hasWordSync = false)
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
