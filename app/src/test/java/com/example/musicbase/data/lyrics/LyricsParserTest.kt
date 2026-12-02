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

    @Test
    fun parseLyricsFile_extractsExactWordLevelTimestamps() {
        val yaml = """
            version: '1.0'
            metadata:
              title: Bunga Maaf
              artist: The Lantis
              duration_ms: 253000
            lines:
            - text: Luka itu ada di sana?
              start_ms: 18920
              end_ms: 24270
              words:
              - text: 'Luka '
                start_ms: 18920
              - text: 'itu '
                start_ms: 19800
              - text: sana?
                start_ms: 22660
        """.trimIndent()

        val lines = LyricsParser.parseLyricsFile(yaml)
        assertEquals(1, lines.size)
        val line = lines.first()
        assertEquals(18_920L, line.timeMs)
        assertEquals(24_270L, line.endTimeMs)
        assertEquals(3, line.words.size)
        assertEquals("Luka ", line.words[0].text)
        assertEquals(18_920L, line.words[0].startMs)
        assertEquals(19_800L, line.words[0].endMs)
        assertEquals(24_270L, line.words[2].endMs)
    }

    @Test
    fun parseLrc_appliesOffsetAndPreservesInterludeEndTime() {
        val lrc = """
            [offset:500]
            [00:10.00]Baris satu
            [00:14.00]
            [00:25.00]Baris dua
        """.trimIndent()

        val lines = LyricsParser.parseLrc(lrc)
        assertEquals(2, lines.size)
        assertEquals(9_500L, lines[0].timeMs)
        assertEquals(13_500L, lines[0].endTimeMs)
        assertEquals(24_500L, lines[1].timeMs)
    }
}
