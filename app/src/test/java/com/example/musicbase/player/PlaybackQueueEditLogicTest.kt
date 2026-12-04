package com.example.musicbase.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackQueueEditLogicTest {

    private fun entry(id: String) = QueueEntry(
        videoId = id,
        title = "Lagu $id",
        artist = "Artis $id",
    )

    @Test
    fun selectIndex_forwardConsumesManualAndBackwardClearsIt() {
        val queue = listOf(entry("a"), entry("b"), entry("c"), entry("d"), entry("e"))

        val toManual = PlaybackQueueLogic.selectIndex(queue, currentIndex = 1, manualQueueCount = 2, index = 2)
        assertEquals(2, toManual.currentIndex)
        assertEquals(1, toManual.manualQueueCount)

        val pastManual = PlaybackQueueLogic.selectIndex(queue, currentIndex = 1, manualQueueCount = 2, index = 4)
        assertEquals(4, pastManual.currentIndex)
        assertEquals(0, pastManual.manualQueueCount)

        val backward = PlaybackQueueLogic.selectIndex(queue, currentIndex = 3, manualQueueCount = 2, index = 1)
        assertEquals(1, backward.currentIndex)
        assertEquals(0, backward.manualQueueCount)
    }

    @Test
    fun selectIndex_invalidIndexLeavesStateUntouched() {
        val queue = listOf(entry("a"), entry("b"))
        val result = PlaybackQueueLogic.selectIndex(queue, currentIndex = 1, manualQueueCount = 1, index = 7)
        assertEquals(queue, result.queue)
        assertEquals(1, result.currentIndex)
        assertEquals(1, result.manualQueueCount)
    }

    @Test
    fun removeAt_beforeCurrentShiftsIndexAndKeepsManual() {
        val queue = listOf(entry("a"), entry("b"), entry("c"), entry("d"))
        val result = PlaybackQueueLogic.removeAt(queue, currentIndex = 2, manualQueueCount = 1, index = 0)
        assertEquals(listOf("b", "c", "d"), result.queue.map { it.videoId })
        assertEquals(1, result.currentIndex)
        assertEquals(1, result.manualQueueCount)
    }

    @Test
    fun removeAt_manualBlockDecrementsCount() {
        val queue = listOf(entry("a"), entry("b"), entry("c"), entry("d"))
        val result = PlaybackQueueLogic.removeAt(queue, currentIndex = 1, manualQueueCount = 1, index = 2)
        assertEquals(listOf("a", "b", "d"), result.queue.map { it.videoId })
        assertEquals(1, result.currentIndex)
        assertEquals(0, result.manualQueueCount)
    }

    @Test
    fun removeAt_currentTrackIsIgnored() {
        val queue = listOf(entry("a"), entry("b"), entry("c"))
        val result = PlaybackQueueLogic.removeAt(queue, currentIndex = 1, manualQueueCount = 1, index = 1)
        assertEquals(queue, result.queue)
        assertEquals(1, result.currentIndex)
        assertEquals(1, result.manualQueueCount)
    }

    @Test
    fun move_activeEntryFollowsNewPosition() {
        val queue = listOf(entry("a"), entry("b"), entry("c"), entry("d"))
        val result = PlaybackQueueLogic.move(queue, currentIndex = 1, manualQueueCount = 1, fromIndex = 1, toIndex = 3)
        assertEquals(listOf("a", "c", "d", "b"), result.queue.map { it.videoId })
        assertEquals(3, result.currentIndex)
        assertEquals(1, result.manualQueueCount)
    }

    @Test
    fun move_crossingCurrentShiftsActiveIndex() {
        val queue = listOf(entry("a"), entry("b"), entry("c"), entry("d"))

        val movedForward = PlaybackQueueLogic.move(queue, currentIndex = 2, manualQueueCount = 0, fromIndex = 0, toIndex = 2)
        assertEquals(listOf("b", "c", "a", "d"), movedForward.queue.map { it.videoId })
        assertEquals(1, movedForward.currentIndex)

        val movedBackward = PlaybackQueueLogic.move(queue, currentIndex = 2, manualQueueCount = 0, fromIndex = 3, toIndex = 1)
        assertEquals(listOf("a", "d", "b", "c"), movedBackward.queue.map { it.videoId })
        assertEquals(3, movedBackward.currentIndex)
    }

    @Test
    fun seed_deduplicatesAndFindsActiveTrack() {
        val result = PlaybackQueueLogic.seed(
            entries = listOf(entry("a"), entry("b"), entry("a"), entry("c")),
            activeVideoId = "b",
        )
        assertEquals(listOf("a", "b", "c"), result.queue.map { it.videoId })
        assertEquals(1, result.currentIndex)
    }

    @Test
    fun seed_fallsBackToZeroWhenActiveMissingOrEmpty() {
        val missing = PlaybackQueueLogic.seed(listOf(entry("a"), entry("b")), activeVideoId = "zzz")
        assertEquals(0, missing.currentIndex)

        val empty = PlaybackQueueLogic.seed(emptyList(), activeVideoId = "a")
        assertEquals(0, empty.currentIndex)
        assertEquals(emptyList<QueueEntry>(), empty.queue)
    }

    @Test
    fun peekNextIndex_prefersManualAndRespectsShuffleAndRepeat() {
        assertEquals(
            2,
            PlaybackQueueLogic.peekNextIndex(4, currentIndex = 1, manualQueueCount = 1, isShuffleEnabled = false, repeatMode = PlaybackQueueLogic.REPEAT_OFF),
        )
        assertNull(
            PlaybackQueueLogic.peekNextIndex(4, currentIndex = 1, manualQueueCount = 0, isShuffleEnabled = true, repeatMode = PlaybackQueueLogic.REPEAT_OFF),
        )
        assertNull(
            PlaybackQueueLogic.peekNextIndex(4, currentIndex = 1, manualQueueCount = 0, isShuffleEnabled = false, repeatMode = PlaybackQueueLogic.REPEAT_ONE),
        )
        assertEquals(
            0,
            PlaybackQueueLogic.peekNextIndex(4, currentIndex = 3, manualQueueCount = 0, isShuffleEnabled = false, repeatMode = PlaybackQueueLogic.REPEAT_ALL),
        )
        assertNull(
            PlaybackQueueLogic.peekNextIndex(4, currentIndex = 3, manualQueueCount = 0, isShuffleEnabled = false, repeatMode = PlaybackQueueLogic.REPEAT_OFF),
        )
    }
}
