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
internal fun ExpandedLyricsStage(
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
internal fun SleekThinSeekBar(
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

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(durationMs > 0L) {
                if (durationMs <= 0L) return@pointerInput
                detectTapGestures { offset ->
                    val pad = 8.dp.toPx()
                    val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                    val frac = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                    latestOnSeek((frac * latestDuration).toLong().coerceIn(0L, latestDuration))
                }
            }
            .pointerInput(durationMs > 0L) {
                if (durationMs <= 0L) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val pad = 8.dp.toPx()
                        val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                        dragFraction = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val pad = 8.dp.toPx()
                        val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                        dragFraction = ((change.position.x - pad) / usable).coerceIn(0f, 1f)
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
    ) {
        val pad = 8.dp.toPx()
        val trackStart = pad
        val trackEnd = (size.width - pad).coerceAtLeast(trackStart + 1f)
        val trackWidth = trackEnd - trackStart
        val progressX = trackStart + trackWidth * fraction
        val trackHeight = (if (isDragging) 5.dp else 3.dp).toPx()
        val thumbRadius = (if (isDragging) 7.dp else 5.5.dp).toPx()
        val centerY = size.height / 2f

        drawLine(
            color = Color.White.copy(alpha = 0.24f),
            start = Offset(trackStart, centerY),
            end = Offset(trackEnd, centerY),
            strokeWidth = trackHeight,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White,
            start = Offset(trackStart, centerY),
            end = Offset(progressX, centerY),
            strokeWidth = trackHeight,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = Color.White,
            radius = thumbRadius,
            center = Offset(progressX, centerY),
        )
    }
}


@OptIn(ExperimentalMaterial3Api::class)
