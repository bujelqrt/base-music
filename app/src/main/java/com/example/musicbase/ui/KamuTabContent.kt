package com.example.musicbase.ui

import android.net.Uri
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp as lerpColor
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
import com.example.musicbase.player.EqualizerUiState
import com.example.musicbase.player.PlayerUiState
import com.example.musicbase.player.formatDuration
import java.util.Locale

private enum class KamuSubView {
    ROOT,
    HISTORY,
    STATS,
}

@Composable
fun KamuTabContent(
    uiState: PlayerUiState,
    ambientColor: Color,
    baseBackgroundColor: Color,
    bottomContentPadding: Dp,
    onPlaySavedTrack: (SavedTrack) -> Unit,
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
    var showVinylDialog by rememberSaveable { mutableStateOf(false) }
    var showEqualizerDialog by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerDialog by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }

    val vinylSummary = remember(uiState.listeningStats) {
        VinylMilestoneLogic.evaluate(uiState.listeningStats)
    }

    if (showVinylDialog) {
        VinylCollectionDialog(
            summary = vinylSummary,
            isPlaying = uiState.isPlaying,
            onDismiss = { showVinylDialog = false },
        )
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

    if (showAboutDialog) {
        AboutAppDialog(onDismiss = { showAboutDialog = false })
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
        when (activeSubView) {
            KamuSubView.HISTORY -> KamuHistoryView(
                recentTracks = uiState.recentTracks,
                bottomContentPadding = bottomContentPadding,
                onBack = { activeSubView = KamuSubView.ROOT },
                onPlayTrack = onPlaySavedTrack,
                onClearHistory = onClearHistory,
            )

            KamuSubView.STATS -> KamuStatsView(
                uiState = uiState,
                bottomContentPadding = bottomContentPadding,
                onBack = { activeSubView = KamuSubView.ROOT },
                onPlayTrack = onPlaySavedTrack,
                onResetStats = onClearStats,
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

                    // Living animated Vinyl Milestone & Badges Hero Card
                    item(key = "kamu_vinyl_hero") {
                        VinylMilestoneHeroCard(
                            summary = vinylSummary,
                            totalListenMs = stats.totalListenMs,
                            isPlaying = uiState.isPlaying,
                            onClick = { showVinylDialog = true },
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
                                onClick = { showAboutDialog = true },
                            )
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
                durationMillis = if (isPlaying) 3_600 else 11_000,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "vinyl_spin",
    )
    val auraPulse by infinite.animateFloat(
        initialValue = 0.22f,
        targetValue = if (isPlaying) 0.52f else 0.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isPlaying) 1_400 else 2_400,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "vinyl_aura_pulse",
    )
    val tonearmAngle by animateFloatAsState(
        targetValue = if (isPlaying) 24f else 4f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "vinyl_tonearm",
    )

    Canvas(modifier = modifier.size(size)) {
        val discCenter = Offset(this.size.width * 0.46f, this.size.height * 0.52f)
        val discRadius = minOf(this.size.width, this.size.height) * 0.42f

        // Breathing metallic halo behind the vinyl
        val haloRadius = discRadius * 1.28f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to accentLight.copy(alpha = auraPulse),
                    0.65f to accentDark.copy(alpha = auraPulse * 0.45f),
                    1.0f to Color.Transparent,
                ),
                center = discCenter,
                radius = haloRadius,
            ),
            radius = haloRadius,
            center = discCenter,
        )

        // Rotating vinyl record body, grooves, specular light glare & metallic center label
        rotate(degrees = spinAngle, pivot = discCenter) {
            drawCircle(
                color = Color(0xFF101319),
                radius = discRadius,
                center = discCenter,
            )

            // Rotating specular metallic sweep glare across grooves
            drawCircle(
                brush = Brush.sweepGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        0.12f to Color.White.copy(alpha = 0.20f),
                        0.22f to Color.Transparent,
                        0.50f to Color.Transparent,
                        0.62f to accentLight.copy(alpha = 0.22f),
                        0.72f to Color.Transparent,
                        1.0f to Color.Transparent,
                    ),
                    center = discCenter,
                ),
                radius = discRadius,
                center = discCenter,
            )

            // Concentric micro-grooves
            val grooveStroke = 0.9.dp.toPx()
            listOf(0.86f, 0.74f, 0.62f, 0.50f).forEachIndexed { idx, frac ->
                drawCircle(
                    color = Color.White.copy(alpha = if (idx % 2 == 0) 0.14f else 0.08f),
                    radius = discRadius * frac,
                    center = discCenter,
                    style = Stroke(width = grooveStroke),
                )
            }

            // Outer rim highlight
            drawCircle(
                color = accentLight.copy(alpha = 0.45f),
                radius = discRadius - 0.8.dp.toPx(),
                center = discCenter,
                style = Stroke(width = 1.2.dp.toPx()),
            )

            // Center metallic label
            val labelR = discRadius * 0.35f
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(accentLight, accentDark),
                    start = Offset(discCenter.x - labelR, discCenter.y - labelR),
                    end = Offset(discCenter.x + labelR, discCenter.y + labelR),
                ),
                radius = labelR,
                center = discCenter,
            )

            // Tiny rotating shine dot on label so 360-degree spin is effortlessly readable
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = labelR * 0.18f,
                center = Offset(discCenter.x + labelR * 0.48f, discCenter.y - labelR * 0.22f),
            )

            // Center spindle pinhole
            drawCircle(
                color = Color(0xFF0C0E13),
                radius = discRadius * 0.09f,
                center = discCenter,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = discRadius * 0.09f,
                center = discCenter,
                style = Stroke(width = 0.8.dp.toPx()),
            )
        }

        // Animated tonearm swinging onto the groove when playing
        val pivot = Offset(this.size.width * 0.88f, this.size.height * 0.16f)
        rotate(degrees = tonearmAngle, pivot = pivot) {
            val armEnd = Offset(pivot.x - discRadius * 0.10f, pivot.y + discRadius * 1.15f)
            val tipEnd = Offset(armEnd.x - discRadius * 0.18f, armEnd.y + discRadius * 0.20f)
            drawLine(
                color = Color.White.copy(alpha = 0.82f),
                start = pivot,
                end = armEnd,
                strokeWidth = 2.1.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = accentLight,
                start = armEnd,
                end = tipEnd,
                strokeWidth = 3.0.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = Color(0xFF232732),
                radius = 4.2.dp.toPx(),
                center = pivot,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = 4.2.dp.toPx(),
                center = pivot,
                style = Stroke(width = 1.2.dp.toPx()),
            )
        }
    }
}

