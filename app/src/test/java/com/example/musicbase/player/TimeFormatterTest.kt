package com.example.musicbase.player

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatterTest {

    @Test
    fun formatDuration_handlesZeroAndNegative() {
        assertEquals("00:00", formatDuration(0L))
        assertEquals("00:00", formatDuration(-5_000L))
    }

    @Test
    fun formatDuration_formatsMinutesAndSeconds() {
        assertEquals("00:09", formatDuration(9_000L))
        assertEquals("03:05", formatDuration(185_000L))
        assertEquals("59:59", formatDuration(3_599_000L))
    }

    @Test
    fun formatDuration_formatsHoursMinutesAndSeconds() {
        assertEquals("1:00:00", formatDuration(3_600_000L))
        assertEquals("1:05:09", formatDuration(3_909_000L))
        assertEquals("12:34:56", formatDuration(45_296_000L))
    }
}
