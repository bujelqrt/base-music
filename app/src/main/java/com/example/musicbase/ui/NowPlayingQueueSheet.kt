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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpNextQueueBottomSheet(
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

private val SpotifyEmerald = Color(0xFF1DB954)
