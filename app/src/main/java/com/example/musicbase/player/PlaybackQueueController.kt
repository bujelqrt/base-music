package com.example.musicbase.player

/**
 * Pemegang state antrean putar. Semua perubahan indeks, hitungan "Up Next",
 * dan penanda lagu yang sudah diputar lewat sini, jadi ViewModel tidak perlu
 * menghitung pergeseran indeks sendiri.
 */
class PlaybackQueueController {

    var entries: List<QueueEntry> = emptyList()
        private set

    var currentIndex: Int = -1
        private set

    var manualCount: Int = 0
        private set

    val visitedIndices: MutableSet<Int> = HashSet()

    val currentEntry: QueueEntry?
        get() = entries.getOrNull(currentIndex)

    fun seed(entries: List<QueueEntry>, activeVideoId: String) {
        val seeded = PlaybackQueueLogic.seed(entries, activeVideoId)
        this.entries = seeded.queue
        currentIndex = seeded.currentIndex
        manualCount = 0
        visitedIndices.clear()
        if (currentIndex in this.entries.indices) {
            visitedIndices.add(currentIndex)
        }
    }

    fun enqueue(entry: QueueEntry) {
        apply(PlaybackQueueLogic.enqueueTrack(entries, currentIndex, manualCount, entry))
    }

    fun clearManual() {
        apply(PlaybackQueueLogic.clearManualQueue(entries, currentIndex, manualCount))
    }

    fun select(index: Int) {
        if (index !in entries.indices) return
        apply(PlaybackQueueLogic.selectIndex(entries, currentIndex, manualCount, index))
        visitedIndices.add(currentIndex)
    }

    fun remove(index: Int) {
        if (index !in entries.indices || index == currentIndex) return
        apply(PlaybackQueueLogic.removeAt(entries, currentIndex, manualCount, index))
    }

    fun move(fromIndex: Int, toIndex: Int) {
        apply(PlaybackQueueLogic.move(entries, currentIndex, manualCount, fromIndex, toIndex))
    }

    /**
     * Mengambil lagu berikutnya untuk auto-advance. Blok manual dihabiskan dulu,
     * lalu shuffle/repeat dihitung dari [visitedIndices].
     */
    fun advance(shuffleEnabled: Boolean, repeatMode: Int): Int? {
        val manualNext = manualCount > 0 && currentIndex + 1 in entries.indices
        val next = if (manualNext) {
            manualCount = (manualCount - 1).coerceAtLeast(0)
            currentIndex + 1
        } else {
            PlaybackQueueLogic.pickNextIndex(
                queueSize = entries.size,
                currentIndex = currentIndex,
                isShuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                visitedIndices = visitedIndices,
            )
        }
        return next?.takeIf { it in entries.indices }?.also(::markCurrent)
    }

    fun previous(repeatMode: Int): Int? =
        PlaybackQueueLogic.pickPreviousIndex(entries.size, currentIndex, repeatMode)
            ?.takeIf { it in entries.indices }
            ?.also(::markCurrent)

    /** Menambahkan lagu radio di belakang antrean lalu menjadikannya lagu aktif. */
    fun append(newEntries: List<QueueEntry>): Int? {
        val deduped = PlaybackQueueLogic.deduplicateQueue(newEntries)
        if (deduped.isEmpty()) return null
        val startIndex = entries.size
        entries = entries + deduped
        markCurrent(startIndex)
        return startIndex
    }

    /** Mengulang antrean dari awal setelah semua lagu pernah diputar. */
    fun restart(): Int? {
        if (entries.isEmpty()) return null
        visitedIndices.clear()
        markCurrent(0)
        return 0
    }

    fun peekNext(shuffleEnabled: Boolean, repeatMode: Int): Int? = PlaybackQueueLogic.peekNextIndex(
        queueSize = entries.size,
        currentIndex = currentIndex,
        manualQueueCount = manualCount,
        isShuffleEnabled = shuffleEnabled,
        repeatMode = repeatMode,
    )

    private fun apply(state: QueueState) {
        entries = state.queue
        currentIndex = state.currentIndex
        manualCount = state.manualQueueCount
    }

    private fun markCurrent(index: Int) {
        currentIndex = index
        visitedIndices.add(index)
    }
}
