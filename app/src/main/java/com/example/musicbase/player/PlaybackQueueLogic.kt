package com.example.musicbase.player

import kotlin.random.Random

data class QueueEntry(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationSec: Long = 0L,
    val thumbnailUrl: String = "",
)

data class EnqueueResult(
    val queue: List<QueueEntry>,
    val currentIndex: Int,
    val manualQueueCount: Int,
)

/**
 * Pure-Kotlin queue navigation helpers for auto-next, shuffle, repeat, and manual enqueueing.
 * Kept free of Android/Media3 imports so every edge case runs cleanly in JVM unit tests.
 */
object PlaybackQueueLogic {

    const val REPEAT_OFF = 0
    const val REPEAT_ONE = 1
    const val REPEAT_ALL = 2

    fun deduplicateQueue(entries: List<QueueEntry>): List<QueueEntry> {
        if (entries.isEmpty()) return emptyList()
        val seen = HashSet<String>(entries.size)
        return buildList(entries.size) {
            for (entry in entries) {
                val id = entry.videoId.trim()
                if (id.isNotEmpty() && seen.add(id)) {
                    add(entry.copy(videoId = id))
                }
            }
        }
    }

    /**
     * Inserts [entry] into the manual "Up Next" block right after [currentIndex], preserving
     * FIFO order across consecutive swipes while avoiding duplicates in the upcoming tail.
     */
    fun enqueueTrack(
        queue: List<QueueEntry>,
        currentIndex: Int,
        manualQueueCount: Int,
        entry: QueueEntry,
    ): EnqueueResult {
        val cleanId = entry.videoId.trim()
        if (cleanId.isEmpty()) {
            return EnqueueResult(queue, currentIndex, manualQueueCount.coerceAtLeast(0))
        }
        val cleanEntry = entry.copy(videoId = cleanId)

        if (queue.isEmpty()) {
            return EnqueueResult(
                queue = listOf(cleanEntry),
                currentIndex = -1,
                manualQueueCount = 1,
            )
        }

        val safeCurrent = currentIndex.coerceIn(-1, queue.lastIndex)
        var effectiveManual = manualQueueCount.coerceIn(0, (queue.size - 1 - safeCurrent).coerceAtLeast(0))
        val mutable = queue.toMutableList()

        // Remove any duplicate already sitting in the upcoming portion after safeCurrent
        val existingUpcomingIdx = (safeCurrent + 1 until mutable.size)
            .firstOrNull { mutable[it].videoId == cleanId }
        if (existingUpcomingIdx != null) {
            mutable.removeAt(existingUpcomingIdx)
            if (existingUpcomingIdx <= safeCurrent + effectiveManual) {
                effectiveManual = (effectiveManual - 1).coerceAtLeast(0)
            }
        }

        val insertIndex = (safeCurrent + 1 + effectiveManual).coerceIn(0, mutable.size)
        mutable.add(insertIndex, cleanEntry)
        return EnqueueResult(
            queue = mutable,
            currentIndex = safeCurrent,
            manualQueueCount = effectiveManual + 1,
        )
    }

    /**
     * Removes all manually queued tracks right after [currentIndex], leaving the active track
     * and any auto-queued context tracks untouched.
     */
    fun clearManualQueue(
        queue: List<QueueEntry>,
        currentIndex: Int,
        manualQueueCount: Int,
    ): EnqueueResult {
        if (queue.isEmpty() || manualQueueCount <= 0) {
            return EnqueueResult(queue, currentIndex, 0)
        }
        val safeCurrent = currentIndex.coerceIn(-1, queue.lastIndex)
        val start = safeCurrent + 1
        val endExclusive = (start + manualQueueCount).coerceIn(start, queue.size)
        if (start >= endExclusive) {
            return EnqueueResult(queue, safeCurrent, 0)
        }
        val remaining = buildList(queue.size - (endExclusive - start)) {
            for (i in queue.indices) {
                if (i !in start until endExclusive) {
                    add(queue[i])
                }
            }
        }
        return EnqueueResult(
            queue = remaining,
            currentIndex = if (remaining.isEmpty()) -1 else safeCurrent.coerceAtMost(remaining.lastIndex),
            manualQueueCount = 0,
        )
    }

    /**
     * Picks the next index in [queue] after [currentIndex].
     * Returns null when the queue is exhausted (caller should fetch related radio tracks).
     */
    fun pickNextIndex(
        queueSize: Int,
        currentIndex: Int,
        isShuffleEnabled: Boolean,
        repeatMode: Int,
        visitedIndices: Set<Int> = emptySet(),
        random: Random = Random.Default,
    ): Int? {
        if (queueSize <= 0) return null
        if (currentIndex < 0) return 0
        if (queueSize == 1) {
            return if (repeatMode == REPEAT_ALL || repeatMode == REPEAT_ONE) 0 else null
        }

        if (isShuffleEnabled) {
            val unvisited = (0 until queueSize).filter { it != currentIndex && it !in visitedIndices }
            if (unvisited.isNotEmpty()) {
                return unvisited[random.nextInt(unvisited.size)]
            }
            if (repeatMode == REPEAT_ALL) {
                val others = (0 until queueSize).filter { it != currentIndex }
                return others[random.nextInt(others.size)]
            }
            return null
        }

        val next = currentIndex + 1
        return when {
            next in 0 until queueSize -> next
            repeatMode == REPEAT_ALL -> 0
            else -> null
        }
    }

    /**
     * Picks the previous index in [queue] before [currentIndex].
     * Returns null when already at the start with repeat-all disabled.
     */
    fun pickPreviousIndex(
        queueSize: Int,
        currentIndex: Int,
        repeatMode: Int,
    ): Int? {
        if (queueSize <= 0) return null
        val prev = currentIndex - 1
        return when {
            prev in 0 until queueSize -> prev
            repeatMode == REPEAT_ALL -> queueSize - 1
            else -> null
        }
    }
}
