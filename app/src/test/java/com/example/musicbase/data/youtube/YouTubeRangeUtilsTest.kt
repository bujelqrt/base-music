package com.example.musicbase.data.youtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeRangeUtilsTest {

    @Test
    fun parseContentRangeTotalLength_handlesStandardAndWildcardHeaders() {
        assertEquals(3_841_200L, YouTubeRangeUtils.parseContentRangeTotalLength("bytes 0-524287/3841200"))
        assertEquals(3_841_200L, YouTubeRangeUtils.parseContentRangeTotalLength("bytes */3841200"))
        assertNull(YouTubeRangeUtils.parseContentRangeTotalLength("bytes 0-524287/*"))
        assertNull(YouTubeRangeUtils.parseContentRangeTotalLength(null))
    }

    @Test
    fun computeChunkRange_clampsToTotalLengthAndRequestedRemaining() {
        assertEquals(0L to 524_287L, YouTubeRangeUtils.computeChunkRange(0L, -1L, 3_000_000L, 524_288L))
        assertEquals(2_800_000L to 2_999_999L, YouTubeRangeUtils.computeChunkRange(2_800_000L, -1L, 3_000_000L, 524_288L))
        assertEquals(100L to 199L, YouTubeRangeUtils.computeChunkRange(100L, 100L, 3_000_000L, 524_288L))
        assertNull(YouTubeRangeUtils.computeChunkRange(3_000_000L, -1L, 3_000_000L, 524_288L))
        assertNull(YouTubeRangeUtils.computeChunkRange(0L, 0L, 3_000_000L, 524_288L))
    }

    @Test
    fun appendQueryRange_replacesExistingRangeParamCleanly() {
        val base = "https://rr1.googlevideo.com/videoplayback?itag=140&expire=12345"
        assertEquals(
            "$base&range=0-65535",
            YouTubeRangeUtils.appendQueryRange(base, 0L, 65_535L),
        )
        assertEquals(
            "https://rr1.googlevideo.com/videoplayback?itag=140&expire=12345&range=65536-131071",
            YouTubeRangeUtils.appendQueryRange("$base&range=0-65535", 65_536L, 131_071L),
        )
        assertEquals(
            "https://rr1.googlevideo.com/videoplayback?expire=12345&range=10-20",
            YouTubeRangeUtils.appendQueryRange(
                "https://rr1.googlevideo.com/videoplayback?range=0-5&expire=12345",
                10L,
                20L,
            ),
        )
    }
}
