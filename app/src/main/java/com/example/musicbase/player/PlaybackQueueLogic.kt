package com.example.musicbase.player

import kotlin.random.Random

data class QueueEntry(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationSec: Long = 0L,
    val thumbnailUrl: String = "",
)

/**
 * Pure-Kotlin queue navigation helpers for auto-next, shuffle, and repeat modes.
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
