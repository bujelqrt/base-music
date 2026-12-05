package com.example.musicbase.ui

import android.content.Intent
import android.media.audiofx.AudioEffect
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.musicbase.R
import com.example.musicbase.data.library.SavedTrack
import com.example.musicbase.data.stats.ListeningStatsLogic
import com.example.musicbase.data.stats.VinylBadgeId
import com.example.musicbase.data.stats.VinylMilestoneLogic
import com.example.musicbase.data.stats.VinylMilestoneSummary
import com.example.musicbase.data.stats.VinylTier
import com.example.musicbase.player.AudioSessionRegistry
import com.example.musicbase.player.EqualizerUiState
import com.example.musicbase.player.PlayerUiState
import com.example.musicbase.player.QueueEntry
import com.example.musicbase.player.formatDuration
import java.util.Locale

private enum class KamuSubView {
    ROOT,
    VINYL,
    HISTORY,
    STATS,
    ABOUT,
}

@Composable
fun KamuTabContent(
    uiState: PlayerUiState,
    ambientColor: Color,
    baseBackgroundColor: Color,
    bottomContentPadding: Dp,
    onPlaySavedTrack: (SavedTrack) -> Unit,
    onAddToQueue: (QueueEntry) -> Unit,
    onClearHistory: () -> Unit,
    onClearStats: () -> Unit,
    onRefreshEqualizer: () -> Unit,
    onSetEqualizerEnabled: (Boolean) -> Unit,
    onSetEqualizerBandLevel: (Int, Int) -> Unit,
    onApplyEqualizerPreset: (Int) -> Unit,
    onSetSleepTimerMinutes: (Int) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var activeSubView by rememberSaveable { mutableStateOf(KamuSubView.ROOT) }
    var showEqualizerDialog by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerDialog by rememberSaveable { mutableStateOf(false) }

    val vinylSummary = remember(uiState.listeningStats) {
        VinylMilestoneLogic.evaluate(uiState.listeningStats)
    }
    val vinylCenterArtworkUri = remember(uiState.currentTrack?.artworkUri, uiState.recentTracks) {
        uiState.currentTrack?.artworkUri
            ?: uiState.recentTracks.firstOrNull()?.thumbnailUrl?.let(Uri::parse)
    }

    if (showEqualizerDialog) {
        LaunchedEffect(Unit) { onRefreshEqualizer() }
        EqualizerDialog(
            state = uiState.equalizerState,
            onToggleEnabled = onSetEqualizerEnabled,
            onBandLevelChange = onSetEqualizerBandLevel,
            onSelectPreset = onApplyEqualizerPreset,
            onDismiss = { showEqualizerDialog = false },
        )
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

    val topGlow = lerpColor(ambientColor, baseBackgroundColor, 0.48f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to topGlow,
                        0.32f to baseBackgroundColor,
                        1.0f to baseBackgroundColor,
                    ),
                ),
            ),
    ) {
        // Halaman turunan (Vinyl, Riwayat, Statistik, Tentang) masuk/keluar bergeser,
        // bukan berganti seketika seperti sebelumnya.
        AnimatedContent(
            targetState = activeSubView,
            transitionSpec = {
                if (targetState != KamuSubView.ROOT) {
                    (slideInHorizontally(tween(280)) { full -> full } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220)) { full -> -full / 6 } + fadeOut(tween(160)))
                } else {
                    (slideInHorizontally(tween(260)) { full -> -full / 6 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(260)) { full -> full } + fadeOut(tween(160)))
                }
            },
            label = "kamu_subview_transition",
            modifier = Modifier.fillMaxSize(),
        ) { subView ->
        when (subView) {
            KamuSubView.VINYL -> KamuVinylCollectionView(
                summary = vinylSummary,
                totalListenMs = uiState.listeningStats.totalListenMs,
                artworkUri = vinylCenterArtworkUri,
                isPlaying = uiState.isPlaying,
                bottomContentPadding = bottomContentPadding,
                onBack = { activeSubView = KamuSubView.ROOT },
            )

            KamuSubView.HISTORY -> KamuHistoryView(
                recentTracks = uiState.recentTracks,
                bottomContentPadding = bottomContentPadding,
                onBack = { activeSubView = KamuSubView.ROOT },
                onPlayTrack = onPlaySavedTrack,
                onAddToQueue = onAddToQueue,
                onClearHistory = onClearHistory,
            )

            KamuSubView.STATS -> KamuStatsView(
                uiState = uiState,
                bottomContentPadding = bottomContentPadding,
                onBack = { activeSubView = KamuSubView.ROOT },
                onPlayTrack = onPlaySavedTrack,
                onAddToQueue = onAddToQueue,
                onResetStats = onClearStats,
            )

            KamuSubView.ABOUT -> KamuAboutView(
                bottomContentPadding = bottomContentPadding,
                onBack = { activeSubView = KamuSubView.ROOT },
            )

            KamuSubView.ROOT -> {
                val stats = uiState.listeningStats

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = bottomContentPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "kamu_header") {
                        Text(
                            text = stringResource(R.string.nav_you),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                        )
                    }

                    // Ultra-minimal living Vinyl Hero Card (unified dark frosted glass)
                    item(key = "kamu_vinyl_hero") {
                        VinylMilestoneHeroCard(
                            summary = vinylSummary,
                            artworkUri = vinylCenterArtworkUri,
                            isPlaying = uiState.isPlaying,
                            onClick = { activeSubView = KamuSubView.VINYL },
                        )
                    }

                    // Group 1: Riwayat & Statistik
                    item(key = "kamu_group_activity") {
                        KamuGlassCard {
                            KamuMenuRow(
                                iconRes = R.drawable.ic_history,
                                title = stringResource(R.string.you_menu_history),
                                badgeText = uiState.recentTracks.size.takeIf { it > 0 }?.toString(),
                                onClick = { activeSubView = KamuSubView.HISTORY },
                            )
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.08f),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            KamuMenuRow(
                                iconRes = R.drawable.ic_bar_chart,
                                title = stringResource(R.string.you_menu_stats),
                                badgeText = null,
                                onClick = { activeSubView = KamuSubView.STATS },
                            )
                        }
                    }

                    // Group 2: Audio Tools (Real Equalizer + Real Sleep Timer)
                    item(key = "kamu_group_audio") {
                        val timerBadge = uiState.sleepTimerRemainingMs?.let { formatDuration(it) }
                        val eqBadge = if (uiState.equalizerState.isEnabled) {
                            stringResource(R.string.you_eq_active)
                        } else {
                            null
                        }
                        KamuGlassCard {
                            KamuMenuRow(
                                iconRes = R.drawable.ic_equalizer,
                                title = stringResource(R.string.you_menu_equalizer),
                                badgeText = eqBadge,
                                onClick = { showEqualizerDialog = true },
                            )
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.08f),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            KamuMenuRow(
                                iconRes = R.drawable.ic_timer,
                                title = stringResource(R.string.you_menu_sleep_timer),
                                badgeText = timerBadge,
                                onClick = { showSleepTimerDialog = true },
                            )
                        }
                    }

                    // Group 3: Pengaturan & Tentang
                    item(key = "kamu_group_app") {
                        KamuGlassCard {
                            KamuMenuRow(
                                iconRes = R.drawable.ic_settings,
                                title = stringResource(R.string.screen_settings),
                                badgeText = null,
                                onClick = onOpenSettings,
                            )
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.08f),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            KamuMenuRow(
                                iconRes = R.drawable.ic_info,
                                title = stringResource(R.string.you_menu_about),
                                badgeText = null,
                                onClick = { activeSubView = KamuSubView.ABOUT },
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun vinylTierColors(tier: VinylTier): Pair<Color, Color> = when (tier) {
    VinylTier.CLASSIC -> Color(0xFFE0A458) to Color(0xFF8C5A2B)
    VinylTier.BRONZE -> Color(0xFFD88B57) to Color(0xFF8E4B22)
    VinylTier.SILVER -> Color(0xFFD7E1EC) to Color(0xFF7D8FA6)
    VinylTier.GOLD -> Color(0xFFF6CF6B) to Color(0xFFB57C1A)
    VinylTier.PLATINUM -> Color(0xFFC2E4FF) to Color(0xFFA78BFA)
}

@Composable
private fun vinylTierLabel(tier: VinylTier): String = when (tier) {
    VinylTier.CLASSIC -> stringResource(R.string.vinyl_tier_classic)
    VinylTier.BRONZE -> stringResource(R.string.vinyl_tier_bronze)
    VinylTier.SILVER -> stringResource(R.string.vinyl_tier_silver)
    VinylTier.GOLD -> stringResource(R.string.vinyl_tier_gold)
    VinylTier.PLATINUM -> stringResource(R.string.vinyl_tier_platinum)
}

@Composable
private fun vinylBadgeLabel(id: VinylBadgeId): String = when (id) {
    VinylBadgeId.FIRST_SPIN -> stringResource(R.string.vinyl_badge_first_spin)
    VinylBadgeId.TEN_TRACKS -> stringResource(R.string.vinyl_badge_ten_tracks)
    VinylBadgeId.FIVE_ARTISTS -> stringResource(R.string.vinyl_badge_five_artists)
    VinylBadgeId.ONE_HOUR -> stringResource(R.string.vinyl_badge_one_hour)
    VinylBadgeId.NIGHT_OWL -> stringResource(R.string.vinyl_badge_night_owl)
    VinylBadgeId.REPLAY_FAN -> stringResource(R.string.vinyl_badge_replay_fan)
}

@Composable
private fun vinylBadgeDesc(id: VinylBadgeId): String = when (id) {
    VinylBadgeId.FIRST_SPIN -> stringResource(R.string.vinyl_badge_first_spin_desc)
    VinylBadgeId.TEN_TRACKS -> stringResource(R.string.vinyl_badge_ten_tracks_desc)
    VinylBadgeId.FIVE_ARTISTS -> stringResource(R.string.vinyl_badge_five_artists_desc)
    VinylBadgeId.ONE_HOUR -> stringResource(R.string.vinyl_badge_one_hour_desc)
    VinylBadgeId.NIGHT_OWL -> stringResource(R.string.vinyl_badge_night_owl_desc)
    VinylBadgeId.REPLAY_FAN -> stringResource(R.string.vinyl_badge_replay_fan_desc)
}

@Composable
private fun AnimatedVinylDisc(
    tier: VinylTier,
    artworkUri: Uri?,
    isPlaying: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val (accentLight, accentDark) = vinylTierColors(tier)
    val infinite = rememberInfiniteTransition(label = "vinyl_living_anim")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isPlaying) 4_200 else 14_000,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "vinyl_spin",
    )
    val auraPulse by infinite.animateFloat(
        initialValue = 0.16f,
        targetValue = if (isPlaying) 0.42f else 0.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isPlaying) 1_600 else 2_600,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "vinyl_aura_pulse",
    )

    val labelSize = size * 0.37f
    val spindleSize = (size * 0.10f).coerceAtLeast(6.dp)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        // Outer vinyl body, concentric grooves, breathing halo & rotating specular light glare
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            val discRadius = minOf(this.size.width, this.size.height) * 0.46f

            val haloRadius = discRadius * 1.18f
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to accentLight.copy(alpha = auraPulse),
                        0.68f to accentDark.copy(alpha = auraPulse * 0.35f),
                        1.0f to Color.Transparent,
                    ),
                    center = center,
                    radius = haloRadius,
                ),
                radius = haloRadius,
                center = center,
            )

            rotate(degrees = spinAngle, pivot = center) {
                drawCircle(
                    color = Color(0xFF0E1016),
                    radius = discRadius,
                    center = center,
                )

                // Soft twin specular light bands catching the spinning grooves
                drawCircle(
                    brush = Brush.sweepGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.10f to Color.White.copy(alpha = 0.18f),
                            0.20f to Color.Transparent,
                            0.50f to Color.Transparent,
                            0.60f to accentLight.copy(alpha = 0.20f),
                            0.70f to Color.Transparent,
                            1.0f to Color.Transparent,
                        ),
                        center = center,
                    ),
                    radius = discRadius,
                    center = center,
                )

                // Realistic subtle concentric vinyl grooves
                val grooveStroke = 0.8.dp.toPx()
                listOf(0.88f, 0.77f, 0.66f, 0.55f).forEachIndexed { idx, frac ->
                    drawCircle(
                        color = Color.White.copy(alpha = if (idx % 2 == 0) 0.12f else 0.06f),
                        radius = discRadius * frac,
                        center = center,
                        style = Stroke(width = grooveStroke),
                    )
                }

                // Crisp metallic rim
                drawCircle(
                    color = accentLight.copy(alpha = 0.42f),
                    radius = discRadius - 0.7.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.1.dp.toPx()),
                )
            }
        }

        // Rotating center record label (uses live album artwork when available, metallic gradient otherwise)
        Box(
            modifier = Modifier
                .size(labelSize)
                .graphicsLayer { rotationZ = spinAngle }
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(colors = listOf(accentLight, accentDark)),
                )
                .border(1.2.dp, accentLight.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (artworkUri != null) {
                ArtworkImage(
                    uri = artworkUri,
                    contentDescription = null,
                    cornerRadius = labelSize / 2,
                    placeholderIconSize = 14.dp,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Center spindle pinhole
            Box(
                modifier = Modifier
                    .size(spindleSize)
                    .clip(CircleShape)
                    .background(Color(0xFF0C0E13))
                    .border(0.8.dp, Color.White.copy(alpha = 0.55f), CircleShape),
            )
        }
    }
}

