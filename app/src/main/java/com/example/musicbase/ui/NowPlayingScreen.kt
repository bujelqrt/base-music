package com.example.musicbase.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import com.example.musicbase.R
import com.example.musicbase.data.Track
import com.example.musicbase.data.lyrics.LyricsParser
import com.example.musicbase.data.lyrics.TrackLyrics
import com.example.musicbase.player.PlayerUiState
import com.example.musicbase.player.QueueEntry
import com.example.musicbase.player.formatDuration
import java.util.Locale
import kotlinx.coroutines.launch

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
                        // Full-bleed artwork, Apple Music style
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.70f)
                                .align(Alignment.TopCenter),
                        ) {
                            if (track.artworkUri != null) {
                                ArtworkImage(
                                    uri = maxResArtworkUri ?: track.artworkUri,
                                    fallbackUri = if (maxResArtworkUri != null) track.artworkUri else null,
                                    contentDescription = stringResource(R.string.cd_artwork_placeholder),
                                    cornerRadius = 0.dp,
                                    placeholderIconSize = 64.dp,
                                    contentScale = ContentScale.Crop,
                                    maxDimensionPx = 1024,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(domeTopColor, deepAtmosphereColor),
                                            ),
                                        ),
                                )
                            }
                        }

                        // Readability scrims over the artwork
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Black.copy(alpha = 0.42f),
                                            0.24f to Color.Transparent,
                                            0.58f to deepAtmosphereColor.copy(alpha = 0.30f),
                                            1.0f to deepAtmosphereColor.copy(alpha = 0.94f),
                                        ),
                                    ),
                                ),
                        )

                        // Minimal top bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.30f))
                                    .border(0.7.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                    .clickable(onClick = onNavigateBack),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_back),
                                    contentDescription = stringResource(R.string.cd_navigate_back),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = stringResource(R.string.now_playing_eyebrow).uppercase(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.6.sp,
                                    color = Color.White.copy(alpha = 0.62f),
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.now_playing_source),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.92f),
                                )
                            }
                            Spacer(modifier = Modifier.size(40.dp))
                        }

                        // Floating control card anchored to the bottom
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            if (!uiState.onlineErrorMessage.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xCC3B1316))
                                        .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = uiState.onlineErrorMessage,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = Color(0xFFFFD6D9),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = onRetryPlayback) {
                                        Text(
                                            text = stringResource(R.string.action_retry),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFFFD6D9),
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                lerp(dominantColor, Color(0xFF11141A), 0.62f).copy(alpha = 0.94f),
                                                lerp(deepAtmosphereColor, Color(0xFF080A0D), 0.30f).copy(alpha = 0.97f),
                                            ),
                                        ),
                                    )
                                    .border(
                                        width = 0.8.dp,
                                        color = Color.White.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(28.dp),
                                    )
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayTitle,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = track.artist,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color.White.copy(alpha = 0.62f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    if (uiState.currentSavedTrack != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (uiState.isCurrentTrackLiked) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        Color.Transparent
                                                    },
                                                )
                                                .border(
                                                    width = 1.2.dp,
                                                    color = if (uiState.isCurrentTrackLiked) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        Color.White.copy(alpha = 0.34f)
                                                    },
                                                    shape = CircleShape,
                                                )
                                                .clickable(onClick = onToggleLike),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                painter = painterResource(
                                                    if (uiState.isCurrentTrackLiked) {
                                                        R.drawable.ic_favorite
                                                    } else {
                                                        R.drawable.ic_favorite_border
                                                    },
                                                ),
                                                contentDescription = stringResource(
                                                    if (uiState.isCurrentTrackLiked) {
                                                        R.string.cd_unlike_track
                                                    } else {
                                                        R.string.cd_like_track
                                                    },
                                                ),
                                                tint = if (uiState.isCurrentTrackLiked) {
                                                    Color(0xFF111318)
                                                } else {
                                                    Color.White.copy(alpha = 0.88f)
                                                },
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                SleekThinSeekBar(
                                    positionMs = displayedPositionMs,
                                    durationMs = durationMs,
                                    onSeekTo = onSeekTo,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = formatDuration(displayedPositionMs),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.56f),
                                    )
                                    Text(
                                        text = "-${formatDuration((durationMs - displayedPositionMs).coerceAtLeast(0L))}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.56f),
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(
                                        onClick = onToggleShuffle,
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_shuffle),
                                            contentDescription = stringResource(
                                                if (uiState.isShuffleEnabled) {
                                                    R.string.cd_shuffle_on
                                                } else {
                                                    R.string.cd_shuffle_off
                                                },
                                            ),
                                            tint = if (uiState.isShuffleEnabled) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.White.copy(alpha = 0.52f)
                                            },
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = onSkipPrevious,
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_skip_previous),
                                            contentDescription = stringResource(R.string.cd_previous),
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }

                                    FilledIconButton(
                                        onClick = onTogglePlayPause,
                                        modifier = Modifier.size(62.dp),
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = Color.White,
                                            contentColor = Color(0xFF111318),
                                        ),
                                    ) {
                                        Icon(
                                            painter = painterResource(
                                                if (uiState.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                                            ),
                                            contentDescription = stringResource(
                                                if (uiState.isPlaying) R.string.cd_pause else R.string.cd_play,
                                            ),
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = onSkipNext,
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_skip_next),
                                            contentDescription = stringResource(R.string.cd_next),
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = onCycleRepeat,
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(
                                                if (uiState.repeatMode == Player.REPEAT_MODE_ONE) {
                                                    R.drawable.ic_repeat_one
                                                } else {
                                                    R.drawable.ic_repeat
                                                },
                                            ),
                                            contentDescription = stringResource(
                                                when (uiState.repeatMode) {
                                                    Player.REPEAT_MODE_ALL -> R.string.cd_repeat_all
                                                    Player.REPEAT_MODE_ONE -> R.string.cd_repeat_one
                                                    else -> R.string.cd_repeat_off
                                                },
                                            ),
                                            tint = if (uiState.repeatMode != Player.REPEAT_MODE_OFF) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.White.copy(alpha = 0.52f)
                                            },
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(0.7.dp)
                                        .background(Color.White.copy(alpha = 0.09f)),
                                )
                                Spacer(modifier = Modifier.height(4.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (uiState.currentSavedTrack != null) {
                                        IconButton(
                                            onClick = { if (!isDownloaded && !isDownloading) onDownloadCurrentTrack() },
                                            modifier = Modifier.size(44.dp),
                                        ) {
                                            if (isDownloading) {
                                                CircularProgressIndicator(
                                                    color = MaterialTheme.colorScheme.primary,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(19.dp),
                                                )
                                            } else {
                                                Icon(
                                                    painter = painterResource(
                                                        if (isDownloaded) {
                                                            R.drawable.ic_download_done
                                                        } else {
                                                            R.drawable.ic_download
                                                        },
                                                    ),
                                                    contentDescription = stringResource(
                                                        if (isDownloaded) {
                                                            R.string.cd_downloaded_track
                                                        } else {
                                                            R.string.cd_download_track
                                                        },
                                                    ),
                                                    tint = if (isDownloaded) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        Color.White.copy(alpha = 0.72f)
                                                    },
                                                    modifier = Modifier.size(21.dp),
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = { showAddToPlaylist = true },
                                            modifier = Modifier.size(44.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_playlist_add),
                                                contentDescription = stringResource(R.string.cd_add_to_playlist),
                                                tint = Color.White.copy(alpha = 0.72f),
                                                modifier = Modifier.size(21.dp),
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { showSleepTimerDialog = true },
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_timer),
                                            contentDescription = stringResource(R.string.you_menu_sleep_timer),
                                            tint = if (uiState.sleepTimerRemainingMs != null) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.White.copy(alpha = 0.72f)
                                            },
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = { showQueueSheet = true },
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_queue_music),
                                            contentDescription = stringResource(R.string.cd_open_queue),
                                            tint = if (uiState.manualQueueCount > 0) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.White.copy(alpha = 0.72f)
                                            },
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(
                                        width = 0.7.dp,
                                        color = Color.White.copy(alpha = 0.10f),
                                        shape = RoundedCornerShape(16.dp),
                                    )
                                    .clickable { isLyricsExpanded = true }
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_lyrics),
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = if (hasLyrics) 0.90f else 0.40f),
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.now_playing_lyrics_pill),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    val lyricsPillBg = Color.White.copy(alpha = 0.22f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .height(46.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(0.7.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (uiState.currentSavedTrack != null) {
                            IconButton(
                                onClick = onToggleLike,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (uiState.isCurrentTrackLiked) {
                                            R.drawable.ic_favorite
                                        } else {
                                            R.drawable.ic_favorite_border
                                        },
                                    ),
                                    contentDescription = stringResource(
                                        if (uiState.isCurrentTrackLiked) {
                                            R.string.cd_unlike_track
                                        } else {
                                            R.string.cd_like_track
                                        },
                                    ),
                                    tint = if (uiState.isCurrentTrackLiked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.White.copy(alpha = 0.84f)
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = { if (!isDownloaded && !isDownloading) onDownloadCurrentTrack() },
                                modifier = Modifier.size(40.dp),
                            ) {
                                if (isDownloading) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(
                                            if (isDownloaded) R.drawable.ic_download_done else R.drawable.ic_download,
                                        ),
                                        contentDescription = stringResource(
                                            if (isDownloaded) R.string.cd_downloaded_track else R.string.cd_download_track,
                                        ),
                                        tint = if (isDownloaded) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color.White.copy(alpha = 0.84f)
                                        },
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showAddToPlaylist = true },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_playlist_add),
                                    contentDescription = stringResource(R.string.cd_add_to_playlist),
                                    tint = Color.White.copy(alpha = 0.84f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (hasQueue) {
                            IconButton(
                                onClick = { showQueueSheet = true },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_queue_music),
                                    contentDescription = stringResource(R.string.cd_open_queue),
                                    tint = if (uiState.manualQueueCount > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.White.copy(alpha = 0.84f)
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(width = 44.dp, height = 34.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(lyricsPillBg)
                                .clickable { isLyricsExpanded = !isLyricsExpanded },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lyrics),
                                contentDescription = stringResource(R.string.lyrics_show_full),
                                tint = when {
                                    isLyricsExpanded -> Color.White
                                    hasLyrics -> Color.White.copy(alpha = 0.86f)
                                    else -> Color.White.copy(alpha = 0.44f)
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onToggleShuffle,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_shuffle),
                                contentDescription = stringResource(
                                    if (uiState.isShuffleEnabled) {
                                        R.string.cd_shuffle_on
                                    } else {
                                        R.string.cd_shuffle_off
                                    },
                                ),
                                tint = if (uiState.isShuffleEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.48f)
                                },
                                modifier = Modifier.size(21.dp),
                            )
                        }

                        IconButton(
                            onClick = onSkipPrevious,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_skip_previous),
                                contentDescription = stringResource(R.string.cd_previous),
                                tint = Color.White,
                                modifier = Modifier.size(27.dp),
                            )
                        }

                        FilledIconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier.size(58.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF111318),
                            ),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (uiState.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                                ),
                                contentDescription = stringResource(
                                    if (uiState.isPlaying) R.string.cd_pause else R.string.cd_play,
                                ),
                                modifier = Modifier.size(27.dp),
                            )
                        }

                        IconButton(
                            onClick = onSkipNext,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_skip_next),
                                contentDescription = stringResource(R.string.cd_next),
                                tint = Color.White,
                                modifier = Modifier.size(27.dp),
                            )
                        }

                        IconButton(
                            onClick = onCycleRepeat,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (uiState.repeatMode == Player.REPEAT_MODE_ONE) {
                                        R.drawable.ic_repeat_one
                                    } else {
                                        R.drawable.ic_repeat
                                    },
                                ),
                                contentDescription = stringResource(
                                    when (uiState.repeatMode) {
                                        Player.REPEAT_MODE_ALL -> R.string.cd_repeat_all
                                        Player.REPEAT_MODE_ONE -> R.string.cd_repeat_one
                                        else -> R.string.cd_repeat_off
                                    },
                                ),
                                tint = if (uiState.repeatMode != Player.REPEAT_MODE_OFF) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.48f)
                                },
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

