package com.example.musicbase.player

import com.example.musicbase.data.stats.ListeningStatsLogic
import com.example.musicbase.data.stats.ListeningStatsSnapshot
import com.example.musicbase.data.stats.ListeningStatsStore
import com.example.musicbase.data.stats.VinylMilestoneLogic
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Statistik mendengarkan: memuat, mencatat lagu yang diputar, dan mengosongkan.
 */
class ListeningStatsController(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<PlayerUiState>,
    private val store: ListeningStatsStore,
) {

    private var loadJob: Job? = null

    fun load() {
        loadJob = scope.launch {
            val stats = store.load()
            state.update { it.copy(listeningStats = stats) }
        }
    }

    fun recordPlay(
        videoId: String,
        title: String,
        artist: String,
        thumbnailUrl: String,
        durationMs: Long,
        nowMs: Long,
    ) {
        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val nextStats = ListeningStatsLogic.recordPlay(
            snapshot = state.value.listeningStats,
            videoId = videoId,
            title = title,
            artist = artist,
            thumbnailUrl = thumbnailUrl,
            durationMs = durationMs,
            nowMs = nowMs,
            isNightHour = VinylMilestoneLogic.isNightHour(currentHour),
        )
        state.update { it.copy(listeningStats = nextStats) }
        scope.launch { store.save(nextStats) }
    }

    fun clear() {
        val empty = ListeningStatsSnapshot()
        state.update { it.copy(listeningStats = empty) }
        scope.launch { store.save(empty) }
    }

    fun cancel() {
        loadJob?.cancel()
        loadJob = null
    }
}
