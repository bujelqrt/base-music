package com.example.musicbase.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import com.example.musicbase.R
import com.example.musicbase.data.Track
import com.example.musicbase.data.lyrics.LyricsParser
import com.example.musicbase.data.lyrics.TrackLyrics
import com.example.musicbase.player.PlayerUiState
import com.example.musicbase.player.formatDuration
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NowPlayingScreen(
    uiState: PlayerUiState,
    onVisibilityChanged: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    onToggleLike: () -> Unit,
    onAddCurrentTrackToPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAddToPlaylist by rememberSaveable { mutableStateOf(false) }
    var showFullLyrics by rememberSaveable { mutableStateOf(false) }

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
    val deepAtmosphereColor = lerp(dominantColor, Color(0xFF0A0C10), 0.58f)

    val durationMs = uiState.durationMs.coerceAtLeast(0L)
    var isScrubbingArc by remember(track.id) { mutableStateOf(false) }
    var arcScrubFraction by remember(track.id) { mutableFloatStateOf(0f) }

    val liveFraction = if (durationMs > 0L) {
        (uiState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayedFraction = if (isScrubbingArc) arcScrubFraction else liveFraction
    val displayedPositionMs = if (isScrubbingArc) {
        (arcScrubFraction * durationMs).toLong().coerceIn(0L, durationMs)
    } else {
        uiState.positionMs.coerceIn(0L, durationMs)
    }

    val lyrics = uiState.lyrics
    val activeLyricIndex = remember(lyrics, displayedPositionMs) {
        if (lyrics != null && lyrics.isSynced) {
            LyricsParser.findActiveLineIndex(lyrics.lines, displayedPositionMs)
        } else {
            -1
        }
    }

    if (showFullLyrics && lyrics != null && lyrics.lines.isNotEmpty()) {
        FullScreenLyricsDialog(
            track = track,
            lyrics = lyrics,
            activeLineIndex = activeLyricIndex,
            dominantColor = dominantColor,
            deepColor = deepAtmosphereColor,
            isPlaying = uiState.isPlaying,
            positionMs = displayedPositionMs,
            durationMs = durationMs,
            onSeekTo = onSeekTo,
            onTogglePlayPause = onTogglePlayPause,
            onDismiss = { showFullLyrics = false },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to dominantColor,
                        0.55f to lerp(dominantColor, deepAtmosphereColor, 0.45f),
                        1.0f to deepAtmosphereColor,
                    ),
                ),
            ),
    ) {
        // Full-bleed top hero artwork melting into the adaptive dominant atmosphere
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.47f)
                .align(Alignment.TopCenter),
        ) {
            ArtworkImage(
                uri = track.artworkUri,
                contentDescription = stringResource(R.string.cd_artwork_placeholder),
                cornerRadius = 0.dp,
                placeholderIconSize = 72.dp,
                modifier = Modifier.fillMaxSize(),
            )
            // Subtle top scrim so status bar & Back icon stay crisp on bright covers
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.46f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            // Seamless bottom melt into the dominant atmospheric color
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.52f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.62f to dominantColor.copy(alpha = 0.72f),
                                1.0f to dominantColor,
                            ),
                        ),
                    ),
            )
        }

        // Foreground vertical layout: Top Bar -> Artwork space -> Radial Arc -> Karaoke Lyrics -> Bottom Footer
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Minimal floating top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.cd_navigate_back),
                        tint = Color.White,
                    )
                }
                Text(
                    text = stringResource(R.string.screen_now_playing).uppercase(),
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.size(48.dp))
            }

            // Breathing room over the full-bleed hero artwork
            Spacer(modifier = Modifier.weight(0.95f))

            // Curved radial tick-mark arc dial right across the cover-to-lyrics seam
            RadialArcSeekBar(
                progress = displayedFraction,
                enabled = durationMs > 0L,
                elapsedText = formatDuration(displayedPositionMs),
                durationText = formatDuration(durationMs),
                onScrubChange = { fraction ->
                    isScrubbingArc = true
                    arcScrubFraction = fraction
                },
                onScrubFinished = { fraction ->
                    isScrubbingArc = false
                    onSeekTo((fraction * durationMs).toLong().coerceIn(0L, durationMs))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp),
            )

            // Hero kinetic word-by-word synced karaoke lyrics
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.15f)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                KineticKaraokeLyrics(
                    lyrics = lyrics,
                    isLoading = uiState.isLoadingLyrics,
                    activeLineIndex = activeLyricIndex,
                    positionMs = displayedPositionMs,
                    durationMs = durationMs,
                    onSeekTo = onSeekTo,
                    onOpenFullLyrics = { showFullLyrics = true },
                )
            }

            if (!uiState.onlineErrorMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xCC3B1316))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = uiState.onlineErrorMessage,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = Color(0xFFFFD6D9),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Minimal editorial bottom row: Artist + Title (left) & Like + Playlist (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.artist,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = track.title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (uiState.currentSavedTrack != null) {
                    IconButton(
                        onClick = onToggleLike,
                        modifier = Modifier.size(44.dp),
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
                                Color.White.copy(alpha = 0.85f)
                            },
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(
                        onClick = { showAddToPlaylist = true },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_playlist_add),
                            contentDescription = stringResource(R.string.cd_add_to_playlist),
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Clean minimal playback controls row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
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
                            Color.White
                        } else {
                            Color.White.copy(alpha = 0.48f)
                        },
                        modifier = Modifier.size(22.dp),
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
                    modifier = Modifier.size(56.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0C0E13),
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

                val repeatIcon = if (uiState.repeatMode == Player.REPEAT_MODE_ONE) {
                    R.drawable.ic_repeat_one
                } else {
                    R.drawable.ic_repeat
                }
                val repeatDescription = when (uiState.repeatMode) {
                    Player.REPEAT_MODE_ALL -> R.string.cd_repeat_all
                    Player.REPEAT_MODE_ONE -> R.string.cd_repeat_one
                    else -> R.string.cd_repeat_off
                }
                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        painter = painterResource(repeatIcon),
                        contentDescription = stringResource(repeatDescription),
                        tint = if (uiState.repeatMode != Player.REPEAT_MODE_OFF) {
                            Color.White
                        } else {
                            Color.White.copy(alpha = 0.48f)
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RadialArcSeekBar(
    progress: Float,
    enabled: Boolean,
    elapsedText: String,
    durationText: String,
    onScrubChange: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeProgress = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = safeProgress,
        animationSpec = tween(140),
        label = "radial_arc_progress",
    )

    Box(
        modifier = modifier.pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val padPx = 20.dp.toPx()
                val usableW = (size.width - padPx * 2f).coerceAtLeast(1f)
                var currentFraction = ((down.position.x - padPx) / usableW).coerceIn(0f, 1f)
                onScrubChange(currentFraction)

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        onScrubFinished(currentFraction)
                        break
                    }
                    change.consume()
                    currentFraction = ((change.position.x - padPx) / usableW).coerceIn(0f, 1f)
                    onScrubChange(currentFraction)
                }
            }
        },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val tickCount = 56
            val sweepDeg = 76.0
            val startDeg = -90.0 - sweepDeg / 2.0
            val radius = size.width * 0.74f
            val centerX = size.width * 0.5f
            val centerY = radius + 24.dp.toPx()

            val shortTick = 8.dp.toPx()
            val majorTick = 13.dp.toPx()
            val needleTick = 19.dp.toPx()
            val normalStroke = 1.4.dp.toPx()
            val needleStroke = 2.4.dp.toPx()

            for (i in 0..tickCount) {
                val fraction = i.toFloat() / tickCount.toFloat()
                val angleRad = (startDeg + sweepDeg * fraction) * (PI / 180.0)
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()

                val isMajor = i % 4 == 0
                val isElapsed = fraction <= animatedProgress
                val tickLen = if (isMajor) majorTick else shortTick

                val innerR = radius - tickLen * 0.45f
                val outerR = radius + tickLen * 0.55f

                val start = Offset(centerX + cosA * innerR, centerY + sinA * innerR)
                val end = Offset(centerX + cosA * outerR, centerY + sinA * outerR)

                drawLine(
                    color = if (isElapsed) {
                        Color.White.copy(alpha = if (isMajor) 0.95f else 0.78f)
                    } else {
                        Color.White.copy(alpha = if (isMajor) 0.38f else 0.22f)
                    },
                    start = start,
                    end = end,
                    strokeWidth = normalStroke,
                    cap = StrokeCap.Round,
                )
            }

            // Bright indicator needle at exact playback progress
            val needleAngle = (startDeg + sweepDeg * animatedProgress) * (PI / 180.0)
            val nCos = cos(needleAngle).toFloat()
            val nSin = sin(needleAngle).toFloat()
            val nInner = radius - needleTick * 0.45f
            val nOuter = radius + needleTick * 0.65f
            drawLine(
                color = Color.White,
                start = Offset(centerX + nCos * nInner, centerY + nSin * nInner),
                end = Offset(centerX + nCos * nOuter, centerY + nSin * nOuter),
                strokeWidth = needleStroke,
                cap = StrokeCap.Round,
            )
        }

        // Subtle elapsed & total timestamps tucked cleanly at the arc ends
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = elapsedText,
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.62f),
            )
            Text(
                text = durationText,
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.62f),
            )
        }
    }
}

