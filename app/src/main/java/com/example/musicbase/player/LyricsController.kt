package com.example.musicbase.player

import com.example.musicbase.data.Track
import com.example.musicbase.data.library.SavedTrack
import com.example.musicbase.data.lyrics.LyricsClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Mengurus pengambilan lirik dan offset per lagu. Dipisah dari ViewModel supaya
 * cache offset dan pembatalan job lirik tidak bercampur dengan logika pemutaran.
 */
class LyricsController(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<PlayerUiState>,
    private val lyricsClient: LyricsClient,
) {

    private var lyricsJob: Job? = null
    private var lastTrackId: Long? = null
    private val offsetByTrackId = HashMap<Long, Long>()

    fun offsetFor(trackId: Long?): Long = trackId?.let { offsetByTrackId[it] } ?: 0L

    fun adjustOffset(trackId: Long?, deltaMs: Long) {
        if (trackId == null) return
        val next = (offsetFor(trackId) + deltaMs).coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)
        offsetByTrackId[trackId] = next
        state.update { it.copy(lyricsOffsetMs = next) }
    }

    fun resetOffset(trackId: Long?) {
        if (trackId == null) return
        offsetByTrackId.remove(trackId)
        state.update { it.copy(lyricsOffsetMs = 0L) }
    }

    fun loadFor(track: Track?, durationMs: Long, savedTrack: SavedTrack?) {
        if (track == null) {
            lastTrackId = null
            lyricsJob?.cancel()
            state.update { it.copy(lyrics = null, isLoadingLyrics = false) }
            return
        }
        if (track.id == lastTrackId) return
        lastTrackId = track.id

        lyricsJob?.cancel()
        lyricsJob = scope.launch {
            state.update { it.copy(lyrics = null, isLoadingLyrics = true) }
            try {
                val cacheKey = savedTrack?.videoId ?: "${track.id}:${track.title}:${track.artist}"
                val durationSec = (durationMs / 1000L).coerceAtLeast(savedTrack?.durationSec ?: 0L)
                val fetched = lyricsClient.fetchLyrics(
                    cacheKey = cacheKey,
                    rawTitle = track.title,
                    rawArtist = track.artist,
                    durationSec = durationSec,
                )
                if (lastTrackId == track.id) {
                    state.update { it.copy(lyrics = fetched, isLoadingLyrics = false) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (lastTrackId == track.id) {
                    state.update { it.copy(lyrics = null, isLoadingLyrics = false) }
                }
            }
        }
    }

    fun cancel() {
        lyricsJob?.cancel()
        lyricsJob = null
        lastTrackId = null
    }

    private companion object {
        const val MIN_OFFSET_MS = -15_000L
        const val MAX_OFFSET_MS = 15_000L
    }
}
