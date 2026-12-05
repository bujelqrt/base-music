package com.example.musicbase.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.musicbase.R
import com.example.musicbase.data.Track
import com.example.musicbase.data.library.SavedArtist
import com.example.musicbase.data.library.SavedTrack
import com.example.musicbase.data.library.UserLibraryLogic
import com.example.musicbase.data.library.UserLibrarySnapshot
import com.example.musicbase.data.library.UserLibraryStore
import com.example.musicbase.data.library.UserPlaylist
import com.example.musicbase.data.lyrics.LyricsClient
import com.example.musicbase.data.lyrics.LyricsParser
import com.example.musicbase.data.lyrics.TrackLyrics
import com.example.musicbase.data.offline.DownloadedTrack
import com.example.musicbase.data.offline.OfflineDownloadStore
import com.example.musicbase.data.platform.PlatformTrack
import com.example.musicbase.data.platform.SpotifyCatalog
import com.example.musicbase.data.settings.AudioPreferences
import com.example.musicbase.data.settings.AudioQuality
import com.example.musicbase.data.settings.AudioQualitySelector
import com.example.musicbase.data.settings.AudioSettingsStore
import com.example.musicbase.data.stats.ListeningStatsLogic
import com.example.musicbase.data.stats.ListeningStatsSnapshot
import com.example.musicbase.data.stats.ListeningStatsStore
import com.example.musicbase.data.stats.VinylMilestoneLogic
import com.example.musicbase.data.youtube.HomeFeedCacheStore
import com.example.musicbase.data.youtube.YouTubeAudioStream
import com.example.musicbase.data.youtube.YouTubeHomeSection
import com.example.musicbase.data.youtube.YouTubeMusicClient
import com.example.musicbase.data.youtube.YouTubeMusicParser
import com.example.musicbase.data.youtube.YouTubeCollectionItem
import com.example.musicbase.data.youtube.YouTubeSearchItem
import com.example.musicbase.data.youtube.YouTubeStreamHeaderRegistry
import com.example.musicbase.data.youtube.YouTubeTrackResult
import com.google.common.util.concurrent.ListenableFuture
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class QueueToastEvent(
    val id: Long,
    val trackTitle: String,
)

enum class SearchFilter {
    ALL,
    PLAYLIST,
    SONG,
    ALBUM,
}

data class PlayerUiState(
    val homeSections: List<YouTubeHomeSection> = emptyList(),
    val isLoadingHome: Boolean = false,
    val homeErrorMessage: String? = null,
    val selectedMoodId: String = "all",
    val searchSuggestions: List<String> = emptyList(),
    val searchResults: List<YouTubeSearchItem> = emptyList(),
    val searchAlbums: List<YouTubeCollectionItem> = emptyList(),
    val searchPlaylists: List<YouTubeCollectionItem> = emptyList(),
    val isSearchingCollections: Boolean = false,
    val isSuggestionMode: Boolean = false,
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val selectedCollection: YouTubeCollectionItem? = null,
    val collectionTracks: List<YouTubeSearchItem> = emptyList(),
    val isLoadingCollection: Boolean = false,
    val collectionErrorMessage: String? = null,
    val spotifyResults: List<PlatformTrack> = emptyList(),
    val isSearchingSpotify: Boolean = false,
    val spotifyErrorMessage: String? = null,
    val isSearchingCatalog: Boolean = false,
    val hasSearchedCatalog: Boolean = false,
    val resolvingVideoId: String? = null,
    val onlineTracks: List<Track> = emptyList(),
    val onlineQualityByTrackId: Map<Long, String> = emptyMap(),
    val likedTracks: List<SavedTrack> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val recentTracks: List<SavedTrack> = emptyList(),
    val savedArtists: List<SavedArtist> = emptyList(),
    val currentSavedTrack: SavedTrack? = null,
    val isCurrentTrackLiked: Boolean = false,
    val isSearchingOnline: Boolean = false,
    val onlineErrorMessage: String? = null,
    val currentTrack: Track? = null,
    val lyrics: TrackLyrics? = null,
    val isLoadingLyrics: Boolean = false,
    val lyricsOffsetMs: Long = 0L,
    val listeningStats: ListeningStatsSnapshot = ListeningStatsSnapshot(),
    val equalizerState: EqualizerUiState = EqualizerUiState(),
    val audioPreferences: AudioPreferences = AudioPreferences(),
    val downloadedTracks: List<DownloadedTrack> = emptyList(),
    val downloadingVideoId: String? = null,
    val queueEntries: List<QueueEntry> = emptyList(),
    val queueIndex: Int = -1,
    val manualQueueCount: Int = 0,
    val queueToastEvent: QueueToastEvent? = null,
    val sleepTimerRemainingMs: Long? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
)

