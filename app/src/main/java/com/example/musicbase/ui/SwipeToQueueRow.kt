package com.example.musicbase.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicbase.R
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val SwipeQueueIdleBg = Color(0xFF13422D)
private val SwipeQueueArmedBg = Color(0xFF1DB954)

/**
 * Spotify-style swipe-right-to-queue wrapper for song list rows.
 * Swiping right past the threshold gives tactile feedback, reveals the emerald queue action,
 * triggers [onAddToQueue] on release, and springs smoothly back to rest.
 */
@Composable
fun SwipeToQueueRow(
    onAddToQueue: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    contentBackground: Color = MaterialTheme.colorScheme.background,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnAddToQueue by rememberUpdatedState(onAddToQueue)

    val triggerThresholdPx = remember(density) { with(density) { 68.dp.toPx() } }
    val maxDragPx = remember(density) { with(density) { 108.dp.toPx() } }
    val offsetX = remember { Animatable(0f) }

    val currentOffset = offsetX.value
    val isSwiping = currentOffset > 0.5f
    val isArmed = currentOffset >= triggerThresholdPx
    val progress = (currentOffset / triggerThresholdPx).coerceIn(0f, 1f)

    val actionBg by animateColorAsState(
        targetValue = if (isArmed) SwipeQueueArmedBg else SwipeQueueIdleBg,
        animationSpec = tween(140),
        label = "swipe_queue_bg",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isArmed) 1.14f else 0.88f + progress * 0.14f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f),
        label = "swipe_queue_scale",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .pointerInput(triggerThresholdPx, maxDragPx) {
                var rawDrag = 0f
                var latestVisualOffset = 0f
                var hapticFired = false
                detectHorizontalDragGestures(
                    onDragStart = {
                        rawDrag = offsetX.value
                        latestVisualOffset = offsetX.value
                        hapticFired = latestVisualOffset >= triggerThresholdPx
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        rawDrag = (rawDrag + dragAmount).coerceAtLeast(0f)
                        val visualOffset = if (rawDrag <= triggerThresholdPx) {
                            rawDrag
                        } else {
                            (triggerThresholdPx + (rawDrag - triggerThresholdPx) * 0.34f)
                                .coerceAtMost(maxDragPx)
                        }
                        latestVisualOffset = visualOffset
                        if (visualOffset >= triggerThresholdPx && !hapticFired) {
                            hapticFired = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        } else if (visualOffset < triggerThresholdPx * 0.82f && hapticFired) {
                            hapticFired = false
                        }
                        scope.launch {
                            offsetX.snapTo(visualOffset)
                        }
                    },
                    onDragEnd = {
                        val shouldTrigger = latestVisualOffset >= triggerThresholdPx
                        rawDrag = 0f
                        latestVisualOffset = 0f
                        if (shouldTrigger) {
                            latestOnAddToQueue()
                        }
                        scope.launch {
                            offsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = 0.74f,
                                    stiffness = 460f,
                                ),
                            )
                        }
                    },
                    onDragCancel = {
                        rawDrag = 0f
                        latestVisualOffset = 0f
                        scope.launch {
                            offsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = 0.74f,
                                    stiffness = 460f,
                                ),
                            )
                        }
                    },
                )
            },
    ) {
        if (isSwiping) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(actionBg)
                    .padding(start = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.scale(iconScale),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_queue_music),
                        contentDescription = stringResource(R.string.swipe_add_to_queue),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                    if (progress >= 0.45f) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.swipe_queue_short),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(currentOffset.roundToInt(), 0) }
                .then(
                    if (isSwiping) {
                        Modifier
                            .clip(shape)
                            .background(contentBackground)
                    } else {
                        Modifier
                    },
                ),
        ) {
            content()
        }
    }
}
