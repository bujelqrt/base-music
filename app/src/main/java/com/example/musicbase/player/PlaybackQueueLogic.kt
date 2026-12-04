package com.example.musicbase.player

import kotlin.random.Random

data class QueueEntry(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationSec: Long = 0L,
    val thumbnailUrl: String = "",
)

data class QueueState(
    val queue: List<QueueEntry>,
    val currentIndex: Int,
    val manualQueueCount: Int,
)

data class QueueSeedResult(
    val queue: List<QueueEntry>,
    val currentIndex: Int,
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
    ): QueueState {
        val cleanId = entry.videoId.trim()
        if (cleanId.isEmpty()) {
            return QueueState(queue, currentIndex, manualQueueCount.coerceAtLeast(0))
        }
        val cleanEntry = entry.copy(videoId = cleanId)

        if (queue.isEmpty()) {
            return QueueState(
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
        return QueueState(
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
    ): QueueState {
        if (queue.isEmpty() || manualQueueCount <= 0) {
            return QueueState(queue, currentIndex, 0)
        }
        val safeCurrent = currentIndex.coerceIn(-1, queue.lastIndex)
        val start = safeCurrent + 1
        val endExclusive = (start + manualQueueCount).coerceIn(start, queue.size)
        if (start >= endExclusive) {
            return QueueState(queue, safeCurrent, 0)
        }
        val remaining = buildList(queue.size - (endExclusive - start)) {
            for (i in queue.indices) {
                if (i !in start until endExclusive) {
                    add(queue[i])
                }
            }
        }
        return QueueState(
            queue = remaining,
            currentIndex = if (remaining.isEmpty()) -1 else safeCurrent.coerceAtMost(remaining.lastIndex),
            manualQueueCount = 0,
        )
    }

    /**
     * Jumps to an explicit queue index. Skipping past the manual "Up Next" block
     * consumes the manual count; jumping backwards clears it.
     */
    fun selectIndex(
        queue: List<QueueEntry>,
        currentIndex: Int,
        manualQueueCount: Int,
        index: Int,
    ): QueueState {
        if (index !in queue.indices) {
            return QueueState(queue, currentIndex, manualQueueCount.coerceAtLeast(0))
        }
        val nextManual = if (index > currentIndex) {
            (manualQueueCount - (index - currentIndex)).coerceAtLeast(0)
        } else {
            0
        }
        return QueueState(queue, index, nextManual)
    }

    /**
     * Removes one entry without touching the active track. The active index shifts
     * down when the removed entry sits before it.
     */
    fun removeAt(
        queue: List<QueueEntry>,
        currentIndex: Int,
        manualQueueCount: Int,
        index: Int,
    ): QueueState {
        val safeManual = manualQueueCount.coerceAtLeast(0)
        if (index !in queue.indices || index == currentIndex) {
            return QueueState(queue, currentIndex, safeManual)
        }
        val removedManual = index in (currentIndex + 1)..(currentIndex + safeManual)
        val remaining = queue.toMutableList().apply { removeAt(index) }
        val nextIndex = if (index < currentIndex) currentIndex - 1 else currentIndex
        return QueueState(
            queue = remaining,
            currentIndex = nextIndex,
            manualQueueCount = (safeManual - if (removedManual) 1 else 0).coerceAtLeast(0),
        )
    }

    /**
     * Moves one entry. The active index follows the moved entry, or shifts by one
     * when another entry crosses over the active track.
     */
    fun move(
        queue: List<QueueEntry>,
        currentIndex: Int,
        manualQueueCount: Int,
        fromIndex: Int,
        toIndex: Int,
    ): QueueState {
        if (fromIndex !in queue.indices || toIndex !in queue.indices || fromIndex == toIndex) {
            return QueueState(queue, currentIndex, manualQueueCount)
        }
        val mutable = queue.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val nextIndex = when {
            currentIndex == fromIndex -> toIndex
            fromIndex < currentIndex && toIndex >= currentIndex -> currentIndex - 1
            fromIndex > currentIndex && toIndex <= currentIndex -> currentIndex + 1
            else -> currentIndex
        }
        return QueueState(mutable, nextIndex, manualQueueCount)
    }

    /**
     * Seeds a fresh queue: duplicates are dropped, then the active track is located.
     * Falls back to index 0 when the active track is not present.
     */
    fun seed(
        entries: List<QueueEntry>,
        activeVideoId: String,
    ): QueueSeedResult {
        val deduped = deduplicateQueue(entries)
        val found = deduped.indexOfFirst { it.videoId == activeVideoId }
        return QueueSeedResult(
            queue = deduped,
            currentIndex = if (found >= 0) found else 0,
        )
    }

    /**
     * Peeks the next index for preloading. Manual "Up Next" tracks always win;
     * shuffle and repeat-one are not predictable.
     */
    fun peekNextIndex(
        queueSize: Int,
        currentIndex: Int,
        manualQueueCount: Int,
        isShuffleEnabled: Boolean,
        repeatMode: Int,
    ): Int? {
        if (manualQueueCount > 0 && currentIndex + 1 in 0 until queueSize) {
            return currentIndex + 1
        }
        if (isShuffleEnabled || repeatMode == REPEAT_ONE) return null
        val next = currentIndex + 1
        return when {
            next in 0 until queueSize -> next
            repeatMode == REPEAT_ALL && queueSize > 0 -> 0
            else -> null
        }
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
