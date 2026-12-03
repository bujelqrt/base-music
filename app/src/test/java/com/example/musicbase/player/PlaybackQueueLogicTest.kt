package com.example.musicbase.player

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackQueueLogicTest {

    @Test
    fun deduplicateQueue_removesBlankAndDuplicateVideoIdsPreservingOrder() {
        val input = listOf(
            QueueEntry("abc12345678", "Lagu 1", "Artis 1"),
            QueueEntry("   ", "Kosong", "Artis"),
            QueueEntry("def12345678", "Lagu 2", "Artis 2"),
            QueueEntry("abc12345678", "Lagu 1 Duplikat", "Artis 1"),
        )
        val result = PlaybackQueueLogic.deduplicateQueue(input)
        assertEquals(2, result.size)
        assertEquals("abc12345678", result[0].videoId)
        assertEquals("def12345678", result[1].videoId)
    }

    @Test
    fun pickNextIndex_handlesSequentialAndRepeatAllAndExhaustion() {
        assertEquals(
            1,
            PlaybackQueueLogic.pickNextIndex(
                queueSize = 3,
                currentIndex = 0,
                isShuffleEnabled = false,
                repeatMode = PlaybackQueueLogic.REPEAT_OFF,
            ),
        )
        assertNull(
            PlaybackQueueLogic.pickNextIndex(
                queueSize = 3,
                currentIndex = 2,
                isShuffleEnabled = false,
                repeatMode = PlaybackQueueLogic.REPEAT_OFF,
            ),
        )
        assertEquals(
            0,
            PlaybackQueueLogic.pickNextIndex(
                queueSize = 3,
                currentIndex = 2,
                isShuffleEnabled = false,
                repeatMode = PlaybackQueueLogic.REPEAT_ALL,
            ),
        )
    }

    @Test
    fun pickNextIndex_shuffleAvoidsVisitedAndExhaustsCleanly() {
        val next = PlaybackQueueLogic.pickNextIndex(
            queueSize = 3,
            currentIndex = 0,
            isShuffleEnabled = true,
            repeatMode = PlaybackQueueLogic.REPEAT_OFF,
            visitedIndices = setOf(0, 1),
            random = Random(42),
        )
        assertEquals(2, next)

        val exhausted = PlaybackQueueLogic.pickNextIndex(
            queueSize = 3,
            currentIndex = 2,
            isShuffleEnabled = true,
            repeatMode = PlaybackQueueLogic.REPEAT_OFF,
            visitedIndices = setOf(0, 1, 2),
            random = Random(42),
        )
        assertNull(exhausted)

        val wrapped = PlaybackQueueLogic.pickNextIndex(
            queueSize = 3,
            currentIndex = 2,
            isShuffleEnabled = true,
            repeatMode = PlaybackQueueLogic.REPEAT_ALL,
            visitedIndices = setOf(0, 1, 2),
            random = Random(42),
        )
        assertTrue(wrapped in listOf(0, 1))
    }

    @Test
    fun pickPreviousIndex_movesBackwardAndWrapsOnRepeatAll() {
        assertEquals(1, PlaybackQueueLogic.pickPreviousIndex(3, 2, PlaybackQueueLogic.REPEAT_OFF))
        assertNull(PlaybackQueueLogic.pickPreviousIndex(3, 0, PlaybackQueueLogic.REPEAT_OFF))
        assertEquals(2, PlaybackQueueLogic.pickPreviousIndex(3, 0, PlaybackQueueLogic.REPEAT_ALL))
    }

    @Test
    fun enqueueTrack_insertsFifoAfterCurrentAndMovesUpcomingDuplicate() {
        val a = QueueEntry("vidA", "Lagu A", "Artis A")
        val b = QueueEntry("vidB", "Lagu B", "Artis B")
        val c = QueueEntry("vidC", "Lagu C", "Artis C")
        val x = QueueEntry("vidX", "Lagu X", "Artis X")
        val y = QueueEntry("vidY", "Lagu Y", "Artis Y")

        val step1 = PlaybackQueueLogic.enqueueTrack(listOf(a, b, c), currentIndex = 0, manualQueueCount = 0, entry = x)
        assertEquals(listOf("vidA", "vidX", "vidB", "vidC"), step1.queue.map { it.videoId })
        assertEquals(0, step1.currentIndex)
        assertEquals(1, step1.manualQueueCount)

        val step2 = PlaybackQueueLogic.enqueueTrack(step1.queue, step1.currentIndex, step1.manualQueueCount, entry = y)
        assertEquals(listOf("vidA", "vidX", "vidY", "vidB", "vidC"), step2.queue.map { it.videoId })
        assertEquals(2, step2.manualQueueCount)

        // Swiping an already-upcoming item (C) promotes it into the manual queue without duplication
        val step3 = PlaybackQueueLogic.enqueueTrack(step2.queue, step2.currentIndex, step2.manualQueueCount, entry = c)
        assertEquals(listOf("vidA", "vidX", "vidY", "vidC", "vidB"), step3.queue.map { it.videoId })
        assertEquals(3, step3.manualQueueCount)
    }

    @Test
    fun enqueueTrack_handlesEmptyQueueAndAllowsNextPick() {
        val x = QueueEntry("vidX", "Lagu X", "Artis X")
        val result = PlaybackQueueLogic.enqueueTrack(emptyList(), currentIndex = -1, manualQueueCount = 0, entry = x)
        assertEquals(listOf("vidX"), result.queue.map { it.videoId })
        assertEquals(-1, result.currentIndex)
        assertEquals(1, result.manualQueueCount)
        assertEquals(
            0,
            PlaybackQueueLogic.pickNextIndex(
                queueSize = result.queue.size,
                currentIndex = result.currentIndex,
                isShuffleEnabled = false,
                repeatMode = PlaybackQueueLogic.REPEAT_OFF,
            ),
        )
    }

    @Test
    fun clearManualQueue_removesOnlyManualBlockPreservingCurrentAndUpcomingContext() {
        val a = QueueEntry("vidA", "Lagu A", "Artis A")
        val x = QueueEntry("vidX", "Lagu X", "Artis X")
        val y = QueueEntry("vidY", "Lagu Y", "Artis Y")
        val b = QueueEntry("vidB", "Lagu B", "Artis B")

        val cleared = PlaybackQueueLogic.clearManualQueue(
            queue = listOf(a, x, y, b),
            currentIndex = 0,
            manualQueueCount = 2,
        )
        assertEquals(listOf("vidA", "vidB"), cleared.queue.map { it.videoId })
        assertEquals(0, cleared.currentIndex)
        assertEquals(0, cleared.manualQueueCount)
    }
}
