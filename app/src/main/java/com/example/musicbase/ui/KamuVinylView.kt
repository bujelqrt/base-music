package com.example.musicbase.ui

import android.content.Intent
import android.media.audiofx.AudioEffect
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
internal fun VinylMilestoneHeroCard(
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
internal fun KamuVinylCollectionView(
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
