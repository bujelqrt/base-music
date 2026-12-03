package com.example.musicbase.ui

import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import com.example.musicbase.R
import com.example.musicbase.data.Track
import com.example.musicbase.data.lyrics.LyricsLine
import com.example.musicbase.data.lyrics.LyricsParser
import com.example.musicbase.data.lyrics.TrackLyrics
import com.example.musicbase.player.PlayerUiState
import com.example.musicbase.player.QueueEntry
import com.example.musicbase.player.formatDuration
import java.util.Locale
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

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

    val durationMs = uiState.durationMs.coerceAtLeast(0L)
    var isScrubbingArc by remember(track.id) { mutableStateOf(false) }
    var arcScrubFraction by remember(track.id) { mutableFloatStateOf(0f) }

    val liveFraction = if (durationMs > 0L) {
        (uiState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayedFraction = if (isScrubbingArc) arcScrubFraction else liveFraction
    val animatedDialFraction by animateFloatAsState(
        targetValue = displayedFraction.coerceIn(0f, 1f),
        animationSpec = if (isScrubbingArc) tween(0) else tween(110),
        label = "radial_dial_progress",
    )
    val displayedPositionMs = if (isScrubbingArc) {
        (arcScrubFraction * durationMs).toLong().coerceIn(0L, durationMs)
    } else {
        uiState.positionMs.coerceIn(0L, durationMs)
    }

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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(deepAtmosphereColor),
    ) {
        val density = LocalDensity.current
        val screenW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val screenH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // Unified curved dome & radial dial geometry
        val dialCrestY = screenH * 0.425f
        val dialCrestDp = with(density) { dialCrestY.toDp() }
        val arcRadius = screenW * 0.80f
        val circleCenterX = screenW * 0.5f
        val circleCenterY = dialCrestY + arcRadius
        val halfW = screenW * 0.5f
        val edgeDropPx = (arcRadius - sqrt((arcRadius * arcRadius - halfW * halfW).coerceAtLeast(0f)))
        val dialBottomEdgeY = dialCrestY + edgeDropPx
        val coverSize = (dialCrestDp - 88.dp).coerceIn(136.dp, minOf(maxWidth * 0.56f, 218.dp))

        // Shared soft atmospheric color gradient backdrop across both modes
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to domeTopColor.copy(alpha = 0.86f),
                            0.42f to lerp(domeTopColor, deepAtmosphereColor, 0.50f),
                            1.0f to deepAtmosphereColor,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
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
                        // 1. Soft atmospheric blurred artwork backdrop
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.68f)
                                .align(Alignment.TopCenter),
                        ) {
                            val backdropMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Modifier
                                    .fillMaxSize()
                                    .blur(28.dp)
                                    .alpha(0.62f)
                            } else {
                                Modifier
                                    .fillMaxSize()
                                    .alpha(0.36f)
                            }
                            if (track.artworkUri != null) {
                                ArtworkImage(
                                    uri = track.artworkUri,
                                    contentDescription = null,
                                    cornerRadius = 0.dp,
                                    placeholderIconSize = 64.dp,
                                    contentScale = ContentScale.Crop,
                                    modifier = backdropMod,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Black.copy(alpha = 0.42f),
                                                0.55f to dominantColor.copy(alpha = 0.24f),
                                                1.0f to domeTopColor.copy(alpha = 0.88f),
                                            ),
                                        ),
                                    ),
                            )
                        }

                        // 1b. Framed centered 1:1 cover card + top header safely above the dome crest
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(dialCrestDp)
                                .align(Alignment.TopCenter)
                                .statusBarsPadding(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.28f))
                                        .border(0.7.dp, Color.White.copy(alpha = 0.14f), CircleShape)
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
                                Text(
                                    text = stringResource(R.string.screen_now_playing),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.68f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.size(40.dp))
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(coverSize)
                                        .shadow(
                                            elevation = 20.dp,
                                            shape = RoundedCornerShape(20.dp),
                                            ambientColor = Color.Black,
                                            spotColor = Color.Black,
                                        )
                                        .clip(RoundedCornerShape(20.dp))
                                        .border(0.9.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(20.dp)),
                                ) {
                                    ArtworkImage(
                                        uri = track.artworkUri,
                                        contentDescription = stringResource(R.string.cd_artwork_placeholder),
                                        cornerRadius = 20.dp,
                                        placeholderIconSize = 64.dp,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }

                        // 2. Curved Atmospheric Dome + 76-Tick Precision Radial Dial (zero straight seam!)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(circleCenterX, circleCenterY)
                            val featherRadius = arcRadius + 74.dp.toPx()

                            // Soft feathered curved halo melting hero backdrop smoothly into dome
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colorStops = arrayOf(
                                        ((arcRadius - 8.dp.toPx()) / featherRadius).coerceIn(0f, 0.98f) to domeTopColor.copy(alpha = 0.92f),
                                        ((arcRadius + 16.dp.toPx()) / featherRadius).coerceIn(0f, 0.99f) to domeTopColor.copy(alpha = 0.52f),
                                        1.0f to Color.Transparent,
                                    ),
                                    center = center,
                                    radius = featherRadius,
                                ),
                                radius = featherRadius,
                                center = center,
                            )

                            // Main curved dome surface rising smoothly under the dial ticks
                            val domeBrush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to domeTopColor.copy(alpha = 0.92f),
                                    0.45f to lerp(domeTopColor, deepAtmosphereColor, 0.45f),
                                    1.0f to deepAtmosphereColor,
                                ),
                                startY = dialCrestY,
                                endY = size.height,
                            )
                            drawCircle(
                                brush = domeBrush,
                                radius = arcRadius,
                                center = center,
                            )
                            if (circleCenterY < size.height) {
                                drawRect(
                                    color = deepAtmosphereColor,
                                    topLeft = Offset(0f, circleCenterY - 2f),
                                    size = Size(size.width, size.height - circleCenterY + 4f),
                                )
                            }

                            // Whisper-thin luminous glass rim along the curved dome edge
                            val rimRadius = arcRadius - 1.dp.toPx()
                            drawCircle(
                                color = Color.White.copy(alpha = 0.14f),
                                radius = rimRadius,
                                center = center,
                                style = Stroke(width = 1.dp.toPx()),
                            )

                            // 76 precision hairline radial ticks spanning edge-to-edge along the dome rim
                            val tickCount = 76
                            val sweepDeg = 76.0
                            val startDeg = -90.0 - sweepDeg / 2.0
                            val shortTick = 6.5.dp.toPx()
                            val majorTick = 11.dp.toPx()
                            val needleTick = 18.dp.toPx()
                            val hairlineStroke = 1.1.dp.toPx()
                            val majorStroke = 1.45.dp.toPx()

                            for (i in 0..tickCount) {
                                val fraction = i.toFloat() / tickCount.toFloat()
                                val angleRad = (startDeg + sweepDeg * fraction) * (PI / 180.0)
                                val cosA = cos(angleRad).toFloat()
                                val sinA = sin(angleRad).toFloat()

                                val isMajor = i % 5 == 0
                                val isElapsed = fraction <= animatedDialFraction
                                val tickLen = if (isMajor) majorTick else shortTick

                                val innerR = arcRadius - tickLen * 0.42f
                                val outerR = arcRadius + tickLen * 0.58f

                                drawLine(
                                    color = if (isElapsed) {
                                        Color.White.copy(alpha = if (isMajor) 0.96f else 0.72f)
                                    } else {
                                        Color.White.copy(alpha = if (isMajor) 0.36f else 0.20f)
                                    },
                                    start = Offset(circleCenterX + cosA * innerR, circleCenterY + sinA * innerR),
                                    end = Offset(circleCenterX + cosA * outerR, circleCenterY + sinA * outerR),
                                    strokeWidth = if (isMajor) majorStroke else hairlineStroke,
                                    cap = StrokeCap.Round,
                                )
                            }

                            // Glowing indicator needle at exact playback progress
                            val needleAngle = (startDeg + sweepDeg * animatedDialFraction) * (PI / 180.0)
                            val nCos = cos(needleAngle).toFloat()
                            val nSin = sin(needleAngle).toFloat()
                            val nInner = arcRadius - needleTick * 0.42f
                            val nOuter = arcRadius + needleTick * 0.68f
                            val nStart = Offset(circleCenterX + nCos * nInner, circleCenterY + nSin * nInner)
                            val nEnd = Offset(circleCenterX + nCos * nOuter, circleCenterY + nSin * nOuter)

                            drawLine(
                                color = Color.White.copy(alpha = 0.28f),
                                start = nStart,
                                end = nEnd,
                                strokeWidth = 5.5.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = Color.White,
                                start = nStart,
                                end = nEnd,
                                strokeWidth = 2.1.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }

                        // 3. Interactive scrub hit target overlaid right along the curved radial dial
                        val scrubTopPx = (dialCrestY - with(density) { 26.dp.toPx() }).coerceAtLeast(0f)
                        val scrubHeightDp = with(density) { (edgeDropPx + 52.dp.toPx()).toDp() }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset { IntOffset(0, scrubTopPx.roundToInt()) }
                                .height(scrubHeightDp)
                                .pointerInput(durationMs > 0L) {
                                    if (durationMs <= 0L) return@pointerInput
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val padPx = 12.dp.toPx()
                                        val usableW = (size.width - padPx * 2f).coerceAtLeast(1f)
                                        var currentFraction = ((down.position.x - padPx) / usableW).coerceIn(0f, 1f)
                                        isScrubbingArc = true
                                        arcScrubFraction = currentFraction

                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) {
                                                isScrubbingArc = false
                                                onSeekTo((currentFraction * durationMs).toLong().coerceIn(0L, durationMs))
                                                break
                                            }
                                            change.consume()
                                            currentFraction = ((change.position.x - padPx) / usableW).coerceIn(0f, 1f)
                                            arcScrubFraction = currentFraction
                                        }
                                    }
                                },
                        )

                        // 4. Lower Dome Content: Timestamps + Full-Width Kinetic Lyrics + Song Info
                        val lowerContentTopDp = with(density) { (dialBottomEdgeY + 12.dp.toPx()).toDp() }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = lowerContentTopDp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = formatDuration(displayedPositionMs),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.56f),
                                )
                                Text(
                                    text = formatDuration(durationMs),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.56f),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clipToBounds()
                                    .padding(horizontal = 24.dp, vertical = 6.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                KineticKaraokeLyrics(
                                    lyrics = lyrics,
                                    isLoading = uiState.isLoadingLyrics,
                                    activeLineIndex = activeLyricIndex,
                                    positionMs = lyricsPositionMs,
                                    durationMs = durationMs,
                                    onSeekTo = { targetMs ->
                                        onSeekTo((targetMs - uiState.lyricsOffsetMs).coerceIn(0L, durationMs))
                                    },
                                    onOpenFullLyrics = { isLyricsExpanded = true },
                                )
                            }

                            if (!uiState.onlineErrorMessage.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp)
                                        .padding(bottom = 8.dp)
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

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = displayTitle,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = track.artist,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.66f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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

            // Persistent Bottom Chrome (always visible & interactive in both Cover & Lyrics modes!)
            val activeVideoId = uiState.currentSavedTrack?.videoId
            val isDownloaded = activeVideoId != null &&
                uiState.downloadedTracks.any { it.videoId == activeVideoId }
            val isDownloading = activeVideoId != null && uiState.downloadingVideoId == activeVideoId
            val hasQueue = uiState.queueEntries.isNotEmpty()
            val hasLyrics = lyrics != null && lyrics.lines.isNotEmpty()

            val lyricsPillBg by animateColorAsState(
                targetValue = if (isLyricsExpanded) Color.White.copy(alpha = 0.22f) else Color.Transparent,
                animationSpec = tween(220),
                label = "lyrics_pill_bg",
            )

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
                    if (uiState.currentSavedTrack?.videoId?.startsWith("sc:") != true) {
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
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.lyrics_loading),
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.62f),
                )
            }
        }

        lyrics == null || lyrics.lines.isEmpty() -> {
            Text(
                text = stringResource(R.string.lyrics_unavailable),
                fontSize = 15.sp,
                color = Color.White.copy(alpha = 0.48f),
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
            val thirdLine = lines.getOrNull(displayIndex + 2)

            // Fallback cadence-capped word sweep when exact word timestamps are absent
            val rawWordProgress = if (lyrics.isSynced && activeLineIndex >= 0 && activeLine.words.isEmpty()) {
                val startMs = activeLine.timeMs
                val endMs = when {
                    activeLine.endTimeMs > startMs -> activeLine.endTimeMs
                    nextLine != null && nextLine.timeMs > startMs -> nextLine.timeMs
                    durationMs > startMs -> durationMs
                    else -> startMs + 3_500L
                }
                val rawGapMs = (endMs - startMs).coerceAtLeast(650L)
                // Prevent silent instrumental pauses from stretching one short phrase across 10+ seconds
                val estimatedSingMs = (activeLine.text.length * 85L).coerceIn(1_400L, 4_500L)
                val effectiveSpanMs = minOf(rawGapMs, estimatedSingMs).coerceAtLeast(650L)
                ((positionMs - startMs).toFloat() / effectiveSpanMs.toFloat()).coerceIn(0f, 1f)
            } else if (!lyrics.isSynced) {
                1f
            } else {
                0f
            }

            val smoothWordProgress by animateFloatAsState(
                targetValue = rawWordProgress,
                animationSpec = tween(durationMillis = 65, easing = LinearEasing),
                label = "karaoke_word_sweep",
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenFullLyrics)
                    .padding(vertical = 4.dp),
            ) {
                AnimatedContent(
                    targetState = displayIndex,
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInVertically(tween(240)) { (it * 0.40f).roundToInt() }) togetherWith
                            (fadeOut(tween(150)) + slideOutVertically(tween(180)) { -(it * 0.40f).roundToInt() })
                    },
                    label = "kinetic_lyric_line",
                ) { idx ->
                    val line = lines.getOrNull(idx) ?: activeLine
                    val styledLine = if (idx == displayIndex && lyrics.isSynced && line.words.isNotEmpty()) {
                        buildExactWordSyncedString(
                            line = line,
                            positionMs = positionMs,
                        )
                    } else {
                        val lineProgress = if (idx == displayIndex) smoothWordProgress else 1f
                        buildKaraokeAnnotatedString(
                            text = line.text,
                            progress = lineProgress,
                        )
                    }
                    Text(
                        text = styledLine,
                        lineHeight = 35.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (nextLine != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = nextLine.text,
                        fontSize = 17.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.48f),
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

                if (thirdLine != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = thirdLine.text,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.24f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                if (lyrics.isSynced && thirdLine.timeMs >= 0L) {
                                    onSeekTo(thirdLine.timeMs)
                                } else {
                                    onOpenFullLyrics()
                                }
                            },
                    )
                }
            }
        }
    }
}

