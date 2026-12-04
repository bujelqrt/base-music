package com.example.musicbase.player

import android.content.Context
import com.example.musicbase.R
import com.example.musicbase.data.lyrics.LyricsParser
import com.example.musicbase.data.offline.DownloadedTrack
import com.example.musicbase.data.offline.OfflineDownloadStore
import com.example.musicbase.data.settings.AudioQualitySelector
import com.example.musicbase.data.youtube.YouTubeAudioStream
import com.example.musicbase.data.youtube.YouTubeMusicClient
import com.example.musicbase.data.youtube.YouTubeMusicParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Unduhan offline: memuat daftar, mengunduh lagu aktif dengan retry, dan menghapus file.
 */
class DownloadController(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<PlayerUiState>,
    private val appContext: Context,
    private val youTubeMusicClient: YouTubeMusicClient,
    private val offlineDownloadStore: OfflineDownloadStore,
    private val fallbackStreamsByTrackId: MutableMap<Long, List<YouTubeAudioStream>>,
) {

    private var job: Job? = null

    fun load() {
        scope.launch {
            val loaded = offlineDownloadStore.loadAll()
            state.update { it.copy(downloadedTracks = loaded) }
        }
    }

    fun downloadCurrentTrack() {
        val saved = state.value.currentSavedTrack ?: return
        if (state.value.downloadingVideoId != null) return
        if (state.value.downloadedTracks.any { it.videoId == saved.videoId }) return

        job?.cancel()
        job = scope.launch {
            state.update {
                it.copy(
                    downloadingVideoId = saved.videoId,
                    onlineErrorMessage = null,
                )
            }
            try {
                val trackId = YouTubeMusicParser.toStableNegativeTrackId(saved.videoId)
                val quality = state.value.audioPreferences.quality
                val (cleanTitle, cleanArtist) = LyricsParser.cleanQueryMetadata(saved.title, saved.artist)

                // Selalu resolve URL baru: URL stream lama (mis. dari sesi putar yang sudah
                // beberapa menit) bisa kedaluwarsa dan dibalas HTTP 403 oleh googlevideo.
                var lastError: Exception? = null
                var downloaded: DownloadedTrack? = null
                for (attempt in 1..DOWNLOAD_ATTEMPTS) {
                    val resolved = youTubeMusicClient.resolve(saved.videoId)
                    val orderedStreams = AudioQualitySelector.orderStreamsForQuality(
                        streams = resolved.audio,
                        quality = quality,
                    )
                    val targetStream = orderedStreams.firstOrNull()
                        ?: throw IllegalStateException("Tidak ada stream audio untuk diunduh")
                    fallbackStreamsByTrackId[trackId] = orderedStreams

                    try {
                        downloaded = offlineDownloadStore.downloadTrack(
                            videoId = saved.videoId,
                            title = cleanTitle.ifBlank { saved.title },
                            artist = cleanArtist.ifBlank { saved.artist },
                            durationSec = saved.durationSec,
                            thumbnailUrl = saved.thumbnailUrl,
                            streamUrl = targetStream.url,
                            ext = targetStream.ext,
                            expectedBytes = targetStream.bytes,
                        )
                        break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                        if (attempt == DOWNLOAD_ATTEMPTS) throw e
                        delay(DOWNLOAD_RETRY_DELAY_MS)
                    }
                }

                val result = downloaded
                    ?: throw (lastError ?: IllegalStateException("Unduhan gagal"))
                state.update { current ->
                    val updated = listOf(result) + current.downloadedTracks.filter { it.videoId != result.videoId }
                    current.copy(
                        downloadedTracks = updated,
                        downloadingVideoId = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        downloadingVideoId = null,
                        onlineErrorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: appContext.getString(R.string.download_error_generic),
                    )
                }
            }
        }
    }

    fun delete(videoId: String) {
        scope.launch {
            val remaining = offlineDownloadStore.deleteTrack(videoId)
            state.update { it.copy(downloadedTracks = remaining) }
        }
    }

    fun clearAll() {
        scope.launch {
            val empty = offlineDownloadStore.clearAll()
            state.update { it.copy(downloadedTracks = empty) }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }

    private companion object {
        const val DOWNLOAD_ATTEMPTS = 2
        const val DOWNLOAD_RETRY_DELAY_MS = 600L
    }
}
