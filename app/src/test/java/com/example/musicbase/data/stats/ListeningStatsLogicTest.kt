package com.example.musicbase.data.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class ListeningStatsLogicTest {

    @Test
    fun recordPlay_aggregatesTrackCountsAndArtistRankings() {
        var snapshot = ListeningStatsSnapshot()
        snapshot = ListeningStatsLogic.recordPlay(
            snapshot = snapshot,
            videoId = "id1",
            title = "Bunga Maaf",
            artist = "The Lantis",
            thumbnailUrl = "https://img/1",
            durationMs = 250_000L,
            nowMs = 1_000L,
        )
        snapshot = ListeningStatsLogic.recordPlay(
            snapshot = snapshot,
            videoId = "id1",
            title = "Bunga Maaf",
            artist = "The Lantis",
            thumbnailUrl = "https://img/1",
            durationMs = 250_000L,
            nowMs = 2_000L,
        )
        snapshot = ListeningStatsLogic.recordPlay(
            snapshot = snapshot,
            videoId = "id2",
            title = "Nina",
            artist = ".Feast",
            thumbnailUrl = "https://img/2",
            durationMs = 400_000L,
            nowMs = 3_000L,
        )

        assertEquals(3, snapshot.totalPlays)
        assertEquals(900_000L, snapshot.totalListenMs)

        val topTracks = ListeningStatsLogic.topTracks(snapshot, limit = 5)
        assertEquals(2, topTracks.size)
        assertEquals("id1", topTracks[0].videoId)
        assertEquals(2, topTracks[0].playCount)

        val topArtists = ListeningStatsLogic.topArtists(snapshot, limit = 5)
        assertEquals("The Lantis", topArtists[0].artist)
        assertEquals(2, topArtists[0].playCount)
        assertEquals(".Feast", topArtists[1].artist)
        assertEquals(1, topArtists[1].playCount)
    }

    @Test
    fun formatDurationSummary_formatsMinutesAndHoursCleanly() {
        assertEquals("0 mnt", ListeningStatsLogic.formatDurationSummary(0L))
        assertEquals("42 mnt", ListeningStatsLogic.formatDurationSummary(42L * 60_000L))
        assertEquals("2 jam", ListeningStatsLogic.formatDurationSummary(120L * 60_000L))
        assertEquals("2 jam 15 mnt", ListeningStatsLogic.formatDurationSummary(135L * 60_000L))
    }
}