@Composable
private fun KineticKaraokeLyrics(
    lyrics: TrackLyrics?,
    isLoading: Boolean,
    activeLineIndex: Int,
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    onOpenFullLyrics: () -> Unit,
) {
    when {
        isLoading -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = Color.White.copy(alpha = 0.85f),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.lyrics_loading),
                    fontSize = 15.sp,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
        }

        lyrics == null || lyrics.lines.isEmpty() -> {
            Text(
                text = stringResource(R.string.lyrics_unavailable),
                fontSize = 15.sp,
                color = Color.White.copy(alpha = 0.52f),
            )
        }

        else -> {
            val lines = lyrics.lines
            val displayIndex = if (lyrics.isSynced) {
                activeLineIndex.coerceIn(0, lines.lastIndex)
            } else {
                0
            }
            val activeLine = lines[displayIndex]
            val nextLine = lines.getOrNull(displayIndex + 1)

            // Smooth word-by-word progression across the active line's time window
            val rawWordProgress = if (lyrics.isSynced && activeLineIndex >= 0) {
                val startMs = activeLine.timeMs
                val nextMs = nextLine?.timeMs
                    ?: durationMs.takeIf { it > startMs }
                    ?: (startMs + 4_000L)
                val spanMs = (nextMs - startMs).coerceAtLeast(700L)
                ((positionMs - startMs).toFloat() / spanMs.toFloat()).coerceIn(0f, 1f)
            } else if (!lyrics.isSynced) {
                1f
            } else {
                0f
            }

            val smoothWordProgress by animateFloatAsState(
                targetValue = rawWordProgress,
                animationSpec = tween(durationMillis = 150),
                label = "karaoke_word_sweep",
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenFullLyrics)
                    .padding(vertical = 8.dp),
            ) {
                AnimatedContent(
                    targetState = displayIndex,
                    transitionSpec = {
                        (fadeIn(tween(260)) + slideInVertically(tween(280)) { it / 3 }) togetherWith
                            (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 })
                    },
                    label = "kinetic_lyric_line",
                ) { idx ->
                    val line = lines.getOrNull(idx) ?: activeLine
                    val lineProgress = if (idx == displayIndex) smoothWordProgress else 1f
                    val styledLine = buildKaraokeAnnotatedString(
                        text = line.text,
                        progress = lineProgress,
                    )
                    Text(
                        text = styledLine,
                        lineHeight = 34.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (nextLine != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = nextLine.text,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.46f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                if (lyrics.isSynced && nextLine.timeMs >= 0L) {
                                    onSeekTo(nextLine.timeMs)
                                } else {
                                    onOpenFullLyrics()
                                }
                            },
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.lyrics_show_full),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.56f),
                )
            }
        }
    }
}

