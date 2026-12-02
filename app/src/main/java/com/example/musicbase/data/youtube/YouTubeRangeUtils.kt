package com.example.musicbase.data.youtube

/**
 * Pure-Kotlin helpers for bounded chunked HTTP Range requests against googlevideo.com.
 */
object YouTubeRangeUtils {

    private val CONTENT_RANGE_TOTAL_REGEX = Regex("""bytes\s+(?:\d+-\d+|\*)/(\d+)""", RegexOption.IGNORE_CASE)
    private val EXISTING_RANGE_PARAM_REGEX = Regex("""([?&])range=[^&]*(&?)""")

    fun parseContentRangeTotalLength(contentRangeHeader: String?): Long? {
        if (contentRangeHeader.isNullOrBlank()) return null
        val total = CONTENT_RANGE_TOTAL_REGEX.find(contentRangeHeader.trim())
            ?.groupValues
            ?.getOrNull(1)
            ?.toLongOrNull()
        return total?.takeIf { it > 0L }
    }

    /**
     * Computes the inclusive [start, end] byte range for the next bounded chunk.
     * Returns null when the position is already at or past EOF.
     */
    fun computeChunkRange(
        position: Long,
        requestedRemaining: Long,
        totalLength: Long?,
        chunkSizeBytes: Long,
    ): Pair<Long, Long>? {
        if (position < 0L || chunkSizeBytes <= 0L) return null
        if (requestedRemaining == 0L) return null
        if (totalLength != null && totalLength > 0L && position >= totalLength) return null

        var end = position + chunkSizeBytes - 1L
        if (requestedRemaining > 0L) {
            end = minOf(end, position + requestedRemaining - 1L)
        }
        if (totalLength != null && totalLength > 0L) {
            end = minOf(end, totalLength - 1L)
        }
        if (end < position) return null
        return position to end
    }

    /**
     * Appends or replaces the `range=start-end` query parameter on a googlevideo URL.
     */
    fun appendQueryRange(url: String, start: Long, end: Long): String {
        val cleaned = EXISTING_RANGE_PARAM_REGEX.replace(url) { match ->
            val prefix = match.groupValues[1]
            val suffix = match.groupValues[2]
            when {
                prefix == "?" && suffix == "&" -> "?"
                prefix == "&" && suffix == "&" -> "&"
                else -> ""
            }
        }
        val separator = if ('?' in cleaned) '&' else '?'
        return "$cleaned${separator}range=$start-$end"
    }
}
