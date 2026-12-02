package com.example.musicbase.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.musicbase.R
import com.example.musicbase.data.MusicRepository
import com.example.musicbase.data.Track
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val tracks: List<Track> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
)

class PlayerViewModel(
    private val appContext: Context,
    private val musicRepository: MusicRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var pendingPlayIndex: Int? = null
    private var isNowPlayingVisible: Boolean = false
    private var positionPollingJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncFromController()
            updatePositionPolling()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromController()
            updatePositionPolling()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromController()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(isShuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _uiState.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            syncPositionOnly()
        }
    }

    init {
        connectToService()
    }

    private fun connectToService() {
        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, MusicService::class.java),
        )
        val future = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                val connected = try {
                    future.get()
                } catch (_: Exception) {
                    return@addListener
                }
                controller = connected
                connected.addListener(playerListener)
                syncFromController()
                updatePositionPolling()

                val queuedIndex = pendingPlayIndex
                if (queuedIndex != null) {
                    pendingPlayIndex = null
                    playFromList(queuedIndex)
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    fun loadTracks() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val loaded = musicRepository.loadTracks()
                _uiState.update { state ->
                    state.copy(
                        tracks = loaded,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
                syncFromController()
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = appContext.getString(R.string.error_load_library),
                    )
                }
            }
        }
    }

    fun playFromList(index: Int) {
        val tracks = _uiState.value.tracks
        if (index !in tracks.indices) return
        val mediaController = controller
        if (mediaController == null) {
            pendingPlayIndex = index
            return
        }

        val mediaItems = tracks.map { track ->
            MediaItem.Builder()
                .setMediaId(track.id.toString())
                .setUri(track.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .setArtworkUri(track.artworkUri)
                        .build(),
                )
                .build()
        }

        mediaController.setMediaItems(mediaItems, index, 0L)
        mediaController.prepare()
        mediaController.play()
        syncFromController()
        updatePositionPolling()
    }

    fun togglePlayPause() {
        val mediaController = controller ?: return
        if (mediaController.isPlaying) {
            mediaController.pause()
        } else if (mediaController.mediaItemCount > 0) {
            mediaController.play()
        }
    }

    fun skipNext() {
        val mediaController = controller ?: return
        if (mediaController.hasNextMediaItem()) {
            mediaController.seekToNextMediaItem()
        } else {
            mediaController.seekToNext()
        }
    }

    fun skipPrevious() {
        val mediaController = controller ?: return
        mediaController.seekToPrevious()
    }

    fun seekTo(positionMs: Long) {
        val mediaController = controller ?: return
        val maxDuration = _uiState.value.durationMs.coerceAtLeast(0L)
        val clamped = positionMs.coerceIn(0L, maxDuration)
        mediaController.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    fun toggleShuffle() {
        val mediaController = controller ?: return
        mediaController.shuffleModeEnabled = !mediaController.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val mediaController = controller ?: return
        val nextMode = when (mediaController.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        mediaController.repeatMode = nextMode
    }

    fun setNowPlayingVisible(visible: Boolean) {
        if (isNowPlayingVisible == visible) return
        isNowPlayingVisible = visible
        if (visible) {
            syncPositionOnly()
        }
        updatePositionPolling()
    }

    private fun updatePositionPolling() {
        val shouldPoll = isNowPlayingVisible && _uiState.value.isPlaying && controller != null
        if (!shouldPoll) {
            positionPollingJob?.cancel()
            positionPollingJob = null
            return
        }
        if (positionPollingJob?.isActive == true) return

        positionPollingJob = viewModelScope.launch {
            while (isActive) {
                syncPositionOnly()
                delay(500L)
            }
        }
    }

    private fun syncPositionOnly() {
        val mediaController = controller ?: return
        val position = mediaController.currentPosition.coerceAtLeast(0L)
        val duration = resolveDuration(mediaController, _uiState.value.currentTrack)
        _uiState.update { it.copy(positionMs = position, durationMs = duration) }
    }

    private fun syncFromController() {
        val mediaController = controller ?: return
        val activeItem = mediaController.currentMediaItem
        val currentTrack = resolveTrack(activeItem)
        val duration = resolveDuration(mediaController, currentTrack)
        val position = mediaController.currentPosition.coerceAtLeast(0L)

        _uiState.update {
            it.copy(
                currentTrack = currentTrack,
                isPlaying = mediaController.isPlaying,
                positionMs = position,
                durationMs = duration,
                isShuffleEnabled = mediaController.shuffleModeEnabled,
                repeatMode = mediaController.repeatMode,
            )
        }
    }

    private fun resolveTrack(mediaItem: MediaItem?): Track? {
        if (mediaItem == null) return null
        val id = mediaItem.mediaId.toLongOrNull()
        if (id != null) {
            _uiState.value.tracks.firstOrNull { it.id == id }?.let { return it }
        }
        val metadata = mediaItem.mediaMetadata
        val title = metadata.title?.toString()?.takeIf { it.isNotBlank() }
            ?: appContext.getString(R.string.unknown_title)
        val artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() }
            ?: appContext.getString(R.string.unknown_artist)
        val album = metadata.albumTitle?.toString().orEmpty()
        return Track(
            id = id ?: -1L,
            title = title,
            artist = artist,
            album = album,
            durationMs = 0L,
            uri = mediaItem.localConfiguration?.uri ?: Uri.EMPTY,
            artworkUri = metadata.artworkUri,
        )
    }

    private fun resolveDuration(mediaController: MediaController, currentTrack: Track?): Long {
        val playerDuration = mediaController.duration
        return if (playerDuration != C.TIME_UNSET && playerDuration >= 0L) {
            playerDuration
        } else {
            currentTrack?.durationMs?.coerceAtLeast(0L) ?: 0L
        }
    }

    override fun onCleared() {
        positionPollingJob?.cancel()
        controller?.removeListener(playerListener)
        controllerFuture?.let(MediaController::releaseFuture)
        controller = null
        controllerFuture = null
        super.onCleared()
    }

    companion object {
        fun provideFactory(
            appContext: Context,
            musicRepository: MusicRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(PlayerViewModel::class.java)) {
                    return PlayerViewModel(appContext.applicationContext, musicRepository) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