private fun buildKaraokeAnnotatedString(
    text: String,
    progress: Float,
) = buildAnnotatedString {
    val words = text.split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return@buildAnnotatedString

    val totalChars = words.sumOf { it.length }.coerceAtLeast(1)
    var consumedChars = 0

    words.forEachIndexed { idx, word ->
        val startFrac = consumedChars.toFloat() / totalChars.toFloat()
        consumedChars += word.length
        val endFrac = consumedChars.toFloat() / totalChars.toFloat()

        val wordSpan = (endFrac - startFrac).coerceAtLeast(0.01f)
        val localFill = ((progress - startFrac) / wordSpan).coerceIn(0f, 1f)
        val isCurrentWord = progress in startFrac..endFrac && progress > 0f && progress < 1f

        val wordAlpha = when {
            localFill >= 1f -> 1f
            localFill > 0f -> 0.42f + 0.58f * localFill
            else -> 0.34f
        }

        withStyle(
            SpanStyle(
                color = Color.White.copy(alpha = wordAlpha),
                fontSize = if (isCurrentWord) 27.sp else 25.sp,
                fontWeight = if (localFill > 0.2f) FontWeight.ExtraBold else FontWeight.Bold,
            ),
        ) {
            append(word)
        }
        if (idx < words.lastIndex) {
            append(' ')
        }
    }
}