@Composable
private fun VinylMilestoneHeroCard(
    summary: VinylMilestoneSummary,
    artworkUri: Uri?,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val (accentLight, accentDark) = vinylTierColors(summary.currentTier)
    val animatedProgress by animateFloatAsState(
        targetValue = summary.progressFraction,
        animationSpec = tween(550),
        label = "vinyl_progress",
    )
    val nextTierShort = summary.nextTier?.let { vinylTierLabel(it).removePrefix("Piringan ") }
    val subtitleText = if (nextTierShort != null && summary.nextTier != null) {
        "${summary.totalPlays} / ${summary.nextTier.minPlays} lagu menuju $nextTierShort"
    } else {
        stringResource(R.string.vinyl_max_tier)
    }

    KamuGlassCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVinylDisc(
                tier = summary.currentTier,
                artworkUri = artworkUri,
                isPlaying = isPlaying,
                size = 64.dp,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = vinylTierLabel(summary.currentTier),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitleText,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceIn(0.04f, 1f))
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(accentDark, accentLight),
                                ),
                            ),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.42f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun KamuVinylCollectionView(
    summary: VinylMilestoneSummary,
    totalListenMs: Long,
    artworkUri: Uri?,
    isPlaying: Boolean,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
) {
    val (accentLight, accentDark) = vinylTierColors(summary.currentTier)
    val animatedProgress by animateFloatAsState(
        targetValue = summary.progressFraction,
        animationSpec = tween(550),
        label = "vinyl_page_progress",
    )
    val nextTierName = summary.nextTier?.let { vinylTierLabel(it) }

    Column(modifier = Modifier.fillMaxSize()) {
        KamuSubHeader(
            title = stringResource(R.string.vinyl_collection_title),
            actionLabel = null,
            onBack = onBack,
            onAction = null,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomContentPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Hero centerpiece spinning vinyl
            item(key = "vp_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedVinylDisc(
                        tier = summary.currentTier,
                        artworkUri = artworkUri,
                        isPlaying = isPlaying,
                        size = 148.dp,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = vinylTierLabel(summary.currentTier),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (nextTierName != null && summary.nextTier != null) {
                            "${summary.totalPlays} / ${summary.nextTier.minPlays} lagu menuju $nextTierName \u2022 ${ListeningStatsLogic.formatDurationSummary(totalListenMs)}"
                        } else {
                            "${summary.totalPlays} lagu \u2022 ${ListeningStatsLogic.formatDurationSummary(totalListenMs)}"
                        },
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.62f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress.coerceIn(0.04f, 1f))
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(accentDark, accentLight))),
                        )
                    }
                }
            }

            // 5 equal-width unclipped tiers inside one sleek glass card
            item(key = "vp_tiers") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.vinyl_tiers_section),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    KamuGlassCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            VinylTier.entries.forEach { tier ->
                                val unlocked = summary.totalPlays >= tier.minPlays
                                val isCurrent = tier == summary.currentTier
                                val (tLight, _) = vinylTierColors(tier)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isCurrent) tLight.copy(alpha = 0.16f) else Color.Transparent,
                                        )
                                        .padding(vertical = 8.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (unlocked) tLight else Color.White.copy(alpha = 0.18f),
                                            ),
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = vinylTierLabel(tier).removePrefix("Piringan "),
                                        fontSize = 11.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        color = if (unlocked) Color.White else Color.White.copy(alpha = 0.40f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${tier.minPlays}+",
                                        fontSize = 10.sp,
                                        color = Color.White.copy(alpha = if (unlocked) 0.62f else 0.30f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Editorial borderless list of all 6 badges inside one unified glass card
            item(key = "vp_badges") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${stringResource(R.string.vinyl_badges_section)} (${summary.unlockedCount}/${summary.badges.size})",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    KamuGlassCard {
                        summary.badges.forEachIndexed { idx, badge ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (badge.unlocked) accentLight else Color.White.copy(alpha = 0.18f),
                                        ),
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = vinylBadgeLabel(badge.id),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (badge.unlocked) Color.White else Color.White.copy(alpha = 0.48f),
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = vinylBadgeDesc(badge.id),
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = if (badge.unlocked) 0.62f else 0.36f),
                                    )
                                }
                                if (badge.unlocked) {
                                    Text(
                                        text = "\u2713",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accentLight,
                                    )
                                }
                            }
                            if (idx < summary.badges.lastIndex) {
                                HorizontalDivider(
                                    color = Color.White.copy(alpha = 0.08f),
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KamuGlassCard(
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(
                width = 0.8.dp,
                color = Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(22.dp),
            ),
    ) {
        content()
    }
}

@Composable
private fun SummaryMetricColumn(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.56f),
            maxLines = 1,
        )
    }
}