private fun buildExactWordSyncedString(
    line: LyricsLine,
    positionMs: Long,
) = buildAnnotatedString {
    line.words.forEachIndexed { idx, word ->
        val span = (word.endMs - word.startMs).coerceAtLeast(80L)
        val localFill = ((positionMs - word.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        val isActive = positionMs >= word.startMs && positionMs < word.endMs
        val isSung = positionMs >= word.endMs

        val wordAlpha = when {
            isSung -> 0.96f
            isActive -> 0.58f + 0.42f * localFill
            else -> 0.30f
        }
        val wordSize = when {
            isActive -> 29.sp
            isSung -> 25.sp
            else -> 23.sp
        }
        val wordWeight = when {
            isActive -> FontWeight.ExtraBold
            isSung -> FontWeight.Bold
            else -> FontWeight.SemiBold
        }
        val glow = if (isActive) {
            Shadow(
                color = Color.White.copy(alpha = 0.36f),
                offset = Offset.Zero,
                blurRadius = 14f,
            )
        } else {
            null
        }

        withStyle(
            SpanStyle(
                color = Color.White.copy(alpha = wordAlpha),
                fontSize = wordSize,
                fontWeight = wordWeight,
                shadow = glow,
            ),
        ) {
            append(word.text)
        }
        if (idx < line.words.lastIndex && !word.text.endsWith(" ")) {
            append(' ')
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
            localFill >= 1f -> 0.96f
            localFill > 0f -> 0.45f + 0.55f * localFill
            else -> 0.30f
        }
        val wordSize = when {
            isCurrentWord -> 29.sp
            localFill >= 1f -> 25.sp
            else -> 23.sp
        }
        val wordWeight = when {
            isCurrentWord -> FontWeight.ExtraBold
            localFill > 0.25f -> FontWeight.Bold
            else -> FontWeight.SemiBold
        }
        val glow = if (isCurrentWord) {
            Shadow(
                color = Color.White.copy(alpha = 0.36f),
                offset = Offset.Zero,
                blurRadius = 14f,
            )
        } else {
            null
        }

        withStyle(
            SpanStyle(
                color = Color.White.copy(alpha = wordAlpha),
                fontSize = wordSize,
                fontWeight = wordWeight,
                shadow = glow,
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
private fun ExpandedLyricsStage(
    track: Track,
    displayTitle: String,
    lyrics: TrackLyrics?,
    isLoadingLyrics: Boolean,
    activeLineIndex: Int,
    dominantColor: Color,
    deepColor: Color,
    positionMs: Long,
    durationMs: Long,
    lyricsOffsetMs: Long,
    onAdjustLyricsOffset: (Long) -> Unit,
    onResetLyricsOffset: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCollapseLyrics: () -> Unit,
) {
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isShareMode by rememberSaveable(track.id) { mutableStateOf(false) }
    var isRenderingShare by remember { mutableStateOf(false) }
    val selectedLineIndices = remember { mutableStateListOf<Int>() }

    LaunchedEffect(activeLineIndex) {
        if (!isShareMode && lyrics != null && lyrics.isSynced && activeLineIndex in lyrics.lines.indices) {
            listState.animateScrollToItem(
                index = (activeLineIndex - 2).coerceAtLeast(0),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        // Subtle top bar: Collapse pill + sync offset controls (if synced) + Share Lyrics button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.24f))
                    .border(0.7.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .clickable(onClick = onCollapseLyrics),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.cd_close_lyrics),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                if (lyrics?.isSynced == true) {
                    val offsetSeconds = lyricsOffsetMs / 1000.0
                    val offsetText = String.format(Locale.US, "%+.1fs", offsetSeconds)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.10f))
                                .clickable { onAdjustLyricsOffset(-500L) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "-0.5s",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = if (lyricsOffsetMs != 0L) 0.22f else 0.08f))
                                .clickable(onClick = onResetLyricsOffset)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "${stringResource(R.string.lyrics_sync_label)} $offsetText",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.90f),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.10f))
                                .clickable { onAdjustLyricsOffset(500L) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "+0.5s",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.lyrics_show_full),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
            }

            if (lyrics != null && lyrics.lines.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isShareMode) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            } else {
                                Color.Black.copy(alpha = 0.24f)
                            },
                        )
                        .border(0.7.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .clickable {
                            isShareMode = !isShareMode
                            selectedLineIndices.clear()
                            if (isShareMode && activeLineIndex in lyrics.lines.indices) {
                                selectedLineIndices.add(activeLineIndex)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_share),
                        contentDescription = stringResource(R.string.cd_share_lyrics),
                        tint = if (isShareMode) MaterialTheme.colorScheme.primary else Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(40.dp))
            }
        }

        if (isShareMode && lyrics != null) {
            Text(
                text = "${stringResource(R.string.lyrics_share_hint)} (${selectedLineIndices.size}/4)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }

        // Main scrollable lyrics body with gentle top/bottom fade
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when {
                isLoadingLyrics -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.lyrics_loading),
                                fontSize = 15.sp,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                        }
                    }
                }

                lyrics == null || lyrics.lines.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.lyrics_unavailable),
                            fontSize = 16.sp,
                            color = Color.White.copy(alpha = 0.56f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        itemsIndexed(
                            items = lyrics.lines,
                            key = { idx, line -> "${idx}_${line.timeMs}" },
                        ) { index, line ->
                            val isCurrent = lyrics.isSynced && index == activeLineIndex
                            val isPassed = lyrics.isSynced && activeLineIndex >= 0 && index < activeLineIndex
                            val isSelectedForShare = isShareMode && index in selectedLineIndices
                            val color = when {
                                isShareMode -> if (isSelectedForShare) Color.White else Color.White.copy(alpha = 0.48f)
                                isCurrent -> Color.White
                                isPassed -> Color.White.copy(alpha = 0.34f)
                                else -> Color.White.copy(alpha = 0.62f)
                            }
                            val rowMod = when {
                                isShareMode -> Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isSelectedForShare) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                                    )
                                    .clickable {
                                        if (index in selectedLineIndices) {
                                            selectedLineIndices.remove(index)
                                        } else if (selectedLineIndices.size < 4) {
                                            selectedLineIndices.add(index)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)

                                lyrics.isSynced && line.timeMs >= 0L -> Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        onSeekTo((line.timeMs - lyricsOffsetMs).coerceIn(0L, durationMs))
                                    }
                                    .padding(vertical = 2.dp)

                                else -> Modifier.fillMaxWidth()
                            }

                            Text(
                                text = line.text,
                                fontSize = if (isCurrent || isSelectedForShare) 24.sp else 20.sp,
                                lineHeight = if (isCurrent || isSelectedForShare) 32.sp else 27.sp,
                                fontWeight = if (isCurrent || isSelectedForShare) FontWeight.ExtraBold else FontWeight.Bold,
                                color = color,
                                modifier = rowMod,
                            )
                        }
                    }
                }
            }

            // Soft bottom atmospheric fade before the compact track strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, deepColor.copy(alpha = 0.72f)),
                        ),
                    ),
            )
        }

        // Compact Song Strip (tap thumbnail or row to smoothly return to Cover & Curved Dial!)
        if (isShareMode && lyrics != null && lyrics.lines.isNotEmpty()) {
            Button(
                onClick = {
                    val chosen = selectedLineIndices
                        .sorted()
                        .mapNotNull { lyrics.lines.getOrNull(it)?.text }
                    if (chosen.isNotEmpty() && !isRenderingShare) {
                        isRenderingShare = true
                        scope.launch {
                            LyricsCardSharer.shareLyricsCard(
                                context = context,
                                title = displayTitle,
                                artist = track.artist,
                                artworkUri = track.artworkUri,
                                selectedLines = chosen,
                                dominantArgb = dominantColor.toArgb(),
                                deepArgb = deepColor.toArgb(),
                            )
                            isRenderingShare = false
                            isShareMode = false
                            selectedLineIndices.clear()
                        }
                    }
                },
                enabled = selectedLineIndices.isNotEmpty() && !isRenderingShare,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Text(
                    text = if (isRenderingShare) {
                        stringResource(R.string.lyrics_share_rendering)
                    } else {
                        stringResource(R.string.lyrics_share_action)
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCollapseLyrics)
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtworkImage(
                    uri = track.artworkUri,
                    contentDescription = displayTitle,
                    cornerRadius = 8.dp,
                    placeholderIconSize = 18.dp,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(42.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.64f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Sleek custom thin seek bar (matches modern Apple Music / Spotify track without bulky thumb)
            SleekThinSeekBar(
                positionMs = positionMs,
                durationMs = durationMs,
                onSeekTo = onSeekTo,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatDuration(positionMs),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.56f),
                )
                Text(
                    text = formatDuration(durationMs),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.56f),
                )
            }
        }
    }
}

