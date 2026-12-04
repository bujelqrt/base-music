package com.example.musicbase.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicbase.R
import com.example.musicbase.data.library.SavedTrack
import com.example.musicbase.data.stats.VinylMilestoneLogic
import com.example.musicbase.player.PlayerUiState
import com.example.musicbase.player.QueueEntry
import com.example.musicbase.player.formatDuration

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
