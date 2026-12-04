package com.example.musicbase.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackQueueControllerTest {

    private fun entry(id: String) = QueueEntry(
        videoId = id,
        title = "Lagu $id",
        artist = "Artis $id",
    )

    private fun controller(vararg ids: String): PlaybackQueueController =
        PlaybackQueueController().apply {
            seed(ids.map(::entry), ids.first())
        }

    @Test
    fun seed_setsActiveTrackAndVisitedIndex() {
        val queue = controller("a", "b", "c")
        assertEquals(listOf("a", "b", "c"), queue.entries.map { it.videoId })
        assertEquals(0, queue.currentIndex)
        assertEquals(0, queue.manualCount)
        assertEquals(setOf(0), queue.visitedIndices)
        assertEquals("a", queue.currentEntry?.videoId)
    }

    @Test
    fun advance_consumesManualTracksBeforeAutoQueue() {
        val queue = controller("a", "b", "c")
        queue.enqueue(entry("x"))
        queue.enqueue(entry("y"))
        assertEquals(2, queue.manualCount)

        assertEquals(1, queue.advance(shuffleEnabled = false, repeatMode = PlaybackQueueLogic.REPEAT_OFF))
        assertEquals("x", queue.currentEntry?.videoId)
        assertEquals(1, queue.manualCount)

        assertEquals(2, queue.advance(shuffleEnabled = false, repeatMode = PlaybackQueueLogic.REPEAT_OFF))
        assertEquals("y", queue.currentEntry?.videoId)
        assertEquals(0, queue.manualCount)

        assertEquals(3, queue.advance(shuffleEnabled = false, repeatMode = PlaybackQueueLogic.REPEAT_OFF))
        assertEquals("b", queue.currentEntry?.videoId)
    }

    @Test
    fun advance_stopsAtEndUnlessRepeatAll() {
        val queue = controller("a", "b")
        queue.select(1)
        assertNull(queue.advance(shuffleEnabled = false, repeatMode = PlaybackQueueLogic.REPEAT_OFF))

        assertEquals(0, queue.advance(shuffleEnabled = false, repeatMode = PlaybackQueueLogic.REPEAT_ALL))
        assertEquals("a", queue.currentEntry?.videoId)
    }

    @Test
    fun previous_wrapsOnlyOnRepeatAll() {
        val queue = controller("a", "b", "c")
        assertEquals("c", queue.let { it.previous(PlaybackQueueLogic.REPEAT_ALL); it.currentEntry?.videoId })
        assertEquals(2, queue.currentIndex)
        assertEquals("b", queue.let { it.previous(PlaybackQueueLogic.REPEAT_OFF); it.currentEntry?.videoId })
    }

    @Test
    fun append_addsAtEndAndActivatesFirstNewTrack() {
        val queue = controller("a", "b")
        val index = queue.append(listOf(entry("c"), entry("d"), entry("c")))
        assertEquals(2, index)
        assertEquals(listOf("a", "b", "c", "d"), queue.entries.map { it.videoId })
        assertEquals(2, queue.currentIndex)
        assertTrue(2 in queue.visitedIndices)
        assertNull(queue.append(emptyList()))
    }

    @Test
    fun restart_clearsVisitedAndReturnsToStart() {
        val queue = controller("a", "b", "c")
        queue.select(2)
        assertEquals(0, queue.restart())
        assertEquals(0, queue.currentIndex)
        assertEquals(setOf(0), queue.visitedIndices)
    }

    @Test
    fun peekNext_followsManualAndRepeatRules() {
        val queue = controller("a", "b", "c")
        assertEquals(1, queue.peekNext(shuffleEnabled = false, repeatMode = PlaybackQueueLogic.REPEAT_OFF))
        queue.enqueue(entry("x"))
        assertEquals(1, queue.peekNext(shuffleEnabled = false, repeatMode = PlaybackQueueLogic.REPEAT_OFF))

        val shuffled = controller("a", "b", "c")
        assertNull(shuffled.peekNext(shuffleEnabled = true, repeatMode = PlaybackQueueLogic.REPEAT_OFF))
        assertNull(shuffled.peekNext(shuffleEnabled = false, repeatMode = PlaybackQueueLogic.REPEAT_ONE))
    }

    @Test
    fun removeAndMove_delegateToQueueLogic() {
        val queue = controller("a", "b", "c")
        queue.move(fromIndex = 0, toIndex = 2)
        assertEquals(listOf("b", "c", "a"), queue.entries.map { it.videoId })
        assertEquals(2, queue.currentIndex)

        queue.remove(1)
        assertEquals(listOf("b", "a"), queue.entries.map { it.videoId })
        assertEquals(1, queue.currentIndex)
    }
}