@Composable
private fun VinylMilestoneHeroCard(
    summary: VinylMilestoneSummary,
    totalListenMs: Long,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val (accentLight, accentDark) = vinylTierColors(summary.currentTier)
    val animatedProgress by animateFloatAsState(
        targetValue = summary.progressFraction,
        animationSpec = tween(550),
        label = "vinyl_progress",
    )
    val nextTierName = summary.nextTier?.let { vinylTierLabel(it) }
    val subtitleText = if (nextTierName != null && summary.nextTier != null) {
        "${summary.totalPlays} / ${summary.nextTier.minPlays} lagu menuju $nextTierName"
    } else {
        stringResource(R.string.vinyl_max_tier)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accentDark.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.06f),
                    ),
                ),
            )
            .border(
                width = 0.8.dp,
                color = accentLight.copy(alpha = 0.26f),
                shape = RoundedCornerShape(22.dp),
            )
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVinylDisc(
                tier = summary.currentTier,
                isPlaying = isPlaying,
                size = 76.dp,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = vinylTierLabel(summary.currentTier),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isPlaying) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(accentLight.copy(alpha = 0.22f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.vinyl_status_spinning),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentLight,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitleText,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceIn(0.04f, 1f))
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(accentDark, accentLight),
                                ),
                            ),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${ListeningStatsLogic.formatDurationSummary(totalListenMs)} \u2022 ${summary.unlockedCount}/${summary.badges.size} lencana",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.56f),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items = summary.badges, key = { it.id.name }) { badge ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (badge.unlocked) accentLight.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
                        )
                        .border(
                            width = 0.7.dp,
                            color = if (badge.unlocked) accentLight.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(50),
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (badge.unlocked) accentLight else Color.White.copy(alpha = 0.25f)),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = vinylBadgeLabel(badge.id),
                        fontSize = 11.sp,
                        fontWeight = if (badge.unlocked) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (badge.unlocked) Color.White else Color.White.copy(alpha = 0.46f),
                    )
                }
            }
        }
    }
}

