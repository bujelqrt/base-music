package com.example.musicbase.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParserTest {

    @Test
    fun cleanQueryMetadata_stripsYouTubeNoiseAndSplitsArtistTitle() {
        val (title1, artist1) = LyricsParser.cleanQueryMetadata(
            rawTitle = "NOAH - Yang Terdalam (Official Music Video)",
            rawArtist = "NOAH OFFICIAL",
        )
        assertEquals("Yang Terdalam", title1)
        assertEquals("NOAH", artist1)

        val (title2, artist2) = LyricsParser.cleanQueryMetadata(
            rawTitle = "Ada titik-titik di ujung doa (Official Lyric Video) | Album",
            rawArtist = "Sal Priadi - Topic",
        )
        assertEquals("Ada titik-titik di ujung doa", title2)
        assertEquals("Sal Priadi", artist2)
    }

    @Test
    fun parseLrc_parsesTimestampsSortsAndHandlesMultiTags() {
        val sample = """
            [00:12.92]Doa keselamatan penutup malam
            [00:01.15]Ada titik-titik di ujung doa
            [00:18.91][01:02.500]Yang harus diisi nama
            [00:25.00]
        """.trimIndent()

        val lines = LyricsParser.parseLrc(sample)
        assertEquals(4, lines.size)
        assertEquals(1_150L, lines[0].timeMs)
        assertEquals("Ada titik-titik di ujung doa", lines[0].text)
        assertEquals(12_920L, lines[1].timeMs)
        assertEquals(18_910L, lines[2].timeMs)
        assertEquals(62_500L, lines[3].timeMs)
        assertEquals("Yang harus diisi nama", lines[3].text)
    }

    @Test
    fun findActiveLineIndex_tracksPlaybackPositionAccurately() {
        val lines = listOf(
            LyricsLine(1_000L, "Line 1"),
            LyricsLine(12_000L, "Line 2"),
            LyricsLine(24_000L, "Line 3"),
        )
        assertEquals(-1, LyricsParser.findActiveLineIndex(lines, 500L))
        assertEquals(0, LyricsParser.findActiveLineIndex(lines, 1_000L))
        assertEquals(0, LyricsParser.findActiveLineIndex(lines, 11_999L))
        assertEquals(1, LyricsParser.findActiveLineIndex(lines, 15_000L))
        assertEquals(2, LyricsParser.findActiveLineIndex(lines, 50_000L))
    }

    @Test
    fun pickBestLyrics_prefersSyncedClosestDurationAndFallsBackToPlain() {
        val candidates = listOf(
            LyricsCandidate(
                trackName = "Song",
                artistName = "Artist",
                durationSec = 200L,
                syncedLyrics = "",
                plainLyrics = "Plain only",
            ),
            LyricsCandidate(
                trackName = "Song (Extended)",
                artistName = "Artist",
                durationSec = 400L,
                syncedLyrics = "[00:05.00]Wrong version",
                plainLyrics = "",
            ),
            LyricsCandidate(
                trackName = "Song",
                artistName = "Artist",
                durationSec = 205L,
                syncedLyrics = "[00:05.00]Exact match",
                plainLyrics = "",
            ),
        )
        val picked = LyricsParser.pickBestLyrics(candidates, expectedDurationSec = 204L)
        assertNotNull(picked)
        assertTrue(picked!!.isSynced)
        assertEquals("Exact match", picked.lines.first().text)

        val plainOnly = LyricsParser.pickBestLyrics(listOf(candidates[0]), expectedDurationSec = 200L)
        assertNotNull(plainOnly)
        assertFalse(plainOnly!!.isSynced)
        assertEquals("Plain only", plainOnly.lines.first().text)
    }
}