@Composable
private fun KamuMenuRow(
    iconRes: Int,
    title: String,
    badgeText: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
        if (!badgeText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.20f))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = badgeText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.42f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun KamuSubHeader(
    title: String,
    actionLabel: String?,
    onBack: () -> Unit,
    onAction: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.cd_navigate_back),
                tint = Color.White,
            )
        }
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun KamuHistoryView(
    recentTracks: List<SavedTrack>,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayTrack: (SavedTrack) -> Unit,
    onAddToQueue: (QueueEntry) -> Unit,
    onClearHistory: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        KamuSubHeader(
            title = stringResource(R.string.you_menu_history),
            actionLabel = if (recentTracks.isNotEmpty()) stringResource(R.string.you_clear_history) else null,
            onBack = onBack,
            onAction = if (recentTracks.isNotEmpty()) onClearHistory else null,
        )

        if (recentTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.you_history_empty),
                    color = Color.White.copy(alpha = 0.56f),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomContentPadding),
            ) {
                items(items = recentTracks, key = { "hist_${it.videoId}" }) { track ->
                    SwipeToQueueRow(
                        onAddToQueue = {
                            onAddToQueue(
                                QueueEntry(
                                    videoId = track.videoId,
                                    title = track.title,
                                    artist = track.artist,
                                    durationSec = track.durationSec,
                                    thumbnailUrl = track.thumbnailUrl,
                                ),
                            )
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlayTrack(track) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtworkImage(
                                uri = Uri.parse(track.thumbnailUrl),
                                contentDescription = track.title,
                                cornerRadius = 8.dp,
                                placeholderIconSize = 22.dp,
                                modifier = Modifier.size(50.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = track.artist,
                                    fontSize = 13.sp,
                                    color = Color.White.copy(alpha = 0.60f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KamuStatsView(
    uiState: PlayerUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayTrack: (SavedTrack) -> Unit,
    onAddToQueue: (QueueEntry) -> Unit,
    onResetStats: () -> Unit,
) {
    val stats = uiState.listeningStats
    val topTracks = remember(stats) { ListeningStatsLogic.topTracks(stats, limit = 10) }
    val topArtists = remember(stats) { ListeningStatsLogic.topArtists(stats, limit = 8) }

    Column(modifier = Modifier.fillMaxSize()) {
        KamuSubHeader(
            title = stringResource(R.string.you_menu_stats),
            actionLabel = if (stats.totalPlays > 0) stringResource(R.string.you_stats_reset) else null,
            onBack = onBack,
            onAction = if (stats.totalPlays > 0) onResetStats else null,
        )

        if (stats.totalPlays == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.you_stats_empty),
                    color = Color.White.copy(alpha = 0.56f),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = bottomContentPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "stats_totals") {
                    KamuGlassCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp, horizontal = 12.dp),
                        ) {
                            SummaryMetricColumn(
                                value = stats.totalPlays.toString(),
                                label = stringResource(R.string.you_summary_plays),
                                modifier = Modifier.weight(1f),
                            )
                            SummaryMetricColumn(
                                value = ListeningStatsLogic.formatDurationSummary(stats.totalListenMs),
                                label = stringResource(R.string.you_summary_time),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                if (topArtists.isNotEmpty()) {
                    item(key = "top_artists_header") {
                        Text(
                            text = stringResource(R.string.you_stats_top_artists),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    item(key = "top_artists_row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(items = topArtists, key = { "artist_${it.artist}" }) { artist ->
                                Column(
                                    modifier = Modifier.width(86.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    ArtworkImage(
                                        uri = Uri.parse(artist.thumbnailUrl),
                                        contentDescription = artist.artist,
                                        cornerRadius = 40.dp,
                                        placeholderIconSize = 24.dp,
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(CircleShape),
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = artist.artist,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = "${artist.playCount}x",
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.56f),
                                    )
                                }
                            }
                        }
                    }
                }

                if (topTracks.isNotEmpty()) {
                    item(key = "top_tracks_header") {
                        Text(
                            text = stringResource(R.string.you_stats_top_tracks),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    itemsIndexed(items = topTracks, key = { _, t -> "stat_${t.videoId}" }) { idx, track ->
                        SwipeToQueueRow(
                            onAddToQueue = {
                                onAddToQueue(
                                    QueueEntry(
                                        videoId = track.videoId,
                                        title = track.title,
                                        artist = track.artist,
                                        durationSec = 0L,
                                        thumbnailUrl = track.thumbnailUrl,
                                    ),
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentBackground = Color(0xFF161922),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .clickable {
                                        onPlayTrack(
                                            SavedTrack(
                                                videoId = track.videoId,
                                                title = track.title,
                                                artist = track.artist,
                                                durationSec = 0L,
                                                thumbnailUrl = track.thumbnailUrl,
                                                addedAtMs = track.lastPlayedAtMs,
                                            ),
                                        )
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.52f),
                                    modifier = Modifier.width(24.dp),
                                )
                                ArtworkImage(
                                    uri = Uri.parse(track.thumbnailUrl),
                                    contentDescription = track.title,
                                    cornerRadius = 8.dp,
                                    placeholderIconSize = 20.dp,
                                    modifier = Modifier.size(46.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = track.artist,
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.58f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = "${track.playCount}x",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EqualizerDialog(
    state: EqualizerUiState,
    onToggleEnabled: (Boolean) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF151820))
                .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                .padding(20.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.you_menu_equalizer),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                if (state.isAvailable) {
                    Switch(
                        checked = state.isEnabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!state.isAvailable) {
                Text(
                    text = stringResource(R.string.you_eq_unavailable),
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.68f),
                    lineHeight = 20.sp,
                )
            } else {
                if (state.presets.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.you_eq_presets),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.62f),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(state.presets) { idx, presetName ->
                            val selected = state.selectedPresetIndex == idx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.09f),
                                    )
                                    .clickable { onSelectPreset(idx) }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = presetName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (selected) Color(0xFF0C0E13) else Color.White,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                state.bands.forEach { band ->
                    val freqLabel = if (band.centerFreqHz >= 1000) {
                        val khz = band.centerFreqHz / 1000.0
                        if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", khz)
                    } else {
                        "${band.centerFreqHz} Hz"
                    }
                    val dbText = String.format(Locale.US, "%+.1f dB", band.levelMb / 100.0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = freqLabel,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.width(58.dp),
                        )
                        Slider(
                            value = band.levelMb.toFloat(),
                            onValueChange = { value -> onBandLevelChange(band.index, value.toInt()) },
                            valueRange = state.minLevelMb.toFloat()..state.maxLevelMb.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = dbText,
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.72f),
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(54.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            val context = LocalContext.current
            val systemEqIntent = remember {
                Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                    putExtra(AudioEffect.EXTRA_AUDIO_SESSION, AudioSessionRegistry.currentSessionId())
                    putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                    putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                }
            }
            val hasSystemEq = remember(systemEqIntent) {
                systemEqIntent.resolveActivity(context.packageManager) != null
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasSystemEq) {
                    TextButton(
                        onClick = {
                            try {
                                systemEqIntent.putExtra(
                                    AudioEffect.EXTRA_AUDIO_SESSION,
                                    AudioSessionRegistry.currentSessionId(),
                                )
                                context.startActivity(systemEqIntent)
                            } catch (_: Exception) {
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.you_eq_open_system),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.action_close),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
fun SleepTimerDialog(
    remainingMs: Long?,
    onSelectMinutes: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val presets = listOf(15, 30, 45, 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF151820),
        titleContentColor = Color.White,
        textContentColor = Color.White.copy(alpha = 0.78f),
        title = {
            Text(
                text = stringResource(R.string.you_menu_sleep_timer),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.you_sleep_timer_desc),
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.68f),
                )
                Spacer(modifier = Modifier.height(4.dp))
                presets.forEach { mins ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable { onSelectMinutes(mins) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$mins menit",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                    }
                }
                if (remainingMs != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x33FF5252))
                            .clickable { onSelectMinutes(0) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${stringResource(R.string.you_sleep_timer_off)} (${formatDuration(remainingMs)})",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFF8A80),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_close), color = Color.White)
            }
        },
    )
}

private const val ABOUT_TELEGRAM_URL = "https://t.me/paikynie"
private const val ABOUT_INSTAGRAM_URL = "https://www.instagram.com/buzzleqrt"
private const val ABOUT_QRIS_IMAGE_URL = "https://cdn.zass.in/nAwmTnooLP.png"

@Composable
private fun KamuAboutView(
    bottomContentPadding: Dp,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var showFullQris by rememberSaveable { mutableStateOf(false) }

    val versionLabel = remember(context) {
        val rawVersion = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        } catch (_: Exception) {
            null
        }
        if (!rawVersion.isNullOrBlank()) "Versi $rawVersion" else "Versi 0.1.0"
    }
    val qrisUri = remember { Uri.parse(ABOUT_QRIS_IMAGE_URL) }

    fun openExternalUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    if (showFullQris) {
        Dialog(
            onDismissRequest = { showFullQris = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF13161E))
                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
                    .padding(16.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ArtworkImage(
                    uri = qrisUri,
                    contentDescription = stringResource(R.string.cd_qris_donate),
                    cornerRadius = 16.dp,
                    placeholderIconSize = 40.dp,
                    contentScale = ContentScale.Fit,
                    maxDimensionPx = 1024,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(12f / 17f),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.about_qris_tap_hint),
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.62f),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = { showFullQris = false }) {
                    Text(
                        text = stringResource(R.string.action_close),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        KamuSubHeader(
            title = stringResource(R.string.you_menu_about),
            actionLabel = null,
            onBack = onBack,
            onAction = null,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomContentPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // App Identity Hero (Logo + Name + Version + Description)
            item(key = "about_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.White)
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = stringResource(R.string.app_name),
                            tint = Color.Black,
                            modifier = Modifier.size(84.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.10f))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = versionLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.you_about_desc),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = Color.White.copy(alpha = 0.64f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }

            // Developer / Creator Card
            item(key = "about_developer") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.about_developer_section),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    KamuGlassCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.primary,
                                                Color(0xFF4B5563),
                                            ),
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "P",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0C0E13),
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.about_developer_name),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.about_developer_role),
                                    fontSize = 13.sp,
                                    color = Color.White.copy(alpha = 0.62f),
                                )
                            }
                        }
                    }
                }
            }

            // Social Media Links Card
            item(key = "about_socials") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.about_social_section),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    KamuGlassCard {
                        AboutSocialRow(
                            iconRes = R.drawable.ic_telegram,
                            platform = stringResource(R.string.about_social_telegram),
                            handle = stringResource(R.string.about_social_telegram_handle),
                            onClick = { openExternalUrl(ABOUT_TELEGRAM_URL) },
                        )
                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.08f),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        AboutSocialRow(
                            iconRes = R.drawable.ic_instagram,
                            platform = stringResource(R.string.about_social_instagram),
                            handle = stringResource(R.string.about_social_instagram_handle),
                            onClick = { openExternalUrl(ABOUT_INSTAGRAM_URL) },
                        )
                    }
                }
            }

            // Support & QRIS Donation Row (QRIS image appears only when clicked)
            item(key = "about_donate") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.about_donate_section),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    KamuGlassCard {
                        AboutSocialRow(
                            iconRes = R.drawable.ic_qr_code,
                            platform = stringResource(R.string.about_donate_title),
                            handle = stringResource(R.string.about_donate_desc),
                            onClick = { showFullQris = true },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutSocialRow(
    iconRes: Int,
    platform: String,
    handle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = platform,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
            Text(
                text = handle,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.58f),
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.42f),
            modifier = Modifier.size(20.dp),
        )
    }
}
