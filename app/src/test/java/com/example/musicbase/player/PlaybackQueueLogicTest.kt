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
}