@Composable
private fun VinylCollectionDialog(
    summary: VinylMilestoneSummary,
    isPlaying: Boolean,
    onDismiss: () -> Unit,
) {
    val (accentLight, accentDark) = vinylTierColors(summary.currentTier)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF13161E))
                .border(0.8.dp, accentLight.copy(alpha = 0.22f), RoundedCornerShape(26.dp))
                .padding(20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "vc_header") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.vinyl_collection_title),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    AnimatedVinylDisc(
                        tier = summary.currentTier,
                        isPlaying = isPlaying,
                        size = 116.dp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = vinylTierLabel(summary.currentTier),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentLight,
                    )
                    Text(
                        text = "${summary.totalPlays} lagu diputar",
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
            }

            item(key = "vc_tiers_title") {
                Text(
                    text = stringResource(R.string.vinyl_tiers_section),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }

            item(key = "vc_tiers_row") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items = VinylTier.entries, key = { it.id }) { tier ->
                        val unlocked = summary.totalPlays >= tier.minPlays
                        val (tLight, _) = vinylTierColors(tier)
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (unlocked) tLight.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f),
                                )
                                .border(
                                    width = 0.8.dp,
                                    color = if (tier == summary.currentTier) tLight else Color.White.copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = vinylTierLabel(tier).removePrefix("Piringan "),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (unlocked) tLight else Color.White.copy(alpha = 0.40f),
                            )
                            Text(
                                text = "${tier.minPlays}+",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = if (unlocked) 0.72f else 0.32f),
                            )
                        }
                    }
                }
            }

            item(key = "vc_badges_title") {
                Text(
                    text = "${stringResource(R.string.vinyl_badges_section)} (${summary.unlockedCount}/${summary.badges.size})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }

            items(items = summary.badges.chunked(2), key = { row -> row.joinToString { it.id.name } }) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { badge ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (badge.unlocked) accentDark.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.04f),
                                )
                                .border(
                                    width = 0.8.dp,
                                    color = if (badge.unlocked) accentLight.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.09f),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .padding(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (badge.unlocked) accentLight else Color.White.copy(alpha = 0.24f)),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = vinylBadgeLabel(badge.id),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (badge.unlocked) Color.White else Color.White.copy(alpha = 0.45f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = vinylBadgeDesc(badge.id),
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = Color.White.copy(alpha = if (badge.unlocked) 0.72f else 0.36f),
                            )
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            item(key = "vc_close") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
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

@Composable
private fun KamuStatsView(
    uiState: PlayerUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayTrack: (SavedTrack) -> Unit,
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

@Composable
private fun EqualizerDialog(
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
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
private fun SleepTimerDialog(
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

@Composable
private fun AboutAppDialog(
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF151820),
        titleContentColor = Color.White,
        textContentColor = Color.White.copy(alpha = 0.78f),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        text = stringResource(R.string.you_about_version),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.56f),
                    )
                }
            }
        },
        text = {
            Text(
                text = stringResource(R.string.you_about_desc),
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_close), color = Color.White)
            }
        },
    )
}