@Composable
private fun SleekThinSeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val liveFraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val fraction = if (isDragging) dragFraction else liveFraction
    val latestDuration by rememberUpdatedState(durationMs)
    val latestOnSeek by rememberUpdatedState(onSeekTo)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(durationMs > 0L) {
                if (durationMs <= 0L) return@pointerInput
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    latestOnSeek((frac * latestDuration).toLong().coerceIn(0L, latestDuration))
                }
            }
            .pointerInput(durationMs > 0L) {
                if (durationMs <= 0L) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        isDragging = false
                        latestOnSeek((dragFraction * latestDuration).toLong().coerceIn(0L, latestDuration))
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isDragging) 6.dp else 4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.005f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

private val SpotifyEmerald = Color(0xFF1DB954)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpNextQueueBottomSheet(
    entries: List<QueueEntry>,
    activeIndex: Int,
    manualQueueCount: Int,
    isPlaying: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: Int,
    sleepTimerRemainingMs: Long?,
    onTogglePlayPause: () -> Unit,
    onPlayIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onClearManualQueue: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isEditMode by rememberSaveable { mutableStateOf(false) }
    val activeEntry = entries.getOrNull(activeIndex)
    val playingContextName = activeEntry?.artist?.takeIf { it.isNotBlank() && it != "-" }
        ?: stringResource(R.string.app_name)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = Color(0xFF16181D),
        contentColor = Color.White,
        scrimColor = Color.Black.copy(alpha = 0.62f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.30f)),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.74f)
                .navigationBarsPadding(),
        ) {
            // Header: "Antrean" + "Memutar <source>" on left, pill "Edit" button on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.queue_title),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = Color.White.copy(alpha = 0.58f))) {
                                append(stringResource(R.string.queue_playing_prefix))
                                append(" ")
                            }
                            withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Medium)) {
                                append(playingContextName)
                            }
                        },
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isEditMode) Color.White else Color.White.copy(alpha = 0.12f),
                        )
                        .clickable { isEditMode = !isEditMode }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(
                            if (isEditMode) R.string.queue_done else R.string.queue_edit,
                        ),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isEditMode) Color(0xFF121419) else Color.White,
                    )
                }
            }

            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.queue_empty),
                        color = Color.White.copy(alpha = 0.56f),
                    )
                }
            } else {
                val manualStart = activeIndex + 1
                val manualEndExclusive = (manualStart + manualQueueCount.coerceAtLeast(0))
                    .coerceIn(manualStart, entries.size)
                val manualIndices = (manualStart until manualEndExclusive).toList()
                val autoIndices = (manualEndExclusive until entries.size).toList()

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 8.dp),
                ) {
                    if (activeEntry != null) {
                        item(key = "q_active_${activeEntry.videoId}") {
                            QueueActiveTrackRow(
                                entry = activeEntry,
                                isPlaying = isPlaying,
                                onTogglePlayPause = onTogglePlayPause,
                            )
                        }
                    }

                    if (manualIndices.isNotEmpty()) {
                        item(key = "q_manual_hdr") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.queue_manual_section),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SpotifyEmerald,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onClearManualQueue) {
                                    Text(
                                        text = stringResource(R.string.queue_clear_manual),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White.copy(alpha = 0.72f),
                                    )
                                }
                            }
                        }
                        itemsIndexed(
                            items = manualIndices,
                            key = { _, idx -> "q_manual_${entries[idx].videoId}" },
                        ) { pos, queueIdx ->
                            val item = entries[queueIdx]
                            QueueDrawerTrackRow(
                                entry = item,
                                queueIndex = queueIdx,
                                minIndex = manualStart,
                                maxIndex = manualEndExclusive - 1,
                                isEditMode = isEditMode,
                                canMoveUp = pos > 0,
                                onClick = { onPlayIndex(queueIdx) },
                                onMoveItem = onMoveItem,
                                onRemove = { onRemoveIndex(queueIdx) },
                            )
                        }
                    }

                    if (autoIndices.isNotEmpty()) {
                        if (manualIndices.isNotEmpty()) {
                            item(key = "q_next_hdr") {
                                Text(
                                    text = stringResource(R.string.queue_up_next),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.56f),
                                    modifier = Modifier.padding(
                                        start = 20.dp,
                                        end = 20.dp,
                                        top = 12.dp,
                                        bottom = 4.dp,
                                    ),
                                )
                            }
                        }
                        itemsIndexed(
                            items = autoIndices,
                            key = { _, idx -> "q_auto_${entries[idx].videoId}" },
                        ) { pos, queueIdx ->
                            val item = entries[queueIdx]
                            QueueDrawerTrackRow(
                                entry = item,
                                queueIndex = queueIdx,
                                minIndex = manualEndExclusive,
                                maxIndex = entries.lastIndex,
                                isEditMode = isEditMode,
                                canMoveUp = pos > 0,
                                onClick = { onPlayIndex(queueIdx) },
                                onMoveItem = onMoveItem,
                                onRemove = { onRemoveIndex(queueIdx) },
                            )
                        }
                    }

                    if (manualIndices.isEmpty() && autoIndices.isEmpty()) {
                        item(key = "q_swipe_hint") {
                            Spacer(modifier = Modifier.height(20.dp))
                            Text(
                                text = stringResource(R.string.queue_swipe_hint),
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = Color.White.copy(alpha = 0.48f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 14.dp),
                            )
                        }
                    }
                }
            }

            // Bottom 3-button quick control bar (Shuffle, Ulang, Pengatur Waktu)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QueueBottomActionCard(
                    iconRes = R.drawable.ic_shuffle,
                    label = stringResource(R.string.queue_action_shuffle),
                    isActive = isShuffleEnabled,
                    onClick = onToggleShuffle,
                    modifier = Modifier.weight(1f),
                )
                QueueBottomActionCard(
                    iconRes = if (repeatMode == Player.REPEAT_MODE_ONE) {
                        R.drawable.ic_repeat_one
                    } else {
                        R.drawable.ic_repeat
                    },
                    label = stringResource(R.string.queue_action_repeat),
                    isActive = repeatMode != Player.REPEAT_MODE_OFF,
                    onClick = onCycleRepeat,
                    modifier = Modifier.weight(1f),
                )
                QueueBottomActionCard(
                    iconRes = R.drawable.ic_timer,
                    label = sleepTimerRemainingMs?.let { formatDuration(it) }
                        ?: stringResource(R.string.queue_action_timer),
                    isActive = sleepTimerRemainingMs != null,
                    onClick = onOpenSleepTimer,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QueueActiveTrackRow(
    entry: QueueEntry,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
) {
    val cleanTitle = remember(entry.title, entry.artist) {
        val (c, _) = LyricsParser.cleanQueryMetadata(entry.title, entry.artist)
        c.ifBlank { entry.title }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTogglePlayPause)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(
            uri = entry.thumbnailUrl.takeIf { it.isNotBlank() }?.let(Uri::parse),
            contentDescription = cleanTitle,
            cornerRadius = 6.dp,
            placeholderIconSize = 20.dp,
            modifier = Modifier.size(50.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiniEqualizerBars(isPlaying = isPlaying)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = cleanTitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SpotifyEmerald,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = entry.artist,
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(
                    if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                ),
                contentDescription = stringResource(
                    if (isPlaying) R.string.cd_pause else R.string.cd_play,
                ),
                tint = Color(0xFF121419),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun MiniEqualizerBars(
    isPlaying: Boolean,
) {
    val infinite = rememberInfiniteTransition(label = "queue_eq_bars")
    val bar1 by infinite.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq_b1",
    )
    val bar2 by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(360, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq_b2",
    )
    val bar3 by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq_b3",
    )
    val h1 = if (isPlaying) bar1 else 0.45f
    val h2 = if (isPlaying) bar2 else 0.85f
    val h3 = if (isPlaying) bar3 else 0.60f

    Canvas(modifier = Modifier.size(width = 13.dp, height = 13.dp)) {
        val barWidth = size.width / 4.4f
        val gap = (size.width - barWidth * 3f) / 2f
        val heights = floatArrayOf(h1, h2, h3)
        val corner = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)
        for (i in 0..2) {
            val h = (size.height * heights[i]).coerceAtLeast(barWidth)
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = SpotifyEmerald,
                topLeft = Offset(x, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = corner,
            )
        }
    }
}

@Composable
private fun QueueDrawerTrackRow(
    entry: QueueEntry,
    queueIndex: Int,
    minIndex: Int,
    maxIndex: Int,
    isEditMode: Boolean,
    canMoveUp: Boolean,
    onClick: () -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemove: () -> Unit,
) {
    val cleanTitle = remember(entry.title, entry.artist) {
        val (c, _) = LyricsParser.cleanQueryMetadata(entry.title, entry.artist)
        c.ifBlank { entry.title }
    }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val stepPx = remember(density) { with(density) { 56.dp.toPx() } }
    val latestIdx by rememberUpdatedState(queueIndex)
    val latestMin by rememberUpdatedState(minIndex)
    val latestMax by rememberUpdatedState(maxIndex)
    val latestOnMove by rememberUpdatedState(onMoveItem)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(
            uri = entry.thumbnailUrl.takeIf { it.isNotBlank() }?.let(Uri::parse),
            contentDescription = cleanTitle,
            cornerRadius = 6.dp,
            placeholderIconSize = 20.dp,
            modifier = Modifier.size(50.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = cleanTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = entry.artist,
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.60f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isEditMode) {
            if (canMoveUp) {
                IconButton(
                    onClick = { latestOnMove(latestIdx, latestIdx - 1) },
                    modifier = Modifier.size(36.dp),
                ) {
                    Text(
                        text = "\u2191",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.80f),
                    )
                }
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.cd_remove_queue),
                    tint = Color(0xFFFF7A7A),
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .pointerInput(entry.videoId) {
                        var accDrag = 0f
                        detectVerticalDragGestures(
                            onDragStart = { accDrag = 0f },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                accDrag += dragAmount
                                if (accDrag <= -stepPx && latestIdx > latestMin) {
                                    latestOnMove(latestIdx, latestIdx - 1)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    accDrag += stepPx
                                } else if (accDrag >= stepPx && latestIdx < latestMax) {
                                    latestOnMove(latestIdx, latestIdx + 1)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    accDrag -= stepPx
                                }
                            },
                            onDragEnd = { accDrag = 0f },
                            onDragCancel = { accDrag = 0f },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_drag_handle),
                    contentDescription = stringResource(R.string.cd_reorder_queue),
                    tint = Color.White.copy(alpha = 0.62f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun QueueBottomActionCard(
    iconRes: Int,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(14.dp)
    val bgColor = if (isActive) {
        SpotifyEmerald.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.08f)
    }
    val borderColor = if (isActive) {
        SpotifyEmerald.copy(alpha = 0.50f)
    } else {
        Color.White.copy(alpha = 0.06f)
    }
    val contentTint = if (isActive) SpotifyEmerald else Color.White

    Column(
        modifier = modifier
            .height(68.dp)
            .clip(cardShape)
            .background(bgColor)
            .border(0.8.dp, borderColor, cardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = contentTint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = contentTint.copy(alpha = if (isActive) 1f else 0.88f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
