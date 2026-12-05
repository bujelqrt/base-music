package com.example.musicbase.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import com.example.musicbase.R
import com.example.musicbase.data.Track
import com.example.musicbase.data.lyrics.LyricsParser
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class FloatingNavDestination(
    val labelRes: Int,
    val iconRes: Int,
)

private val DarkGlassSurfaceColor = Color(0xFF101218).copy(alpha = 0.74f)
private val DarkGlassShadowColor = Color.Black.copy(alpha = 0.42f)

@Composable
fun FloatingGlassCircleButton(
    backdrop: Backdrop,
    iconRes: Int,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    iconSize: Dp = 22.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { CircleShape },
                effects = {
                    vibrancy()
                    blur(22f.dp.toPx())
                    lens(16f.dp.toPx(), 16f.dp.toPx())
                },
                highlight = { Highlight.Default },
                shadow = { Shadow(radius = 20f.dp, color = DarkGlassShadowColor) },
                onDrawSurface = { drawRect(DarkGlassSurfaceColor) },
            )
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = if (isActive) MaterialTheme.colorScheme.primary else Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun FloatingLiquidGlassMiniPlayer(
    backdrop: Backdrop,
    track: Track,
    isPlaying: Boolean,
    isLiked: Boolean,
    positionMs: Long,
    durationMs: Long,
    collapseProgress: Float,
    onToggleLike: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onClick: () -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    modifier: Modifier = Modifier,
) {
    val safeP = collapseProgress.fastCoerceIn(0f, 1f)
    val progress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val pillShape = RoundedCornerShape(30.dp)
    val pillHeight = lerp(64.dp, 60.dp, safeP)
    val density = LocalDensity.current
    val dragUpThresholdPx = with(density) { 48.dp.toPx() }
    val artworkSize = lerp(44.dp, 40.dp, safeP)
    val playSize = lerp(40.dp, 36.dp, safeP)
    val actionSize = lerp(40.dp, 36.dp, safeP)
    val progressHorizontalPad = lerp(28.dp, 20.dp, safeP)
    val artistAlpha = (1f - safeP * 2.2f).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(pillHeight)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { pillShape },
                effects = {
                    vibrancy()
                    blur(22f.dp.toPx())
                    lens(16f.dp.toPx(), 16f.dp.toPx())
                },
                highlight = { Highlight.Default },
                shadow = { Shadow(radius = 22f.dp, color = DarkGlassShadowColor) },
                onDrawSurface = { drawRect(DarkGlassSurfaceColor) },
            )
            .clip(pillShape)
            .clickable(
                onClickLabel = stringResource(R.string.cd_mini_player),
                onClick = onClick,
            )
            .pointerInput(onClick, dragUpThresholdPx) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        totalDrag += dragAmount
                        change.consume()
                    },
                    onDragEnd = {
                        if (totalDrag < -dragUpThresholdPx) {
                            onClick()
                        }
                    },
                    onDragCancel = { },
                )
            },
    ) {
        // Sleek live progress bar tucked along the top edge of the glass pill
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = progressHorizontalPad)
                .height(2.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f)),
        ) {
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f)),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            with(sharedTransitionScope) {
                ArtworkImage(
                    uri = track.artworkUri,
                    contentDescription = track.title,
                    cornerRadius = 12.dp,
                    placeholderIconSize = 18.dp,
                    modifier = Modifier
                        .size(artworkSize)
                        .clip(RoundedCornerShape(12.dp))
                        .sharedElement(
                            sharedContentState = rememberSharedContentState(key = "track-artwork"),
                            animatedVisibilityScope = animatedVisibilityScope,
                        ),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            val displayTitle = remember(track.title, track.artist) {
                val (cleaned, _) = LyricsParser.cleanQueryMetadata(track.title, track.artist)
                cleaned.ifBlank { track.title }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (artistAlpha > 0.02f) {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB8BDC7).copy(alpha = artistAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = onToggleLike,
                modifier = Modifier.size(actionSize),
            ) {
                Icon(
                    painter = painterResource(
                        if (isLiked) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
                    ),
                    contentDescription = stringResource(
                        if (isLiked) R.string.cd_unlike_track else R.string.cd_like_track,
                    ),
                    tint = if (isLiked) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            Surface(
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier
                    .size(playSize)
                    .clickable(onClick = onTogglePlayPause),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(
                            if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                        ),
                        contentDescription = stringResource(
                            if (isPlaying) R.string.cd_pause else R.string.cd_play,
                        ),
                        tint = Color(0xFF0C0E13),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            IconButton(
                onClick = onSkipNext,
                modifier = Modifier.size(actionSize),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_skip_next),
                    contentDescription = stringResource(R.string.cd_next),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
fun MorphingLiquidGlassNavBar(
    backdrop: Backdrop,
    destinations: List<FloatingNavDestination>,
    selectedIndex: Int,
    collapseProgress: Float,
    onSelect: (Int) -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeP = collapseProgress.fastCoerceIn(0f, 1f)
    val tabsCount = destinations.size.coerceAtLeast(1)
    val safeSelected = selectedIndex.coerceIn(0, tabsCount - 1)
    val activeColor = Color.White
    val inactiveColor = Color(0xFFB4BAC6)

    val tabsBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop)
    val touchGlow = remember { LiquidTouchGlow() }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr

    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnExpand by rememberUpdatedState(onExpand)
    val latestCollapse by rememberUpdatedState(safeP)

    val tabPosAnim = remember { Animatable(safeSelected.toFloat()) }
    val pressAnim = remember { Animatable(0f) }
    val velocityAnim = remember { Animatable(0f) }
    var lastHapticTab by remember { mutableIntStateOf(safeSelected) }

    LaunchedEffect(safeSelected) {
        if (abs(tabPosAnim.targetValue - safeSelected.toFloat()) > 0.01f) {
            tabPosAnim.animateTo(
                targetValue = safeSelected.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 420f,
                ),
            )
        }
    }

    val navHeight = lerp(64.dp, 60.dp, safeP)
    val expandedContentAlpha = (1f - safeP * 2.1f).coerceIn(0f, 1f)
    val collapsedIconAlpha = ((safeP - 0.35f) / 0.45f).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier.height(navHeight),
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val containerWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val innerPadPx = with(density) { 4.dp.toPx() }
        val usableWidthPx = (containerWidthPx - innerPadPx * 2f).coerceAtLeast(1f)
        val tabWidthPx = usableWidthPx / tabsCount

        val barGestureModifier = Modifier.pointerInput(tabsCount, isLtr) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (latestCollapse > 0.5f) {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            latestOnExpand()
                            break
                        }
                    }
                    return@awaitEachGesture
                }

                val widthPx = size.width.toFloat().coerceAtLeast(1f)
                val slotPx = widthPx / tabsCount
                val rawDownX = if (isLtr) down.position.x else widthPx - down.position.x
                val tappedIndex = (rawDownX / slotPx).toInt().coerceIn(0, tabsCount - 1)

                var isDragging = false
                var movedTotal = 0f
                var lastX = rawDownX
                var lastTimeMs = System.currentTimeMillis()
                val slop = viewConfiguration.touchSlop

                scope.launch {
                    pressAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 750f),
                    )
                }

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val curX = if (isLtr) change.position.x else widthPx - change.position.x

                    if (!change.pressed) {
                        val finalIndex = if (!isDragging) {
                            tappedIndex
                        } else {
                            tabPosAnim.value.roundToInt().coerceIn(0, tabsCount - 1)
                        }
                        if (!isDragging) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestOnSelect(finalIndex)
                        scope.launch {
                            launch {
                                tabPosAnim.animateTo(
                                    targetValue = finalIndex.toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = 0.76f,
                                        stiffness = 420f,
                                    ),
                                )
                            }
                            launch {
                                velocityAnim.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                                )
                            }
                            launch {
                                pressAnim.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = 520f,
                                    ),
                                )
                            }
                        }
                        break
                    }

                    val dx = curX - lastX
                    lastX = curX
                    movedTotal += abs(dx)

                    if (!isDragging && movedTotal > slop) {
                        isDragging = true
                        lastHapticTab = tabPosAnim.value.roundToInt().coerceIn(0, tabsCount - 1)
                    }

                    if (isDragging) {
                        change.consume()
                        val now = System.currentTimeMillis()
                        val dtMs = (now - lastTimeMs).coerceAtLeast(8L)
                        lastTimeMs = now

                        val fingerPos = ((curX / slotPx) - 0.5f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                        val instantVel = ((dx / slotPx) / (dtMs / 1000f)).fastCoerceIn(-10f, 10f)

                        scope.launch {
                            tabPosAnim.snapTo(fingerPos)
                            velocityAnim.snapTo(velocityAnim.value * 0.65f + instantVel * 0.35f)
                        }

                        val hovered = fingerPos.roundToInt().coerceIn(0, tabsCount - 1)
                        if (hovered != lastHapticTab) {
                            lastHapticTab = hovered
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
            }
        }

        // Outer Liquid Glass capsule (physically shrinks from full-width bar to 60.dp circle)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { CircleShape },
                    effects = {
                        vibrancy()
                        blur(22f.dp.toPx())
                        lens(20f.dp.toPx(), 20f.dp.toPx())
                    },
                    highlight = { Highlight.Default },
                    shadow = { Shadow(radius = 22f.dp, color = DarkGlassShadowColor) },
                    layerBlock = {
                        val p = pressAnim.value * expandedContentAlpha
                        val s = lerp(1f, 1.018f, p)
                        scaleX = s
                        scaleY = s
                    },
                    onDrawSurface = { drawRect(DarkGlassSurfaceColor) },
                )
                .then(
                    touchGlow.modifier(
                        progress = { pressAnim.value * expandedContentAlpha },
                        centerXFraction = { (tabPosAnim.value + 0.5f) / tabsCount },
                    ),
                )
                .then(barGestureModifier),
        ) {
            // Expanded 3-tab content (fades smoothly out while collapsing into circle)
            if (expandedContentAlpha > 0.01f) {
                val activeRounded = tabPosAnim.value.roundToInt().coerceIn(0, tabsCount - 1)

                // Visible base tab labels & icons
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                        .graphicsLayer {
                            alpha = expandedContentAlpha
                            val scale = lerp(0.88f, 1f, expandedContentAlpha)
                            scaleX = scale
                            scaleY = scale
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    destinations.forEachIndexed { index, dest ->
                        LiquidNavTabVisual(
                            destination = dest,
                            tint = if (index == activeRounded) activeColor else inactiveColor,
                            isSelected = index == activeRounded,
                        )
                    }
                }

                // Lightweight offscreen bright tab layer (no duplicate blur pass, zero touch interception!)
                Row(
                    modifier = Modifier
                        .clearAndSetSemantics {}
                        .alpha(0f)
                        .layerBackdrop(tabsBackdrop)
                        .fillMaxSize()
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    destinations.forEach { dest ->
                        LiquidNavTabVisual(
                            destination = dest,
                            tint = activeColor,
                            isSelected = true,
                        )
                    }
                }

                // Smooth draggable chromatic-aberration liquid glass droplet
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            alpha = expandedContentAlpha
                            translationX = if (isLtr) {
                                tabPosAnim.value * tabWidthPx
                            } else {
                                usableWidthPx - (tabPosAnim.value + 1f) * tabWidthPx
                            }
                        }
                        .drawBackdrop(
                            backdrop = combinedBackdrop,
                            shape = { CircleShape },
                            effects = {
                                val p = pressAnim.value
                                lens(
                                    refractionHeight = (8f + 6f * p).dp.toPx(),
                                    refractionAmount = (10f + 8f * p).dp.toPx(),
                                    chromaticAberration = true,
                                )
                            },
                            highlight = {
                                val p = pressAnim.value
                                Highlight.Default.copy(alpha = lerp(0.55f, 1f, p))
                            },
                            shadow = {
                                val p = pressAnim.value
                                Shadow(radius = 12f.dp, alpha = p * 0.65f)
                            },
                            innerShadow = {
                                val p = pressAnim.value
                                InnerShadow(
                                    radius = 8f.dp * p,
                                    alpha = p * 0.8f,
                                )
                            },
                            layerBlock = {
                                val p = pressAnim.value
                                val vel = (velocityAnim.value / 14f).fastCoerceIn(-0.18f, 0.18f)
                                val baseScale = lerp(1f, 1.14f, p)
                                scaleX = baseScale * (1f + abs(vel) * 0.55f)
                                scaleY = baseScale * (1f - abs(vel) * 0.25f)
                            },
                            onDrawSurface = {
                                val p = pressAnim.value
                                drawRect(
                                    Color.White.copy(alpha = lerp(0.15f, 0.06f, p)),
                                )
                            },
                        )
                        .height(56.dp)
                        .fillMaxWidth(1f / tabsCount),
                )
            }

            // Collapsed single active-tab icon centered inside the 60.dp Liquid Glass circle
            if (collapsedIconAlpha > 0.01f) {
                val activeDest = destinations[safeSelected]
                Icon(
                    painter = painterResource(activeDest.iconRes),
                    contentDescription = stringResource(activeDest.labelRes),
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(24.dp)
                        .graphicsLayer {
                            alpha = collapsedIconAlpha
                            val scale = lerp(0.72f, 1f, collapsedIconAlpha)
                            scaleX = scale
                            scaleY = scale
                        },
                )
            }
        }
    }
}

@Composable
private fun RowScope.LiquidNavTabVisual(
    destination: FloatingNavDestination,
    tint: Color,
    isSelected: Boolean,
) {
    val label = stringResource(destination.labelRes)
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(destination.iconRes),
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