@Composable
private fun FullScreenLyricsDialog(
    track: Track,
    lyrics: TrackLyrics,
    activeLineIndex: Int,
    dominantColor: Color,
    deepColor: Color,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onDismiss: () -> Unit,
) {
    val listState = rememberLazyListState()

    LaunchedEffect(activeLineIndex) {
        if (lyrics.isSynced && activeLineIndex in lyrics.lines.indices) {
            listState.animateScrollToItem(
                index = (activeLineIndex - 2).coerceAtLeast(0),
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(dominantColor, deepColor),
                    ),
                )
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cd_close_lyrics),
                        tint = Color.White,
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                itemsIndexed(
                    items = lyrics.lines,
                    key = { idx, line -> "${idx}_${line.timeMs}" },
                ) { index, line ->
                    val isCurrent = lyrics.isSynced && index == activeLineIndex
                    val isPassed = lyrics.isSynced && activeLineIndex >= 0 && index < activeLineIndex
                    val color = when {
                        isCurrent -> Color.White
                        isPassed -> Color.White.copy(alpha = 0.36f)
                        else -> Color.White.copy(alpha = 0.65f)
                    }
                    val rowMod = if (lyrics.isSynced && line.timeMs >= 0L) {
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSeekTo(line.timeMs) }
                            .padding(vertical = 2.dp)
                    } else {
                        Modifier.fillMaxWidth()
                    }

                    Text(
                        text = line.text,
                        fontSize = if (isCurrent) 24.sp else 20.sp,
                        lineHeight = if (isCurrent) 32.sp else 27.sp,
                        fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Bold,
                        color = color,
                        modifier = rowMod,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Slider(
                    value = positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat(),
                    onValueChange = { onSeekTo(it.toLong()) },
                    valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                    enabled = durationMs > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatDuration(positionMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Text(
                        text = formatDuration(durationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                FilledIconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(56.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0C0E13),
                    ),
                ) {
                    Icon(
                        painter = painterResource(
                            if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                        ),
                        contentDescription = stringResource(
                            if (isPlaying) R.string.cd_pause else R.string.cd_play,
                        ),
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}