class PlayerViewModel(
    private val appContext: Context,
    private val playbackCache: PlaybackCache,
    private val youTubeMusicClient: YouTubeMusicClient,
    private val homeFeedCacheStore: HomeFeedCacheStore,
    private val userLibraryStore: UserLibraryStore,
    private val listeningStatsStore: ListeningStatsStore,
    private val audioSettingsStore: AudioSettingsStore,
    private val offlineDownloadStore: OfflineDownloadStore,
    private val lyricsClient: LyricsClient,
    private val platformCatalog: SpotifyCatalog,
) : ViewModel() {

    private var defaultHomeCache: List<YouTubeHomeSection> =
        homeFeedCacheStore.loadCachedOrDefaultSync()

    private val _uiState = MutableStateFlow(
        PlayerUiState(
            homeSections = defaultHomeCache,
            audioPreferences = audioSettingsStore.load(),
        ),
    )
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var pendingPlayOnlineIndex: Int? = null
    private var isNowPlayingVisible: Boolean = false
    private var positionPollingJob: Job? = null
    private var homeFeedJob: Job? = null
    private var searchSuggestJob: Job? = null
    private var searchCatalogJob: Job? = null
    private var collectionSearchJob: Job? = null
    private var collectionTracksJob: Job? = null
    private var spotifySearchJob: Job? = null
    private var searchOnlineJob: Job? = null
    private var autoAdvanceJob: Job? = null
    private var downloadJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lyricsJob: Job? = null
    private val equalizerManager = AudioEqualizerManager()
    private var lastLyricsTrackId: Long? = null
    private var lastAutoEndedTrackId: Long? = null
    private var hasRefreshedHomeFromNetwork: Boolean = false
    private var appShuffleEnabled: Boolean = false
    private var autoPlaylistFilter: Boolean = false
    private var appRepeatMode: Int = Player.REPEAT_MODE_OFF
    private var playbackQueue: List<QueueEntry> = emptyList()
    private var queueIndex: Int = -1
    private var manualQueueCount: Int = 0
    private var queueToastSeq: Long = 0L
    private val visitedQueueIndices = HashSet<Int>()
    private val playedVideoIds = HashSet<String>()
    private val savedTrackById = HashMap<Long, SavedTrack>()
    private val fallbackStreamsByTrackId = HashMap<Long, List<YouTubeAudioStream>>()
    private val streamAttemptByTrackId = HashMap<Long, Int>()
    private val streamRefreshAttemptsByTrackId = HashMap<Long, Int>()
    private var streamRefreshJob: Job? = null
    private var preloadJob: Job? = null
    private var preloadedTrack: PreloadedTrack? = null
    private var preloadFailedVideoId: String? = null
    private var playbackHealthJob: Job? = null
    private val lyricsOffsetByTrackId = HashMap<Long, Long>()

    private data class PreloadedTrack(
        val videoId: String,
        val result: YouTubeTrackResult,
    )

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            playbackHealthJob?.cancel()
            if (isPlaying) {
                playbackHealthJob = viewModelScope.launch {
                    delay(PLAYBACK_HEALTHY_AFTER_MS)
                    _uiState.value.currentTrack?.id?.let { trackId ->
                        streamRefreshAttemptsByTrackId[trackId] = 0
                    }
                }
            }
            syncFromController()
            updatePositionPolling()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromController()
            updatePositionPolling()
            if (playbackState == Player.STATE_ENDED && appRepeatMode != Player.REPEAT_MODE_ONE) {
                val endedTrackId = _uiState.value.currentTrack?.id
                if (endedTrackId != null &&
                    endedTrackId != lastAutoEndedTrackId &&
                    searchOnlineJob?.isActive != true &&
                    autoAdvanceJob?.isActive != true
                ) {
                    lastAutoEndedTrackId = endedTrackId
                    advanceToNextTrack()
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromController()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            // Queue shuffle is managed in PlayerViewModel so ExoPlayer's single-item window stays accurate
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            // Only REPEAT_MODE_ONE is delegated to ExoPlayer; REPEAT_MODE_ALL wraps playbackQueue
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            syncPositionOnly()
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "Player error", error)
            val state = _uiState.value
            val activeTrack = state.currentTrack
            val fallbackEnabled = state.audioPreferences.streamFallbackEnabled

            // ERROR_CODE_FAILED_RUNTIME_CHECK = IllegalStateException/IllegalArgumentException
            // dari thread playback. Cache Media3 adalah sumber paling baru di jalur ini, jadi
            // matikan cache lalu ulangi lagu sekali lewat jaringan murni.
            if (activeTrack != null &&
                error.errorCode == PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK &&
                !playbackCache.isCacheBypassed()
            ) {
                playbackCache.bypassCache()
                val videoId = savedTrackById[activeTrack.id]?.videoId
                if (!videoId.isNullOrBlank() && streamRefreshJob?.isActive != true) {
                    streamRefreshJob = viewModelScope.launch {
                        refreshStreamsAndResume(activeTrack.id, videoId, state.positionMs)
                    }
                    return
                }
            }
            if (activeTrack != null && fallbackEnabled) {
                val savedVideoId = savedTrackById[activeTrack.id]?.videoId
                val attempts = streamRefreshAttemptsByTrackId[activeTrack.id] ?: 0
                // URL googlevideo bisa kedaluwarsa/ditolak di tengah lagu. Resolve ulang
                // sekali dan lanjutkan dari posisi terakhir, bukan mengulang dari 0 detik.
                if (!savedVideoId.isNullOrBlank() &&
                    attempts < MAX_STREAM_REFRESH_ATTEMPTS &&
                    streamRefreshJob?.isActive != true
                ) {
                    streamRefreshAttemptsByTrackId[activeTrack.id] = attempts + 1
                    streamRefreshJob = viewModelScope.launch {
                        refreshStreamsAndResume(activeTrack.id, savedVideoId, state.positionMs)
                    }
                    return
                }

                if (playNextCachedStream(activeTrack.id, state.positionMs)) return
            }

            val streamMeta = activeTrack?.uri?.toString()?.let { url ->
                val cfg = YouTubeStreamHeaderRegistry.configFor(url)
                val mode = if (cfg.useQueryRange) "qrange" else "hrange"
                val probed = if (cfg.probeSucceeded) "ok" else "unprobed"
                "[${cfg.clientTag}/$mode/$probed]"
            }
            val deepestCause = generateSequence<Throwable>(error) { it.cause }.lastOrNull()
            val causeDetail = deepestCause?.let { cause ->
                val message = cause.message?.trim()?.takeIf { msg -> msg.isNotEmpty() }
                message ?: buildString {
                    append(cause.javaClass.simpleName)
                    cause.stackTrace.firstOrNull()?.let { frame ->
                        append(" @ ")
                        append(frame.className.substringAfterLast('.'))
                        append('.')
                        append(frame.methodName)
                        append(':')
                        append(frame.lineNumber)
                    }
                }
            }?.take(140)
            val diagnostic = buildString {
                if (streamMeta != null) {
                    append(streamMeta)
                    append(" ")
                }
                append(error.errorCodeName)
                if (causeDetail != null) {
                    append(": ")
                    append(causeDetail)
                }
            }
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    onlineErrorMessage = "${appContext.getString(R.string.youtube_error_playback)} ($diagnostic)",
                )
            }
            updatePositionPolling()
        }
    }

    init {
        MediaControlCallbackRegistry.register(
            onSkipNext = ::skipNext,
            onSkipPrevious = ::skipPrevious,
        )
        connectToService()
        loadUserLibrary()
        loadListeningStats()
        loadDownloads()
        viewModelScope.launch { playbackCache.cleanupExpired() }
        equalizerManager.setNormalizeVolume(_uiState.value.audioPreferences.normalizeVolume)
        MonoAudioRegistry.setEnabled(_uiState.value.audioPreferences.monoAudioEnabled)
    }

    private fun loadDownloads() {
        viewModelScope.launch {
            val loaded = offlineDownloadStore.loadAll()
            _uiState.update { it.copy(downloadedTracks = loaded) }
        }
    }

    fun setAudioQuality(quality: AudioQuality) {
        val next = _uiState.value.audioPreferences.copy(quality = quality)
        audioSettingsStore.save(next)
        _uiState.update { it.copy(audioPreferences = next) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 10)
        val next = _uiState.value.audioPreferences.copy(crossfadeSeconds = clamped)
        audioSettingsStore.save(next)
        _uiState.update { it.copy(audioPreferences = next) }
        if (clamped == 0) {
            controller?.volume = 1f
        }
    }

    fun setNormalizeVolume(enabled: Boolean) {
        val next = _uiState.value.audioPreferences.copy(normalizeVolume = enabled)
        audioSettingsStore.save(next)
        _uiState.update { it.copy(audioPreferences = next) }
        equalizerManager.setNormalizeVolume(enabled)
    }

    fun setAutoplayEnabled(enabled: Boolean) {
        val next = _uiState.value.audioPreferences.copy(autoplayEnabled = enabled)
        audioSettingsStore.save(next)
        _uiState.update { it.copy(audioPreferences = next) }
    }

    fun setGaplessEnabled(enabled: Boolean) {
        val next = _uiState.value.audioPreferences.copy(gaplessEnabled = enabled)
        audioSettingsStore.save(next)
        _uiState.update { it.copy(audioPreferences = next) }
        if (!enabled) {
            clearPreloadedTrack()
        }
    }

    fun setMonoAudioEnabled(enabled: Boolean) {
        val next = _uiState.value.audioPreferences.copy(monoAudioEnabled = enabled)
        audioSettingsStore.save(next)
        _uiState.update { it.copy(audioPreferences = next) }
        MonoAudioRegistry.setEnabled(enabled)
    }

    fun setStreamFallbackEnabled(enabled: Boolean) {
        val next = _uiState.value.audioPreferences.copy(streamFallbackEnabled = enabled)
        audioSettingsStore.save(next)
        _uiState.update { it.copy(audioPreferences = next) }
    }

    fun retryCurrentPlayback() {
        val saved = _uiState.value.currentSavedTrack ?: return
        val trackId = YouTubeMusicParser.toStableNegativeTrackId(saved.videoId)
        val positionMs = _uiState.value.positionMs.coerceAtLeast(0L)
        streamRefreshAttemptsByTrackId[trackId] = 0
        streamAttemptByTrackId[trackId] = 0
        clearPreloadedTrack()
        _uiState.update { it.copy(onlineErrorMessage = null) }
        resolveAndPlayOnline(
            queryOrUrl = saved.videoId,
            targetVideoId = saved.videoId,
            preserveQueue = true,
            startPositionMs = positionMs,
            forceOnline = true,
        )
    }

    fun downloadCurrentTrack() {
        val saved = _uiState.value.currentSavedTrack ?: return
        if (_uiState.value.downloadingVideoId != null) return
        if (_uiState.value.downloadedTracks.any { it.videoId == saved.videoId }) return

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    downloadingVideoId = saved.videoId,
                    onlineErrorMessage = null,
                )
            }
            try {
                val trackId = YouTubeMusicParser.toStableNegativeTrackId(saved.videoId)
                val quality = _uiState.value.audioPreferences.quality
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
                _uiState.update { state ->
                    val updated = listOf(result) + state.downloadedTracks.filter { it.videoId != result.videoId }
                    state.copy(
                        downloadedTracks = updated,
                        downloadingVideoId = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        downloadingVideoId = null,
                        onlineErrorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: appContext.getString(R.string.download_error_generic),
                    )
                }
            }
        }
    }

    fun playDownloadedTrack(track: DownloadedTrack) {
        val allDownloads = _uiState.value.downloadedTracks
        val entries = allDownloads.map { dl ->
            QueueEntry(
                videoId = dl.videoId,
                title = dl.title,
                artist = dl.artist,
                durationSec = dl.durationSec,
                thumbnailUrl = dl.thumbnailUrl,
            )
        }
        seedPlaybackQueue(entries, activeVideoId = track.videoId)
        resolveAndPlayOnline(
            queryOrUrl = track.videoId,
            targetVideoId = track.videoId,
            preserveQueue = true,
        )
    }

    fun deleteDownloadedTrack(videoId: String) {
        viewModelScope.launch {
            val remaining = offlineDownloadStore.deleteTrack(videoId)
            _uiState.update { it.copy(downloadedTracks = remaining) }
        }
    }

    fun clearAllDownloads() {
        viewModelScope.launch {
            val empty = offlineDownloadStore.clearAll()
            _uiState.update { it.copy(downloadedTracks = empty) }
        }
    }

    fun playQueueIndex(index: Int) {
        if (index !in playbackQueue.indices) return
        manualQueueCount = if (index > queueIndex) {
            (manualQueueCount - (index - queueIndex)).coerceAtLeast(0)
        } else {
            0
        }
        queueIndex = index
        visitedQueueIndices.add(index)
        publishQueueState()
        val target = playbackQueue[index]
        resolveAndPlayOnline(
            queryOrUrl = target.videoId,
            targetVideoId = target.videoId,
            preserveQueue = true,
        )
    }

    fun enqueueTrack(entry: QueueEntry) {
        if (entry.videoId.isBlank()) return
        val result = PlaybackQueueLogic.enqueueTrack(
            queue = playbackQueue,
            currentIndex = queueIndex,
            manualQueueCount = manualQueueCount,
            entry = entry,
        )
        playbackQueue = result.queue
        queueIndex = result.currentIndex
        manualQueueCount = result.manualQueueCount
        clearPreloadedTrack()
        val (cleanTitle, _) = LyricsParser.cleanQueryMetadata(entry.title, entry.artist)
        val displayTitle = cleanTitle.ifBlank { entry.title.trim() }
        val toastEvent = QueueToastEvent(
            id = ++queueToastSeq,
            trackTitle = displayTitle,
        )
        _uiState.update {
            it.copy(
                queueEntries = playbackQueue,
                queueIndex = queueIndex,
                manualQueueCount = manualQueueCount,
                queueToastEvent = toastEvent,
            )
        }
    }

    fun clearManualQueue() {
        val result = PlaybackQueueLogic.clearManualQueue(
            queue = playbackQueue,
            currentIndex = queueIndex,
            manualQueueCount = manualQueueCount,
        )
        playbackQueue = result.queue
        queueIndex = result.currentIndex
        manualQueueCount = result.manualQueueCount
        clearPreloadedTrack()
        publishQueueState()
    }

    fun clearQueueToast(eventId: Long) {
        _uiState.update { state ->
            if (state.queueToastEvent?.id == eventId) {
                state.copy(queueToastEvent = null)
            } else {
                state
            }
        }
    }

    fun removeFromQueue(index: Int) {
        if (index !in playbackQueue.indices || index == queueIndex) return
        if (index in (queueIndex + 1)..(queueIndex + manualQueueCount)) {
            manualQueueCount = (manualQueueCount - 1).coerceAtLeast(0)
        }
        val mutable = playbackQueue.toMutableList()
        mutable.removeAt(index)
        playbackQueue = mutable
        if (index < queueIndex) {
            queueIndex -= 1
        }
        clearPreloadedTrack()
        publishQueueState()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in playbackQueue.indices || toIndex !in playbackQueue.indices || fromIndex == toIndex) return
        val mutable = playbackQueue.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        playbackQueue = mutable
        queueIndex = when {
            queueIndex == fromIndex -> toIndex
            fromIndex < queueIndex && toIndex >= queueIndex -> queueIndex - 1
            fromIndex > queueIndex && toIndex <= queueIndex -> queueIndex + 1
            else -> queueIndex
        }
        clearPreloadedTrack()
        publishQueueState()
    }

    private fun publishQueueState() {
        _uiState.update {
            it.copy(
                queueEntries = playbackQueue,
                queueIndex = queueIndex,
                manualQueueCount = manualQueueCount,
            )
        }
    }

    private fun loadListeningStats() {
        viewModelScope.launch {
            val stats = listeningStatsStore.load()
            _uiState.update { it.copy(listeningStats = stats) }
        }
    }

    fun clearRecentHistory() {
        persistLibrary { snapshot ->
            snapshot.copy(recentTracks = emptyList())
        }
    }

    fun removeRecentTrack(videoId: String) {
        persistLibrary { snapshot ->
            snapshot.copy(
                recentTracks = UserLibraryLogic.removeTrackById(snapshot.recentTracks, videoId),
            )
        }
    }

    fun clearListeningStats() {
        val empty = ListeningStatsSnapshot()
        _uiState.update { it.copy(listeningStats = empty) }
        viewModelScope.launch {
            listeningStatsStore.save(empty)
        }
    }

    fun refreshEqualizer() {
        val eqState = equalizerManager.refreshState()
        _uiState.update { it.copy(equalizerState = eqState) }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        val eqState = equalizerManager.setEnabled(enabled)
        _uiState.update { it.copy(equalizerState = eqState) }
    }

    fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) {
        val eqState = equalizerManager.setBandLevel(bandIndex, levelMb)
        _uiState.update { it.copy(equalizerState = eqState) }
    }

    fun applyEqualizerPreset(presetIndex: Int) {
        val eqState = equalizerManager.applyPreset(presetIndex)
        _uiState.update { it.copy(equalizerState = eqState) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingMs = null) }
            return
        }
        val targetEndMs = System.currentTimeMillis() + minutes * 60_000L
        _uiState.update { it.copy(sleepTimerRemainingMs = minutes * 60_000L) }
        sleepTimerJob = viewModelScope.launch {
            while (isActive) {
                val remaining = (targetEndMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _uiState.update { it.copy(sleepTimerRemainingMs = remaining) }
                if (remaining <= 0L) {
                    controller?.pause()
                    _uiState.update { it.copy(sleepTimerRemainingMs = null) }
                    break
                }
                delay(1_000L)
            }
        }
    }

    private fun loadUserLibrary() {
        viewModelScope.launch {
            val snapshot = userLibraryStore.load()
            indexSavedTracks(snapshot)
            applyLibrarySnapshot(snapshot)
        }
    }

    private fun indexSavedTracks(snapshot: UserLibrarySnapshot) {
        snapshot.likedTracks.forEach { saved ->
            savedTrackById[YouTubeMusicParser.toStableNegativeTrackId(saved.videoId)] = saved
        }
        snapshot.recentTracks.forEach { saved ->
            savedTrackById[YouTubeMusicParser.toStableNegativeTrackId(saved.videoId)] = saved
        }
        snapshot.playlists.forEach { playlist ->
            playlist.tracks.forEach { saved ->
                savedTrackById[YouTubeMusicParser.toStableNegativeTrackId(saved.videoId)] = saved
            }
        }
    }

    private fun applyLibrarySnapshot(snapshot: UserLibrarySnapshot) {
        val artists = UserLibraryLogic.extractDistinctArtists(snapshot)
        _uiState.update { state ->
            val currentSaved = state.currentTrack?.let { savedTrackById[it.id] } ?: state.currentSavedTrack
            val isLiked = currentSaved != null && snapshot.likedTracks.any { it.videoId == currentSaved.videoId }
            state.copy(
                likedTracks = snapshot.likedTracks,
                playlists = snapshot.playlists,
                recentTracks = snapshot.recentTracks,
                savedArtists = artists,
                currentSavedTrack = currentSaved,
                isCurrentTrackLiked = isLiked,
            )
        }
    }

    private fun persistLibrary(transform: (UserLibrarySnapshot) -> UserLibrarySnapshot) {
        val currentState = _uiState.value
        val before = UserLibrarySnapshot(
            likedTracks = currentState.likedTracks,
            playlists = currentState.playlists,
            recentTracks = currentState.recentTracks,
        )
        val after = transform(before)
        indexSavedTracks(after)
        applyLibrarySnapshot(after)
        viewModelScope.launch {
            userLibraryStore.save(after)
        }
    }

    fun toggleLikeCurrentTrack() {
        val saved = _uiState.value.currentSavedTrack ?: return
        toggleLikeSavedTrack(saved)
    }

    fun toggleLikeSavedTrack(track: SavedTrack) {
        val now = System.currentTimeMillis()
        persistLibrary { snapshot ->
            snapshot.copy(
                likedTracks = UserLibraryLogic.toggleLiked(snapshot.likedTracks, track, now),
            )
        }
    }

    fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        persistLibrary { snapshot ->
            snapshot.copy(
                playlists = UserLibraryLogic.createPlaylist(snapshot.playlists, trimmed, id, now),
            )
        }
    }

    fun deletePlaylist(playlistId: String) {
        persistLibrary { snapshot ->
            snapshot.copy(
                playlists = UserLibraryLogic.deletePlaylist(snapshot.playlists, playlistId),
            )
        }
    }

    fun addTrackToPlaylist(playlistId: String, track: SavedTrack) {
        val now = System.currentTimeMillis()
        persistLibrary { snapshot ->
            snapshot.copy(
                playlists = UserLibraryLogic.addTrackToPlaylist(snapshot.playlists, playlistId, track, now),
            )
        }
    }

    fun addCurrentTrackToPlaylist(playlistId: String) {
        val saved = _uiState.value.currentSavedTrack ?: return
        addTrackToPlaylist(playlistId, saved)
    }

    fun removeTrackFromPlaylist(playlistId: String, videoId: String) {
        persistLibrary { snapshot ->
            snapshot.copy(
                playlists = UserLibraryLogic.removeTrackFromPlaylist(snapshot.playlists, playlistId, videoId),
            )
        }
    }

    fun playSavedTrack(track: SavedTrack) {
        val state = _uiState.value
        val contextTracks = state.playlists
            .firstOrNull { playlist -> playlist.tracks.any { it.videoId == track.videoId } }
            ?.tracks
            ?: state.likedTracks.takeIf { list -> list.any { it.videoId == track.videoId } }
            ?: state.recentTracks.takeIf { list -> list.any { it.videoId == track.videoId } }
            ?: emptyList()

        val entries = buildList {
            if (contextTracks.isNotEmpty()) {
                contextTracks.forEach { add(it.toQueueEntry()) }
            } else {
                add(track.toQueueEntry())
                state.homeSections.forEach { section ->
                    section.items.forEach { add(it.toQueueEntry()) }
                }
            }
        }
        seedPlaybackQueue(entries, activeVideoId = track.videoId)
        resolveAndPlayOnline(
            queryOrUrl = track.videoId,
            targetVideoId = track.videoId,
            preserveQueue = true,
        )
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

                val queuedOnlineIndex = pendingPlayOnlineIndex
                if (queuedOnlineIndex != null) {
                    pendingPlayOnlineIndex = null
                    playOnlineFromList(queuedOnlineIndex)
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    fun loadHomeFeed(forceRefresh: Boolean = false) {
        val current = _uiState.value
        if (!forceRefresh && hasRefreshedHomeFromNetwork && defaultHomeCache.isNotEmpty() && current.selectedMoodId == "all") {
            _uiState.update {
                it.copy(
                    homeSections = defaultHomeCache,
                    isLoadingHome = false,
                    homeErrorMessage = null,
                )
            }
            return
        }
        if (current.isLoadingHome && !forceRefresh) return

        val showSpinner = current.homeSections.isEmpty()
        homeFeedJob?.cancel()
        homeFeedJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedMoodId = "all",
                    isLoadingHome = showSpinner,
                    homeErrorMessage = null,
                )
            }
            try {
                val sections = youTubeMusicClient.loadHomeSections()
                defaultHomeCache = sections
                hasRefreshedHomeFromNetwork = true
                homeFeedCacheStore.save(sections)
                if (_uiState.value.selectedMoodId == "all") {
                    _uiState.update {
                        it.copy(
                            homeSections = sections,
                            isLoadingHome = false,
                            homeErrorMessage = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { state ->
                    state.copy(
                        isLoadingHome = false,
                        homeErrorMessage = if (state.homeSections.isEmpty()) {
                            appContext.getString(R.string.home_error_load)
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    fun selectMood(moodId: String, moodTitle: String, query: String?) {
        val isToggleOff = moodId != "all" && _uiState.value.selectedMoodId == moodId
        if (moodId == "all" || query == null || isToggleOff) {
            homeFeedJob?.cancel()
            _uiState.update {
                it.copy(
                    selectedMoodId = "all",
                    homeSections = defaultHomeCache,
                    isLoadingHome = false,
                    homeErrorMessage = null,
                )
            }
            if (!hasRefreshedHomeFromNetwork) {
                loadHomeFeed(forceRefresh = false)
            }
            return
        }

        homeFeedJob?.cancel()
        homeFeedJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedMoodId = moodId,
                    isLoadingHome = true,
                    homeErrorMessage = null,
                )
            }
            try {
                val items = youTubeMusicClient.searchTracks(
                    query = query,
                    limit = 14,
                    shortSongsOnly = true,
                )
                val sections = if (items.isNotEmpty()) {
                    listOf(YouTubeHomeSection(id = moodId, title = moodTitle, items = items))
                } else {
                    emptyList()
                }
                _uiState.update {
                    it.copy(
                        homeSections = sections,
                        isLoadingHome = false,
                        homeErrorMessage = if (sections.isEmpty()) {
                            appContext.getString(R.string.search_empty_results)
                        } else {
                            null
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingHome = false,
                        homeErrorMessage = appContext.getString(R.string.home_error_load),
                    )
                }
            }
        }
    }

    fun onSearchQueryTyping(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            clearSearch()
            return
        }
        if (YouTubeMusicParser.extractVideoId(trimmed) != null) {
            searchSuggestJob?.cancel()
            searchCatalogJob?.cancel()
            collectionSearchJob?.cancel()
            spotifySearchJob?.cancel()
            _uiState.update {
                it.copy(
                    searchSuggestions = emptyList(),
                    searchAlbums = emptyList(),
                    searchPlaylists = emptyList(),
                    isSearchingCatalog = false,
                    isSearchingSpotify = false,
                    spotifyResults = emptyList(),
                )
            }
            return
        }

        val playlistIntent = applyPlaylistIntent(trimmed)
        if (isGenericPlaylistQuery(trimmed)) {
            // Kueri hanya "playlist": tampilkan saran pencarian (mis. "playlist jawa")
            // agar pengguna memilih playlist yang diinginkan, bukan hasil acak.
            searchCatalogJob?.cancel()
            collectionSearchJob?.cancel()
            spotifySearchJob?.cancel()
            _uiState.update {
                it.copy(
                    searchResults = emptyList(),
                    searchAlbums = emptyList(),
                    searchPlaylists = emptyList(),
                    spotifyResults = emptyList(),
                    spotifyErrorMessage = null,
                    isSearchingCatalog = false,
                    isSearchingCollections = false,
                    isSearchingSpotify = false,
                    hasSearchedCatalog = false,
                    onlineErrorMessage = null,
                    isSuggestionMode = true,
                )
            }
            searchSuggestJob?.cancel()
            searchSuggestJob = viewModelScope.launch {
                delay(170L)
                val suggestions = youTubeMusicClient.fetchSearchSuggestions(trimmed, limit = 10)
                if (suggestions.isEmpty()) {
                    searchCatalog(trimmed)
                    return@launch
                }
                _uiState.update { it.copy(searchSuggestions = suggestions) }
            }
            return
        }
        if (_uiState.value.isSuggestionMode) {
            _uiState.update { it.copy(isSuggestionMode = false) }
        }
        if (!playlistIntent && trimmed.length >= MIN_SPOTIFY_QUERY_LENGTH) {
            startSpotifySearch(trimmed, limit = 8)
        }

        searchSuggestJob?.cancel()
        searchSuggestJob = viewModelScope.launch {
            delay(170L)
            val suggestions = youTubeMusicClient.fetchSearchSuggestions(trimmed, limit = 5)
            _uiState.update { it.copy(searchSuggestions = suggestions) }
        }

        searchCatalogJob?.cancel()
        searchCatalogJob = viewModelScope.launch {
            delay(320L)
            _uiState.update {
                it.copy(
                    isSearchingCatalog = true,
                    hasSearchedCatalog = true,
                    onlineErrorMessage = null,
                )
            }
            try {
                val results = youTubeMusicClient.searchTracks(
                    query = trimmed,
                    limit = 10,
                    shortSongsOnly = false,
                )
                _uiState.update {
                    it.copy(
                        searchResults = results,
                        isSearchingCatalog = false,
                        onlineErrorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isSearchingCatalog = false) }
            }
        }

        startCollectionSearch(trimmed, delayMs = 360L)
    }

    fun searchCatalog(queryOrUrl: String) {
        val trimmed = queryOrUrl.trim()
        if (trimmed.isEmpty()) {
            clearSearch()
            return
        }

        searchSuggestJob?.cancel()
        if (YouTubeMusicParser.extractVideoId(trimmed) != null) {
            collectionSearchJob?.cancel()
            _uiState.update {
                it.copy(
                    searchSuggestions = emptyList(),
                    searchAlbums = emptyList(),
                    searchPlaylists = emptyList(),
                )
            }
            resolveAndPlayOnline(trimmed)
            return
        }

        val playlistIntent = applyPlaylistIntent(trimmed)
        if (_uiState.value.isSuggestionMode) {
            _uiState.update { it.copy(isSuggestionMode = false) }
        }
        if (!playlistIntent && trimmed.length >= MIN_SPOTIFY_QUERY_LENGTH) {
            startSpotifySearch(trimmed, limit = 10)
        }

        searchCatalogJob?.cancel()
        searchCatalogJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    searchSuggestions = emptyList(),
                    isSearchingCatalog = true,
                    hasSearchedCatalog = true,
                    onlineErrorMessage = null,
                )
            }
            try {
                val results = youTubeMusicClient.searchTracks(
                    query = trimmed,
                    limit = 15,
                    shortSongsOnly = false,
                )
                _uiState.update {
                    it.copy(
                        searchResults = results,
                        isSearchingCatalog = false,
                        onlineErrorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSearchingCatalog = false,
                        onlineErrorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: appContext.getString(R.string.youtube_error_generic),
                    )
                }
            }
        }

        startCollectionSearch(trimmed, delayMs = 0L)
    }

    private fun startCollectionSearch(query: String, delayMs: Long) {
        collectionSearchJob?.cancel()
        collectionSearchJob = viewModelScope.launch {
            if (delayMs > 0L) delay(delayMs)
            _uiState.update {
                it.copy(
                    searchAlbums = emptyList(),
                    searchPlaylists = emptyList(),
                    isSearchingCollections = true,
                )
            }
            try {
                val result = youTubeMusicClient.searchCollections(
                    query = query,
                    limitPerKind = 6,
                    playlistLimit = 20,
                )
                _uiState.update {
                    it.copy(
                        searchAlbums = result.albums,
                        searchPlaylists = result.playlists,
                        isSearchingCollections = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        searchAlbums = emptyList(),
                        searchPlaylists = emptyList(),
                        isSearchingCollections = false,
                    )
                }
            }
        }
    }

    fun setSearchFilter(filter: SearchFilter) {
        autoPlaylistFilter = false
        _uiState.update { it.copy(searchFilter = filter) }
    }

    /**
     * Saat kueri jelas meminta playlist (mis. "playlist gen z"), tampilkan playlist saja
     * agar hasil tidak didominasi lagu satuan. Filter manual pengguna tidak ditimpa.
     */
    private fun applyPlaylistIntent(query: String): Boolean {
        val lower = query.lowercase(Locale.US)
        val wantsPlaylist = PLAYLIST_INTENT_KEYWORDS.any { lower.contains(it) }
        when {
            wantsPlaylist -> {
                autoPlaylistFilter = true
                if (_uiState.value.searchFilter != SearchFilter.PLAYLIST) {
                    _uiState.update { it.copy(searchFilter = SearchFilter.PLAYLIST) }
                }
            }
            autoPlaylistFilter -> {
                autoPlaylistFilter = false
                _uiState.update { it.copy(searchFilter = SearchFilter.ALL) }
            }
        }
        return wantsPlaylist
    }

    /**
     * Kueri yang hanya berisi kata umum seperti "playlist" tidak bisa dijadikan
     * pencarian langsung: hasinya acak. Untuk itu tampilkan saran pencarian dulu.
     */
    private fun isGenericPlaylistQuery(query: String): Boolean {
        val normalized = query.trim().lowercase(Locale.US).replace(WHITESPACE_REGEX, " ")
        return normalized in GENERIC_PLAYLIST_QUERIES
    }

    fun openSearchCollection(collection: YouTubeCollectionItem) {
        collectionTracksJob?.cancel()
        _uiState.update {
            it.copy(
                selectedCollection = collection,
                collectionTracks = emptyList(),
                isLoadingCollection = true,
                collectionErrorMessage = null,
            )
        }
        collectionTracksJob = viewModelScope.launch {
            try {
                val tracks = youTubeMusicClient.fetchCollectionTracks(collection)
                _uiState.update {
                    it.copy(
                        collectionTracks = tracks,
                        isLoadingCollection = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingCollection = false,
                        collectionErrorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: appContext.getString(R.string.search_collection_error),
                    )
                }
            }
        }
    }

    fun closeSearchCollection() {
        collectionTracksJob?.cancel()
        _uiState.update {
            it.copy(
                selectedCollection = null,
                collectionTracks = emptyList(),
                isLoadingCollection = false,
                collectionErrorMessage = null,
            )
        }
    }

    fun playSearchCollectionShuffled() {
        val tracks = _uiState.value.collectionTracks
        if (tracks.isEmpty()) return
        val shuffled = tracks.shuffled()
        val first = shuffled.first()
        seedPlaybackQueue(
            entries = shuffled.map { it.toQueueEntry() },
            activeVideoId = first.videoId,
        )
        resolveAndPlayOnline(
            queryOrUrl = first.videoId,
            targetVideoId = first.videoId,
            preserveQueue = true,
        )
    }

    fun playSearchCollectionTrack(item: YouTubeSearchItem) {
        val tracks = _uiState.value.collectionTracks
        if (tracks.none { it.videoId == item.videoId }) {
            playYouTubeItem(item)
            return
        }
        seedPlaybackQueue(
            entries = tracks.map { it.toQueueEntry() },
            activeVideoId = item.videoId,
        )
        resolveAndPlayOnline(
            queryOrUrl = item.videoId,
            targetVideoId = item.videoId,
            preserveQueue = true,
        )
    }

    fun clearSearch() {
        searchSuggestJob?.cancel()
        searchCatalogJob?.cancel()
        collectionSearchJob?.cancel()
        collectionTracksJob?.cancel()
        spotifySearchJob?.cancel()
        autoPlaylistFilter = false
        _uiState.update {
            it.copy(
                searchSuggestions = emptyList(),
                searchResults = emptyList(),
                searchAlbums = emptyList(),
                searchPlaylists = emptyList(),
                isSearchingCollections = false,
                isSuggestionMode = false,
                searchFilter = SearchFilter.ALL,
                selectedCollection = null,
                collectionTracks = emptyList(),
                isLoadingCollection = false,
                collectionErrorMessage = null,
                spotifyResults = emptyList(),
                isSearchingSpotify = false,
                spotifyErrorMessage = null,
                isSearchingCatalog = false,
                hasSearchedCatalog = false,
                onlineErrorMessage = null,
            )
        }
    }

    private fun startSpotifySearch(query: String, limit: Int) {
        spotifySearchJob?.cancel()
        spotifySearchJob = viewModelScope.launch {
            delay(SPOTIFY_SEARCH_DEBOUNCE_MS)
            _uiState.update { it.copy(isSearchingSpotify = true, spotifyErrorMessage = null) }
            try {
                val results = platformCatalog.search(query, limit)
                _uiState.update {
                    it.copy(
                        spotifyResults = results,
                        isSearchingSpotify = false,
                        spotifyErrorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        spotifyResults = emptyList(),
                        isSearchingSpotify = false,
                        spotifyErrorMessage = e.message?.takeIf { msg -> msg.isNotBlank() },
                    )
                }
            }
        }
    }

    fun adjustLyricsOffset(deltaMs: Long) {
        val trackId = _uiState.value.currentTrack?.id ?: return
        val next = ((lyricsOffsetByTrackId[trackId] ?: 0L) + deltaMs).coerceIn(-15_000L, 15_000L)
        lyricsOffsetByTrackId[trackId] = next
        _uiState.update { it.copy(lyricsOffsetMs = next) }
    }

    fun resetLyricsOffset() {
        val trackId = _uiState.value.currentTrack?.id ?: return
        lyricsOffsetByTrackId.remove(trackId)
        _uiState.update { it.copy(lyricsOffsetMs = 0L) }
    }

    fun playYouTubeItem(item: YouTubeSearchItem) {
        val state = _uiState.value
        val fromSearch = state.searchResults.any { it.videoId == item.videoId }
        val entries = buildList {
            if (fromSearch) {
                // Avoid dumping lyric/karaoke search reuploads of the same song into Up Next;
                // user-swiped songs or related-artist radio will naturally follow instead.
                add(item.toQueueEntry())
            } else {
                val homeItems = state.homeSections.flatMap { it.items }
                if (homeItems.none { it.videoId == item.videoId }) {
                    add(item.toQueueEntry())
                }
                homeItems.forEach { add(it.toQueueEntry()) }
            }
        }
        seedPlaybackQueue(entries, activeVideoId = item.videoId)
        resolveAndPlayOnline(
            queryOrUrl = item.videoId,
            targetVideoId = item.videoId,
            preserveQueue = true,
        )
    }

    fun playPlatformTrack(track: PlatformTrack) {
        if (track.spotifyId.isBlank()) return
        val query = listOf(track.title, track.artist)
            .map(String::trim)
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        if (query.isBlank()) return

        // Spotify hanya katalog metadata; audio dicari dan diputar lewat YouTube Music.
        resolveAndPlayOnline(query, preserveQueue = false)
    }

    fun resolveAndPlayOnline(
        queryOrUrl: String,
        targetVideoId: String? = null,
        preserveQueue: Boolean = false,
        startPositionMs: Long = 0L,
        preResolved: YouTubeTrackResult? = null,
        forceOnline: Boolean = false,
    ) {
        val trimmed = queryOrUrl.trim()
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(onlineErrorMessage = appContext.getString(R.string.youtube_error_empty_input))
            }
            return
        }

        if (preResolved == null) {
            clearPreloadedTrack()
        }
        autoAdvanceJob?.cancel()
        searchOnlineJob?.cancel()
        lastAutoEndedTrackId = null
        searchOnlineJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearchingOnline = preResolved == null,
                    resolvingVideoId = targetVideoId ?: YouTubeMusicParser.extractVideoId(trimmed),
                    onlineErrorMessage = null,
                )
            }
            try {
                val now = System.currentTimeMillis()
                val directVideoId = targetVideoId ?: YouTubeMusicParser.extractVideoId(trimmed)
                val localAudioFile = directVideoId?.let { offlineDownloadStore.getLocalAudioFile(it) }
                val downloadedMeta = directVideoId?.let { vid ->
                    _uiState.value.downloadedTracks.firstOrNull { it.videoId == vid }
                }

                if (!forceOnline && directVideoId != null && localAudioFile != null && downloadedMeta != null) {
                    playLocalSource(
                        videoId = directVideoId,
                        track = Track(
                            id = YouTubeMusicParser.toStableNegativeTrackId(directVideoId),
                            title = downloadedMeta.title,
                            artist = downloadedMeta.artist,
                            album = "Offline",
                            durationMs = downloadedMeta.durationSec * 1000L,
                            uri = Uri.fromFile(localAudioFile),
                            artworkUri = offlineDownloadStore.getLocalArtworkUri(directVideoId)
                                ?: Uri.parse(downloadedMeta.thumbnailUrl),
                        ),
                        thumbnailUrl = downloadedMeta.thumbnailUrl,
                        now = now,
                        preserveQueue = preserveQueue,
                        startPositionMs = startPositionMs,
                        fallbackEntries = _uiState.value.downloadedTracks.map { dl ->
                            QueueEntry(dl.videoId, dl.title, dl.artist, dl.durationSec, dl.thumbnailUrl)
                        },
                    )
                    return@launch
                }

                val cachedPlayback = if (!forceOnline && !playbackCache.isCacheBypassed()) {
                    directVideoId?.let { playbackCache.findPlayable(it) }
                } else {
                    null
                }
                if (!forceOnline && directVideoId != null && cachedPlayback != null) {
                    playLocalSource(
                        videoId = directVideoId,
                        track = Track(
                            id = YouTubeMusicParser.toStableNegativeTrackId(directVideoId),
                            title = cachedPlayback.title,
                            artist = cachedPlayback.artist,
                            album = appContext.getString(R.string.playback_cache_album),
                            durationMs = cachedPlayback.durationSec * 1000L,
                            uri = playbackCache.cachedUri(directVideoId),
                            artworkUri = cachedPlayback.thumbnailUrl
                                .takeIf { it.isNotBlank() }
                                ?.let { Uri.parse(it) },
                            cacheKey = cachedPlayback.cacheKey,
                        ),
                        thumbnailUrl = cachedPlayback.thumbnailUrl,
                        now = now,
                        preserveQueue = preserveQueue,
                        startPositionMs = startPositionMs,
                        fallbackEntries = listOf(
                            QueueEntry(
                                videoId = directVideoId,
                                title = cachedPlayback.title,
                                artist = cachedPlayback.artist,
                                durationSec = cachedPlayback.durationSec,
                                thumbnailUrl = cachedPlayback.thumbnailUrl,
                            ),
                        ),
                    )
                    return@launch
                }

                val result = preResolved ?: youTubeMusicClient.resolve(trimmed)
                val orderedStreams = AudioQualitySelector.orderStreamsForQuality(
                    streams = result.audio,
                    quality = _uiState.value.audioPreferences.quality,
                )
                val chosenStream = orderedStreams.firstOrNull() ?: result.best
                val cacheKey = playbackCache.cacheKeyFor(result.id, chosenStream)
                val expectedBytes = YouTubeStreamHeaderRegistry.configFor(chosenStream.url)
                    .contentLengthBytes
                    .takeIf { it > 0L }
                    ?: chosenStream.bytes
                val trackId = YouTubeMusicParser.toStableNegativeTrackId(result.id)
                val savedTrack = SavedTrack(
                    videoId = result.id,
                    title = result.title,
                    artist = result.artist,
                    durationSec = result.durationSec,
                    thumbnailUrl = result.thumbnail,
                    addedAtMs = now,
                )
                savedTrackById[trackId] = savedTrack
                fallbackStreamsByTrackId[trackId] = orderedStreams
                streamAttemptByTrackId[trackId] = 0
                streamRefreshAttemptsByTrackId[trackId] = 0
                playedVideoIds.add(result.id)

                if (!preserveQueue || playbackQueue.isEmpty()) {
                    val entries = buildList {
                        add(savedTrack.toQueueEntry())
                        _uiState.value.homeSections.forEach { section ->
                            section.items.forEach { add(it.toQueueEntry()) }
                        }
                    }
                    seedPlaybackQueue(entries, activeVideoId = result.id)
                }

                val track = Track(
                    id = trackId,
                    title = result.title,
                    artist = result.artist,
                    album = result.category,
                    durationMs = result.durationSec * 1000L,
                    uri = Uri.parse(chosenStream.url),
                    artworkUri = Uri.parse(result.thumbnail),
                    cacheKey = cacheKey,
                )
                val qualityBadge = buildString {
                    append(chosenStream.quality)
                    if (chosenStream.ext.isNotBlank()) {
                        append(" ")
                        append(chosenStream.ext.uppercase(Locale.US))
                    }
                    if (chosenStream.size.isNotBlank()) {
                        append(" - ")
                        append(chosenStream.size)
                    }
                }

                _uiState.update { state ->
                    val updatedList = buildList {
                        add(track)
                        state.onlineTracks.filterTo(this) { it.id != trackId }
                    }
                    state.copy(
                        onlineTracks = updatedList,
                        onlineQualityByTrackId = state.onlineQualityByTrackId + (trackId to qualityBadge),
                        currentSavedTrack = savedTrack,
                        isCurrentTrackLiked = state.likedTracks.any { it.videoId == savedTrack.videoId },
                        isSearchingOnline = false,
                        resolvingVideoId = null,
                        onlineErrorMessage = null,
                    )
                }

                persistLibrary { snapshot ->
                    snapshot.copy(
                        recentTracks = UserLibraryLogic.recordRecent(snapshot.recentTracks, savedTrack, now),
                    )
                }

                val (cleanTitle, cleanArtist) = LyricsParser.cleanQueryMetadata(result.title, result.artist)
                val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val nextStats = ListeningStatsLogic.recordPlay(
                    snapshot = _uiState.value.listeningStats,
                    videoId = result.id,
                    title = cleanTitle.ifBlank { result.title },
                    artist = cleanArtist.ifBlank { result.artist },
                    thumbnailUrl = result.thumbnail,
                    durationMs = result.durationSec * 1000L,
                    nowMs = now,
                    isNightHour = VinylMilestoneLogic.isNightHour(currentHour),
                )
                _uiState.update { it.copy(listeningStats = nextStats) }
                viewModelScope.launch {
                    listeningStatsStore.save(nextStats)
                }

                playbackCache.recordResolvedTrack(
                    videoId = result.id,
                    title = result.title,
                    artist = result.artist,
                    durationSec = result.durationSec,
                    thumbnailUrl = result.thumbnail,
                    cacheKey = cacheKey,
                    expectedBytes = expectedBytes,
                )
                playOnlineFromList(0, startPositionMs)
                schedulePlaybackCachePrefetch(
                    videoId = result.id,
                    streamUrl = chosenStream.url,
                    cacheKey = cacheKey,
                    expectedBytes = expectedBytes,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSearchingOnline = false,
                        resolvingVideoId = null,
                        onlineErrorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: appContext.getString(R.string.youtube_error_generic),
                    )
                }
            }
        }
    }

    private fun playLocalSource(
        videoId: String,
        track: Track,
        thumbnailUrl: String,
        now: Long,
        preserveQueue: Boolean,
        startPositionMs: Long,
        fallbackEntries: List<QueueEntry>,
    ) {
        val trackId = track.id
        val savedTrack = SavedTrack(
            videoId = videoId,
            title = track.title,
            artist = track.artist,
            durationSec = (track.durationMs / 1000L).coerceAtLeast(0L),
            thumbnailUrl = thumbnailUrl,
            addedAtMs = now,
        )
        savedTrackById[trackId] = savedTrack
        fallbackStreamsByTrackId.remove(trackId)
        streamAttemptByTrackId[trackId] = 0
        streamRefreshAttemptsByTrackId[trackId] = 0
        playedVideoIds.add(videoId)

        if (!preserveQueue || playbackQueue.isEmpty()) {
            seedPlaybackQueue(fallbackEntries, activeVideoId = videoId)
        }

        _uiState.update { state ->
            val updatedList = buildList {
                add(track)
                state.onlineTracks.filterTo(this) { it.id != trackId }
            }
            state.copy(
                onlineTracks = updatedList,
                currentSavedTrack = savedTrack,
                isCurrentTrackLiked = state.likedTracks.any { it.videoId == savedTrack.videoId },
                isSearchingOnline = false,
                resolvingVideoId = null,
                onlineErrorMessage = null,
            )
        }
        persistLibrary { snapshot ->
            snapshot.copy(
                recentTracks = UserLibraryLogic.recordRecent(snapshot.recentTracks, savedTrack, now),
            )
        }
        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val nextStats = ListeningStatsLogic.recordPlay(
            snapshot = _uiState.value.listeningStats,
            videoId = videoId,
            title = track.title,
            artist = track.artist,
            thumbnailUrl = thumbnailUrl,
            durationMs = track.durationMs,
            nowMs = now,
            isNightHour = VinylMilestoneLogic.isNightHour(currentHour),
        )
        _uiState.update { it.copy(listeningStats = nextStats) }
        viewModelScope.launch { listeningStatsStore.save(nextStats) }
        playOnlineFromList(0, startPositionMs)
    }

    private fun schedulePlaybackCachePrefetch(
        videoId: String,
        streamUrl: String,
        cacheKey: String,
        expectedBytes: Long,
    ) {
        if (expectedBytes <= 0L) return
        viewModelScope.launch {
            delay(PLAYBACK_CACHE_PREFETCH_DELAY_MS)
            if (_uiState.value.currentSavedTrack?.videoId != videoId) return@launch
            if (_uiState.value.downloadedTracks.any { it.videoId == videoId }) return@launch
            playbackCache.prefetch(
                streamUrl = streamUrl,
                cacheKey = cacheKey,
                expectedBytes = expectedBytes,
            )
        }
    }

    private fun seedPlaybackQueue(entries: List<QueueEntry>, activeVideoId: String) {
        clearPreloadedTrack()
        val deduped = PlaybackQueueLogic.deduplicateQueue(entries)
        playbackQueue = deduped
        val foundIdx = deduped.indexOfFirst { it.videoId == activeVideoId }
        queueIndex = if (foundIdx >= 0) foundIdx else 0
        manualQueueCount = 0
        visitedQueueIndices.clear()
        if (queueIndex in deduped.indices) {
            visitedQueueIndices.add(queueIndex)
        }
        publishQueueState()
    }

    private fun advanceToNextTrack(): Boolean {
        val hasManualUpNext = manualQueueCount > 0 && (queueIndex + 1) in playbackQueue.indices
        val nextIdx = if (hasManualUpNext) {
            manualQueueCount = (manualQueueCount - 1).coerceAtLeast(0)
            queueIndex + 1
        } else {
            PlaybackQueueLogic.pickNextIndex(
                queueSize = playbackQueue.size,
                currentIndex = queueIndex,
                isShuffleEnabled = appShuffleEnabled,
                repeatMode = toLogicRepeatMode(appRepeatMode),
                visitedIndices = visitedQueueIndices,
            )
        }
        if (nextIdx != null && nextIdx in playbackQueue.indices) {
            queueIndex = nextIdx
            visitedQueueIndices.add(nextIdx)
            publishQueueState()
            val nextEntry = playbackQueue[nextIdx]
            val cachedResult = preloadedTrack
                ?.takeIf { it.videoId == nextEntry.videoId }
                ?.result
            clearPreloadedTrack()
            resolveAndPlayOnline(
                queryOrUrl = nextEntry.videoId,
                targetVideoId = nextEntry.videoId,
                preserveQueue = true,
                preResolved = cachedResult,
            )
            return true
        }

        clearPreloadedTrack()
        if (!_uiState.value.audioPreferences.autoplayEnabled) {
            return false
        }

        // Queue exhausted: automatically fetch related radio tracks so music keeps playing
        autoAdvanceJob?.cancel()
        autoAdvanceJob = viewModelScope.launch {
            val current = _uiState.value.currentTrack
            val currentSaved = _uiState.value.currentSavedTrack
            val rawTitle = current?.title ?: currentSaved?.title.orEmpty()
            val rawArtist = current?.artist ?: currentSaved?.artist.orEmpty()
            val (cleanCurrentTitle, cleanArtist) = LyricsParser.cleanQueryMetadata(rawTitle, rawArtist)
            val normalizedCurrentTitle = cleanCurrentTitle.trim().lowercase(Locale.US)
            val radioQuery = if (cleanArtist.isNotBlank() && cleanArtist != "-") {
                "$cleanArtist lagu official audio"
            } else {
                "pop indie indonesia official music video"
            }

            val fetched = try {
                youTubeMusicClient.searchTracks(
                    query = radioQuery,
                    limit = 12,
                    shortSongsOnly = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }

            val existingIds = playbackQueue.map { it.videoId }.toHashSet()
            var freshEntries = fetched
                .filter { item ->
                    if (item.videoId in playedVideoIds || item.videoId in existingIds) {
                        false
                    } else if (normalizedCurrentTitle.isNotEmpty()) {
                        val (candTitle, _) = LyricsParser.cleanQueryMetadata(item.title, item.artist)
                        candTitle.trim().lowercase(Locale.US) != normalizedCurrentTitle
                    } else {
                        true
                    }
                }
                .map { it.toQueueEntry() }

            if (freshEntries.isEmpty()) {
                freshEntries = _uiState.value.homeSections
                    .flatMap { it.items }
                    .filter { it.videoId !in playedVideoIds && it.videoId !in existingIds }
                    .map { it.toQueueEntry() }
            }

            val dedupedFresh = PlaybackQueueLogic.deduplicateQueue(freshEntries)
            if (dedupedFresh.isNotEmpty()) {
                val startIdx = playbackQueue.size
                playbackQueue = playbackQueue + dedupedFresh
                queueIndex = startIdx
                visitedQueueIndices.add(startIdx)
                publishQueueState()
                val nextEntry = playbackQueue[startIdx]
                resolveAndPlayOnline(
                    queryOrUrl = nextEntry.videoId,
                    targetVideoId = nextEntry.videoId,
                    preserveQueue = true,
                )
            } else if (playbackQueue.isNotEmpty()) {
                // Every known song was played: reset cycle cleanly from the start
                visitedQueueIndices.clear()
                playedVideoIds.clear()
                queueIndex = 0
                visitedQueueIndices.add(0)
                val first = playbackQueue[0]
                resolveAndPlayOnline(
                    queryOrUrl = first.videoId,
                    targetVideoId = first.videoId,
                    preserveQueue = true,
                )
            }
        }
        return true
    }

    private fun peekNextQueueIndex(): Int? {
        if (manualQueueCount > 0 && queueIndex + 1 in playbackQueue.indices) {
            return queueIndex + 1
        }
        if (appShuffleEnabled || appRepeatMode == Player.REPEAT_MODE_ONE) return null
        val next = queueIndex + 1
        return when {
            next in playbackQueue.indices -> next
            appRepeatMode == Player.REPEAT_MODE_ALL && playbackQueue.isNotEmpty() -> 0
            else -> null
        }
    }

    private fun maybePreloadNextTrack(positionMs: Long, durationMs: Long) {
        if (!_uiState.value.audioPreferences.gaplessEnabled || durationMs <= 0L) return
        val remainingMs = durationMs - positionMs
        if (remainingMs !in 0..PRELOAD_WINDOW_MS) return
        if (preloadedTrack != null || preloadJob?.isActive == true) return

        val nextIdx = peekNextQueueIndex() ?: return
        if (nextIdx == queueIndex) return
        val nextEntry = playbackQueue.getOrNull(nextIdx) ?: return
        if (preloadFailedVideoId == nextEntry.videoId) return

        val expectedQueueIndex = queueIndex
        val expectedVideoId = nextEntry.videoId
        preloadJob = viewModelScope.launch {
            try {
                // Lagu berikutnya yang sudah utuh di cache tidak perlu di-resolve ulang.
                if (playbackCache.findPlayable(expectedVideoId) != null) return@launch
                val result = youTubeMusicClient.resolve(expectedVideoId)
                if (!isActive) return@launch
                if (queueIndex == expectedQueueIndex &&
                    playbackQueue.getOrNull(nextIdx)?.videoId == expectedVideoId
                ) {
                    preloadedTrack = PreloadedTrack(expectedVideoId, result)
                    preloadFailedVideoId = null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                preloadFailedVideoId = expectedVideoId
            }
        }
    }

    private fun clearPreloadedTrack() {
        preloadJob?.cancel()
        preloadJob = null
        preloadedTrack = null
        preloadFailedVideoId = null
    }

    private fun toLogicRepeatMode(media3RepeatMode: Int): Int = when (media3RepeatMode) {
        Player.REPEAT_MODE_ONE -> PlaybackQueueLogic.REPEAT_ONE
        Player.REPEAT_MODE_ALL -> PlaybackQueueLogic.REPEAT_ALL
        else -> PlaybackQueueLogic.REPEAT_OFF
    }

    private fun YouTubeSearchItem.toQueueEntry(): QueueEntry = QueueEntry(
        videoId = videoId,
        title = title,
        artist = artist,
        durationSec = durationSec,
        thumbnailUrl = thumbnailUrl,
    )

    private fun SavedTrack.toQueueEntry(): QueueEntry = QueueEntry(
        videoId = videoId,
        title = title,
        artist = artist,
        durationSec = durationSec,
        thumbnailUrl = thumbnailUrl,
    )

    private fun playNextCachedStream(trackId: Long, positionMs: Long): Boolean {
        val activeTrack = _uiState.value.onlineTracks.firstOrNull { it.id == trackId } ?: return false
        val streams = fallbackStreamsByTrackId[trackId].orEmpty()
        val nextIndex = (streamAttemptByTrackId[trackId] ?: 0) + 1
        if (nextIndex !in streams.indices) return false

        streamAttemptByTrackId[trackId] = nextIndex
        val fallbackStream = streams[nextIndex]
        val fallbackVideoId = savedTrackById[trackId]?.videoId
        val updatedTrack = activeTrack.copy(
            uri = Uri.parse(fallbackStream.url),
            cacheKey = fallbackVideoId?.let { playbackCache.cacheKeyFor(it, fallbackStream) },
        )
        _uiState.update { state ->
            state.copy(
                onlineTracks = state.onlineTracks.map { item ->
                    if (item.id == trackId) updatedTrack else item
                },
                onlineErrorMessage = null,
            )
        }
        val activeIdx = _uiState.value.onlineTracks.indexOfFirst { it.id == trackId }
        if (activeIdx < 0) return false
        playOnlineFromList(activeIdx, positionMs)
        return true
    }

    private suspend fun refreshStreamsAndResume(
        trackId: Long,
        videoId: String,
        positionMs: Long,
    ) {
        try {
            val resolved = youTubeMusicClient.resolve(videoId)
            val ordered = AudioQualitySelector.orderStreamsForQuality(
                streams = resolved.audio,
                quality = _uiState.value.audioPreferences.quality,
            )
            if (ordered.isEmpty()) {
                throw IllegalStateException("Tidak ada stream audio tersisa")
            }
            fallbackStreamsByTrackId[trackId] = ordered
            streamAttemptByTrackId[trackId] = 0

            val activeTrack = _uiState.value.onlineTracks.firstOrNull { it.id == trackId } ?: return
            val firstStream = ordered.first()
            val updatedTrack = activeTrack.copy(
                uri = Uri.parse(firstStream.url),
                cacheKey = playbackCache.cacheKeyFor(videoId, firstStream),
            )
            _uiState.update { state ->
                state.copy(
                    onlineTracks = state.onlineTracks.map { item ->
                        if (item.id == trackId) updatedTrack else item
                    },
                    onlineErrorMessage = null,
                )
            }
            val activeIdx = _uiState.value.onlineTracks.indexOfFirst { it.id == trackId }
            if (activeIdx >= 0) {
                playOnlineFromList(activeIdx, positionMs)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val switched = _uiState.value.audioPreferences.streamFallbackEnabled &&
                playNextCachedStream(trackId, positionMs)
            if (!switched) {
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        onlineErrorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: appContext.getString(R.string.youtube_error_playback),
                    )
                }
                updatePositionPolling()
            }
        }
    }

    fun playOnlineFromList(index: Int, startPositionMs: Long = 0L) {
        val tracks = _uiState.value.onlineTracks
        if (index !in tracks.indices) return
        val mediaController = controller
        if (mediaController == null) {
            pendingPlayOnlineIndex = index
            return
        }
        _uiState.update { it.copy(onlineErrorMessage = null) }
        playTracks(mediaController, tracks, index, startPositionMs)
    }

    @OptIn(UnstableApi::class)
    private fun playTracks(
        mediaController: MediaController,
        tracks: List<Track>,
        index: Int,
        startPositionMs: Long = 0L,
    ) {
        val activeTrack = tracks.getOrNull(index) ?: return
        val (cleanTitle, cleanArtist) = LyricsParser.cleanQueryMetadata(activeTrack.title, activeTrack.artist)
        val displayTitle = cleanTitle.ifBlank { activeTrack.title }
        val displayArtist = cleanArtist.ifBlank { activeTrack.artist }
        val mediaItemBuilder = MediaItem.Builder()
            .setMediaId(activeTrack.id.toString())
            .setUri(activeTrack.uri)
            .setCustomCacheKey(activeTrack.cacheKey)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(displayTitle)
                    .setArtist(displayArtist)
                    .setAlbumTitle(activeTrack.album)
                    .setArtworkUri(activeTrack.artworkUri)
                    .build(),
            )
        val mediaItem = mediaItemBuilder.build()

        mediaController.repeatMode = if (appRepeatMode == Player.REPEAT_MODE_ONE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
        val safeStartPosition = startPositionMs.coerceAtLeast(0L)
        mediaController.setMediaItems(listOf(mediaItem), 0, safeStartPosition)
        mediaController.prepare()
        mediaController.play()
        equalizerManager.setNormalizeVolume(_uiState.value.audioPreferences.normalizeVolume)
        syncFromController()
        updatePositionPolling()
    }

    fun togglePlayPause() {
        val mediaController = controller ?: return
        if (mediaController.isPlaying) {
            mediaController.pause()
            return
        }
        if (mediaController.playerError != null && _uiState.value.currentSavedTrack != null) {
            retryCurrentPlayback()
            return
        }
        if (mediaController.mediaItemCount > 0) {
            if (mediaController.playbackState == Player.STATE_IDLE) {
                mediaController.prepare()
            }
            if (mediaController.playbackState == Player.STATE_ENDED) {
                mediaController.seekTo(0L)
            }
            mediaController.play()
        }
    }

    fun skipNext() {
        if (playbackQueue.isNotEmpty() || _uiState.value.currentTrack != null) {
            advanceToNextTrack()
            return
        }
        val mediaController = controller ?: return
        if (mediaController.hasNextMediaItem()) {
            mediaController.seekToNextMediaItem()
        } else {
            mediaController.seekToNext()
        }
    }

    fun skipPrevious() {
        val mediaController = controller
        if (mediaController != null && mediaController.currentPosition > 3_000L) {
            seekTo(0L)
            return
        }
        val prevIdx = PlaybackQueueLogic.pickPreviousIndex(
            queueSize = playbackQueue.size,
            currentIndex = queueIndex,
            repeatMode = toLogicRepeatMode(appRepeatMode),
        )
        if (prevIdx != null && prevIdx in playbackQueue.indices) {
            queueIndex = prevIdx
            visitedQueueIndices.add(prevIdx)
            publishQueueState()
            val prevEntry = playbackQueue[prevIdx]
            resolveAndPlayOnline(
                queryOrUrl = prevEntry.videoId,
                targetVideoId = prevEntry.videoId,
                preserveQueue = true,
            )
            return
        }
        seekTo(0L)
    }

    fun seekTo(positionMs: Long) {
        val mediaController = controller ?: return
        val maxDuration = _uiState.value.durationMs.coerceAtLeast(0L)
        val clamped = positionMs.coerceIn(0L, maxDuration)
        mediaController.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    fun toggleShuffle() {
        appShuffleEnabled = !appShuffleEnabled
        _uiState.update { it.copy(isShuffleEnabled = appShuffleEnabled) }
    }

    fun cycleRepeatMode() {
        val nextMode = when (appRepeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        appRepeatMode = nextMode
        controller?.repeatMode = if (nextMode == Player.REPEAT_MODE_ONE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
        _uiState.update { it.copy(repeatMode = nextMode) }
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
        val shouldPoll = _uiState.value.isPlaying && controller != null
        if (!shouldPoll) {
            positionPollingJob?.cancel()
            positionPollingJob = null
            return
        }
        if (positionPollingJob?.isActive == true) return

        positionPollingJob = viewModelScope.launch {
            while (isActive) {
                syncPositionOnly()
                delay(if (isNowPlayingVisible) 60L else 1000L)
            }
        }
    }

    private fun fetchLyricsIfNeeded(track: Track?, durationMs: Long) {
        if (track == null) {
            lastLyricsTrackId = null
            lyricsJob?.cancel()
            _uiState.update { it.copy(lyrics = null, isLoadingLyrics = false) }
            return
        }
        if (track.id == lastLyricsTrackId) return
        lastLyricsTrackId = track.id

        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _uiState.update { it.copy(lyrics = null, isLoadingLyrics = true) }
            try {
                val saved = savedTrackById[track.id]
                val cacheKey = saved?.videoId ?: "${track.id}:${track.title}:${track.artist}"
                val durationSec = (durationMs / 1000L).coerceAtLeast(saved?.durationSec ?: 0L)
                val fetched = lyricsClient.fetchLyrics(
                    cacheKey = cacheKey,
                    rawTitle = track.title,
                    rawArtist = track.artist,
                    durationSec = durationSec,
                )
                if (lastLyricsTrackId == track.id) {
                    _uiState.update { it.copy(lyrics = fetched, isLoadingLyrics = false) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (lastLyricsTrackId == track.id) {
                    _uiState.update { it.copy(lyrics = null, isLoadingLyrics = false) }
                }
            }
        }
    }

    private fun syncPositionOnly() {
        val mediaController = controller ?: return
        val position = mediaController.currentPosition.coerceAtLeast(0L)
        val duration = resolveDuration(mediaController, _uiState.value.currentTrack)
        val crossfadeSec = _uiState.value.audioPreferences.crossfadeSeconds
        if (crossfadeSec > 0 && duration > 0L) {
            mediaController.volume = AudioQualitySelector.computeCrossfadeVolume(
                positionMs = position,
                durationMs = duration,
                crossfadeSeconds = crossfadeSec,
            )
        } else if (mediaController.volume < 0.99f) {
            mediaController.volume = 1f
        }
        _uiState.update { it.copy(positionMs = position, durationMs = duration) }
        maybePreloadNextTrack(position, duration)
    }

    private fun syncFromController() {
        val mediaController = controller ?: return
        val activeItem = mediaController.currentMediaItem
        val currentTrack = resolveTrack(activeItem)
        val duration = resolveDuration(mediaController, currentTrack)
        val position = mediaController.currentPosition.coerceAtLeast(0L)

        _uiState.update { state ->
            val currentSaved = currentTrack?.let { savedTrackById[it.id] }
            val isLiked = currentSaved != null && state.likedTracks.any { it.videoId == currentSaved.videoId }
            val trackOffset = currentTrack?.let { lyricsOffsetByTrackId[it.id] } ?: 0L
            state.copy(
                currentTrack = currentTrack,
                currentSavedTrack = currentSaved,
                isCurrentTrackLiked = isLiked,
                lyricsOffsetMs = trackOffset,
                isPlaying = mediaController.isPlaying,
                positionMs = position,
                durationMs = duration,
                isShuffleEnabled = appShuffleEnabled,
                repeatMode = appRepeatMode,
            )
        }
        fetchLyricsIfNeeded(currentTrack, duration)
    }

    private fun resolveTrack(mediaItem: MediaItem?): Track? {
        if (mediaItem == null) return null
        val id = mediaItem.mediaId.toLongOrNull()
        if (id != null) {
            _uiState.value.onlineTracks.firstOrNull { it.id == id }?.let { return it }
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
        homeFeedJob?.cancel()
        searchSuggestJob?.cancel()
        searchCatalogJob?.cancel()
        collectionSearchJob?.cancel()
        collectionTracksJob?.cancel()
        searchOnlineJob?.cancel()
        autoAdvanceJob?.cancel()
        preloadJob?.cancel()
        playbackHealthJob?.cancel()
        downloadJob?.cancel()
        sleepTimerJob?.cancel()
        lyricsJob?.cancel()
        positionPollingJob?.cancel()
        equalizerManager.release()
        MediaControlCallbackRegistry.clear()
        controller?.removeListener(playerListener)
        controllerFuture?.let(MediaController::releaseFuture)
        controller = null
        controllerFuture = null
        super.onCleared()
    }

    companion object {
        private const val TAG = "PlayerViewModel"
        private const val MAX_STREAM_REFRESH_ATTEMPTS = 1
        private const val PRELOAD_WINDOW_MS = 20_000L
        private const val PLAYBACK_CACHE_PREFETCH_DELAY_MS = 5_000L
        private const val PLAYBACK_HEALTHY_AFTER_MS = 5_000L
        private const val DOWNLOAD_ATTEMPTS = 2
        private const val DOWNLOAD_RETRY_DELAY_MS = 600L
        private const val MIN_SPOTIFY_QUERY_LENGTH = 2
        private val PLAYLIST_INTENT_KEYWORDS = listOf("playlist", "play list", "mixtape")
        private val GENERIC_PLAYLIST_QUERIES = setOf("playlist", "playlists", "play list", "mixtape")
        private val WHITESPACE_REGEX = Regex("\\s+")
        private const val SPOTIFY_SEARCH_DEBOUNCE_MS = 650L

        fun provideFactory(
            appContext: Context,
            playbackCache: PlaybackCache,
            youTubeMusicClient: YouTubeMusicClient,
            homeFeedCacheStore: HomeFeedCacheStore,
            userLibraryStore: UserLibraryStore,
            listeningStatsStore: ListeningStatsStore,
            audioSettingsStore: AudioSettingsStore,
            offlineDownloadStore: OfflineDownloadStore,
            lyricsClient: LyricsClient,
            platformCatalog: SpotifyCatalog,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(PlayerViewModel::class.java)) {
                    return PlayerViewModel(
                        appContext = appContext.applicationContext,
                        playbackCache = playbackCache,
                        youTubeMusicClient = youTubeMusicClient,
                        homeFeedCacheStore = homeFeedCacheStore,
                        userLibraryStore = userLibraryStore,
                        listeningStatsStore = listeningStatsStore,
                        audioSettingsStore = audioSettingsStore,
                        offlineDownloadStore = offlineDownloadStore,
                        lyricsClient = lyricsClient,
                        platformCatalog = platformCatalog,
                    ) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
