package com.example.musicbase.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.LocalAnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.musicbase.player.PlayerViewModel

private object Routes {
    const val LIBRARY = "library"
    const val NOW_PLAYING = "now_playing"
    const val SETTINGS = "settings"
}

@Composable
fun MusicApp(
    viewModel: PlayerViewModel,
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var hasRequestedNotificationPermission by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    LaunchedEffect(Unit) {
        viewModel.loadHomeFeed()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasRequestedNotificationPermission) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                hasRequestedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    SharedTransitionLayout {
        val sharedTransitionScope = this
        NavHost(
            navController = navController,
            startDestination = Routes.LIBRARY,
        ) {
            composable(Routes.LIBRARY) { backStackEntry ->
                val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
                    ?: backStackEntry as? AnimatedVisibilityScope
                    ?: error("No AnimatedVisibilityScope")
                LibraryScreen(
                    uiState = uiState,
                onRetryHome = { viewModel.loadHomeFeed(forceRefresh = true) },
                onSelectMood = viewModel::selectMood,
                onSearchQueryTyping = viewModel::onSearchQueryTyping,
                onSearchCatalog = viewModel::searchCatalog,
                onClearSearch = viewModel::clearSearch,
                onYouTubeItemClick = viewModel::playYouTubeItem,
                onSearchFilterChange = viewModel::setSearchFilter,
                onSearchCollectionClick = viewModel::openSearchCollection,
                onCloseSearchCollection = viewModel::closeSearchCollection,
                onPlaySearchCollectionTrack = viewModel::playSearchCollectionTrack,
                onShuffleSearchCollection = viewModel::playSearchCollectionShuffled,
                onPlatformTrackClick = viewModel::playPlatformTrack,
                onAddPlatformTrackToQueue = viewModel::enqueuePlatformTrack,
                onPlaySavedTrack = viewModel::playSavedTrack,
                onRemoveRecentTrack = viewModel::removeRecentTrack,
                onPlayDownloadedTrack = viewModel::playDownloadedTrack,
                onDeleteDownloadedTrack = viewModel::deleteDownloadedTrack,
                onToggleLikeCurrent = viewModel::toggleLikeCurrentTrack,
                onToggleLikeSavedTrack = viewModel::toggleLikeSavedTrack,
                onCreatePlaylist = viewModel::createPlaylist,
                onDeletePlaylist = viewModel::deletePlaylist,
                onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                onAddToQueue = viewModel::enqueueTrack,
                onDismissQueueToast = viewModel::clearQueueToast,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSkipNext = viewModel::skipNext,
                onClearHistory = viewModel::clearRecentHistory,
                onClearStats = viewModel::clearListeningStats,
                onRefreshEqualizer = viewModel::refreshEqualizer,
                onSetEqualizerEnabled = viewModel::setEqualizerEnabled,
                onSetEqualizerBandLevel = viewModel::setEqualizerBandLevel,
                onApplyEqualizerPreset = viewModel::applyEqualizerPreset,
                onSetSleepTimerMinutes = viewModel::setSleepTimerMinutes,
                onOpenNowPlaying = { navController.navigate(Routes.NOW_PLAYING) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
        composable(
            route = Routes.NOW_PLAYING,
            enterTransition = { fadeIn(tween(320)) },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = { fadeOut(tween(240)) },
        ) { backStackEntry ->
            val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
                ?: backStackEntry as? AnimatedVisibilityScope
                ?: error("No AnimatedVisibilityScope")
            NowPlayingScreen(
                uiState = uiState,
                onVisibilityChanged = viewModel::setNowPlayingVisible,
                onNavigateBack = { navController.popBackStack() },
                onToggleLike = viewModel::toggleLikeCurrentTrack,
                onDownloadCurrentTrack = viewModel::downloadCurrentTrack,
                onAddCurrentTrackToPlaylist = viewModel::addCurrentTrackToPlaylist,
                onCreatePlaylist = viewModel::createPlaylist,
                onPlayQueueIndex = viewModel::playQueueIndex,
                onRemoveFromQueue = viewModel::removeFromQueue,
                onMoveQueueItem = viewModel::moveQueueItem,
                onClearManualQueue = viewModel::clearManualQueue,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSkipPrevious = viewModel::skipPrevious,
                onSkipNext = viewModel::skipNext,
                onSeekTo = viewModel::seekTo,
                onSetVolume = viewModel::setVolume,
                onAdjustLyricsOffset = viewModel::adjustLyricsOffset,
                onResetLyricsOffset = viewModel::resetLyricsOffset,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onSetSleepTimerMinutes = viewModel::setSleepTimerMinutes,
                onRetryPlayback = viewModel::retryCurrentPlayback,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                preferences = uiState.audioPreferences,
                equalizerState = uiState.equalizerState,
                downloadedCount = uiState.downloadedTracks.size,
                downloadedTotalBytes = uiState.downloadedTracks.sumOf { it.sizeBytes },
                onSelectQuality = viewModel::setAudioQuality,
                onCrossfadeChange = viewModel::setCrossfadeSeconds,
                onToggleNormalize = viewModel::setNormalizeVolume,
                onToggleAutoplay = viewModel::setAutoplayEnabled,
                onToggleGapless = viewModel::setGaplessEnabled,
                onToggleMono = viewModel::setMonoAudioEnabled,
                onToggleStreamFallback = viewModel::setStreamFallbackEnabled,
                onRefreshEqualizer = viewModel::refreshEqualizer,
                onSetEqualizerEnabled = viewModel::setEqualizerEnabled,
                onSetEqualizerBandLevel = viewModel::setEqualizerBandLevel,
                onApplyEqualizerPreset = viewModel::applyEqualizerPreset,
                onClearDownloads = viewModel::clearAllDownloads,
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
    }
}
