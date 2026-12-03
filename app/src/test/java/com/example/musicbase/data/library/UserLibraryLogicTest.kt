package com.example.musicbase.data.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserLibraryLogicTest {

    private val trackA = SavedTrack(
        videoId = "dQw4w9WgXcQ",
        title = "Lagu A",
        artist = "Artis Satu",
        durationSec = 210L,
        thumbnailUrl = "https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg",
    )

    private val trackB = SavedTrack(
        videoId = "9bZkp7q19f0",
        title = "Lagu B",
        artist = "Artis Satu",
        durationSec = 240L,
        thumbnailUrl = "https://i.ytimg.com/vi/9bZkp7q19f0/mqdefault.jpg",
    )

    @Test
    fun toggleLiked_addsAndRemovesTrack() {
        val afterAdd = UserLibraryLogic.toggleLiked(emptyList(), trackA, nowMs = 100L)
        assertEquals(1, afterAdd.size)
        assertEquals(100L, afterAdd.first().addedAtMs)

        val afterRemove = UserLibraryLogic.toggleLiked(afterAdd, trackA, nowMs = 200L)
        assertTrue(afterRemove.isEmpty())
    }

    @Test
    fun recordRecent_dedupesMovesToFrontAndCapsSize() {
        val first = UserLibraryLogic.recordRecent(emptyList(), trackA, nowMs = 10L, maxSize = 2)
        val second = UserLibraryLogic.recordRecent(first, trackB, nowMs = 20L, maxSize = 2)
        val replayed = UserLibraryLogic.recordRecent(second, trackA, nowMs = 30L, maxSize = 2)

        assertEquals(listOf(trackA.videoId, trackB.videoId), replayed.map { it.videoId })
        assertEquals(30L, replayed.first().addedAtMs)
    }

    @Test
    fun playlistOperations_createAddRemoveDeleteWorkCleanly() {
        val created = UserLibraryLogic.createPlaylist(emptyList(), "  Malem Santai  ", id = "pl-1", nowMs = 50L)
        assertEquals(1, created.size)
        assertEquals("Malem Santai", created.first().name)

        val withTrack = UserLibraryLogic.addTrackToPlaylist(created, "pl-1", trackA, nowMs = 60L)
        val deduped = UserLibraryLogic.addTrackToPlaylist(withTrack, "pl-1", trackA, nowMs = 70L)
        assertEquals(1, deduped.first().tracks.size)

        val removed = UserLibraryLogic.removeTrackFromPlaylist(deduped, "pl-1", trackA.videoId)
        assertTrue(removed.first().tracks.isEmpty())

        val deleted = UserLibraryLogic.deletePlaylist(removed, "pl-1")
        assertTrue(deleted.isEmpty())
    }

    @Test
    fun removeTrackById_removesOnlyMatchingEntryFromHistory() {
        val history = listOf(trackA, trackB)
        val updated = UserLibraryLogic.removeTrackById(history, trackA.videoId)
        assertEquals(listOf(trackB.videoId), updated.map { it.videoId })
    }

    @Test
    fun extractDistinctArtists_groupsUniqueTracksPerArtist() {
        val snapshot = UserLibrarySnapshot(
            likedTracks = listOf(trackA),
            recentTracks = listOf(trackA, trackB),
        )
        val artists = UserLibraryLogic.extractDistinctArtists(snapshot)
        assertEquals(1, artists.size)
        assertEquals("Artis Satu", artists.first().name)
        assertEquals(2, artists.first().trackCount)
    }
}
