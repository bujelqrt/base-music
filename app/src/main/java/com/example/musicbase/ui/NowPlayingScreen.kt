package com.example.musicbase.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.musicbase.R
import com.example.musicbase.data.lyrics.LyricsParser
import com.example.musicbase.player.PlayerUiState

@Composable
fun NowPlayingScreen(
    uiState: PlayerUiState,
    onVisibilityChanged: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    onToggleLike: () -> Unit,
    onDownloadCurrentTrack: () -> Unit,
    onAddCurrentTrackToPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onClearManualQueue: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onAdjustLyricsOffset: (Long) -> Unit,
    onResetLyricsOffset: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetSleepTimerMinutes: (Int) -> Unit,
    onRetryPlayback: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAddToPlaylist by rememberSaveable { mutableStateOf(false) }
    var isLyricsExpanded by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerDialog by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = isLyricsExpanded) {
        isLyricsExpanded = false
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            remainingMs = uiState.sleepTimerRemainingMs,
            onSelectMinutes = { mins ->
                onSetSleepTimerMinutes(mins)
                showSleepTimerDialog = false
            },
            onDismiss = { showSleepTimerDialog = false },
        )
    }

    if (showQueueSheet) {
        UpNextQueueBottomSheet(
            entries = uiState.queueEntries,
            activeIndex = uiState.queueIndex,
            manualQueueCount = uiState.manualQueueCount,
            isPlaying = uiState.isPlaying,
            isShuffleEnabled = uiState.isShuffleEnabled,
            repeatMode = uiState.repeatMode,
            sleepTimerRemainingMs = uiState.sleepTimerRemainingMs,
            onTogglePlayPause = onTogglePlayPause,
            onPlayIndex = { idx ->
                onPlayQueueIndex(idx)
                showQueueSheet = false
            },
            onRemoveIndex = onRemoveFromQueue,
            onMoveItem = onMoveQueueItem,
            onClearManualQueue = onClearManualQueue,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onOpenSleepTimer = { showSleepTimerDialog = true },
            onDismiss = { showQueueSheet = false },
        )
    }

    if (showAddToPlaylist && uiState.currentSavedTrack != null) {
        AddToPlaylistDialog(
            playlists = uiState.playlists,
            onSelectPlaylist = { playlistId ->
                onAddCurrentTrackToPlaylist(playlistId)
                showAddToPlaylist = false
            },
            onCreateNewPlaylist = onCreatePlaylist,
            onDismiss = { showAddToPlaylist = false },
        )
    }

    DisposableEffect(lifecycleOwner) {
        onVisibilityChanged(true)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> onVisibilityChanged(true)
                Lifecycle.Event.ON_STOP -> onVisibilityChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onVisibilityChanged(false)
        }
    }

    val track = uiState.currentTrack
    if (track == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .size(48.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.cd_navigate_back),
                    tint = Color.White,
                )
            }
            Text(
                text = stringResource(R.string.no_track_selected),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            )
        }
        return
    }

    val rawDominant = rememberArtworkDominantColor(
        uri = track.artworkUri,
        fallback = Color(0xFF2B221E),
    )
    val dominantColor by animateColorAsState(
        targetValue = rawDominant,
        animationSpec = tween(550),
        label = "now_playing_dominant_color",
    )
    val domeTopColor = lerp(dominantColor, Color(0xFF15171D), 0.14f)
    val deepAtmosphereColor = lerp(dominantColor, Color(0xFF0A0C10), 0.56f)

    val displayTitle = remember(track.title, track.artist) {
        val (cleaned, _) = LyricsParser.cleanQueryMetadata(track.title, track.artist)
        cleaned.ifBlank { track.title.trim() }
    }
    val maxResArtworkUri = remember(track.artworkUri) {
        youTubeMaxResArtworkUri(track.artworkUri)
    }

    val durationMs = uiState.durationMs.coerceAtLeast(0L)
    val displayedPositionMs = uiState.positionMs.coerceIn(0L, durationMs)

    val lyrics = uiState.lyrics
    // Apply user sync offset + tiny 80ms visual anticipation so eyes track vocals naturally
    val lyricsPositionMs = (displayedPositionMs + uiState.lyricsOffsetMs + 80L).coerceAtLeast(0L)
    val activeLyricIndex = remember(lyrics, lyricsPositionMs) {
        if (lyrics != null && lyrics.isSynced) {
            LyricsParser.findActiveLineIndex(lyrics.lines, lyricsPositionMs)
        } else {
            -1
        }
    }

    val activeVideoId = uiState.currentSavedTrack?.videoId
    val isDownloaded = activeVideoId != null &&
        uiState.downloadedTracks.any { it.videoId == activeVideoId }
    val isDownloading = activeVideoId != null && uiState.downloadingVideoId == activeVideoId
    val hasQueue = uiState.queueEntries.isNotEmpty()
    val hasLyrics = lyrics != null && lyrics.lines.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(deepAtmosphereColor),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = isLyricsExpanded,
                transitionSpec = {
                    if (targetState) {
                        (
                            fadeIn(tween(340, delayMillis = 60)) +
                                slideInVertically(spring(dampingRatio = 0.86f, stiffness = 340f)) { it / 10 }
                            ) togetherWith (
                            fadeOut(tween(220)) +
                                slideOutVertically(tween(250)) { -it / 12 }
                            )
                    } else {
                        (
                            fadeIn(tween(340, delayMillis = 60)) +
                                slideInVertically(spring(dampingRatio = 0.86f, stiffness = 340f)) { -it / 10 }
                            ) togetherWith (
                            fadeOut(tween(220)) +
                                slideOutVertically(tween(250)) { it / 12 }
                            )
                    }
                },
                label = "now_playing_lyrics_morph",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) { expanded ->
                if (!expanded) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        NowPlayingArtworkStage(
                            artworkUri = track.artworkUri,
                            maxResArtworkUri = maxResArtworkUri,
                            domeTopColor = domeTopColor,
                            deepAtmosphereColor = deepAtmosphereColor,
                            onNavigateBack = onNavigateBack,
                        )

                        NowPlayingControlCard(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            uiState = uiState,
                            artist = track.artist,
                            displayTitle = displayTitle,
                            dominantColor = dominantColor,
                            deepAtmosphereColor = deepAtmosphereColor,
                            displayedPositionMs = displayedPositionMs,
                            durationMs = durationMs,
                            isDownloaded = isDownloaded,
                            isDownloading = isDownloading,
                            hasLyrics = hasLyrics,
                            onRetryPlayback = onRetryPlayback,
                            onToggleLike = onToggleLike,
                            onSeekTo = onSeekTo,
                            onToggleShuffle = onToggleShuffle,
                            onSkipPrevious = onSkipPrevious,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipNext = onSkipNext,
                            onCycleRepeat = onCycleRepeat,
                            onDownloadCurrentTrack = onDownloadCurrentTrack,
                            onOpenAddToPlaylist = { showAddToPlaylist = true },
                            onOpenSleepTimer = { showSleepTimerDialog = true },
                            onOpenQueue = { showQueueSheet = true },
                            onExpandLyrics = { isLyricsExpanded = true },
                        )
                    }
                } else {
                    ExpandedLyricsStage(
                        track = track,
                        displayTitle = displayTitle,
                        lyrics = lyrics,
                        isLoadingLyrics = uiState.isLoadingLyrics,
                        activeLineIndex = activeLyricIndex,
                        dominantColor = dominantColor,
                        deepColor = deepAtmosphereColor,
                        positionMs = displayedPositionMs,
                        durationMs = durationMs,
                        lyricsOffsetMs = uiState.lyricsOffsetMs,
                        onAdjustLyricsOffset = onAdjustLyricsOffset,
                        onResetLyricsOffset = onResetLyricsOffset,
                        onSeekTo = onSeekTo,
                        onCollapseLyrics = { isLyricsExpanded = false },
                    )
                }
            }

            if (isLyricsExpanded) {
                NowPlayingExpandedControls(
                    uiState = uiState,
                    hasQueue = hasQueue,
                    hasLyrics = hasLyrics,
                    isDownloaded = isDownloaded,
                    isDownloading = isDownloading,
                    isLyricsExpanded = isLyricsExpanded,
                    onToggleLike = onToggleLike,
                    onDownloadCurrentTrack = onDownloadCurrentTrack,
                    onOpenAddToPlaylist = { showAddToPlaylist = true },
                    onOpenQueue = { showQueueSheet = true },
                    onToggleExpandLyrics = { isLyricsExpanded = !isLyricsExpanded },
                    onToggleShuffle = onToggleShuffle,
                    onSkipPrevious = onSkipPrevious,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onCycleRepeat = onCycleRepeat,
                )
            }
        }
    }
}
