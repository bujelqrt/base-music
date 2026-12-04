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
        when (activeSubView) {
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
