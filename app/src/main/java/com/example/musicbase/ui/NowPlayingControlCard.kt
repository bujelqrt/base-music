package com.example.musicbase.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.example.musicbase.R
import com.example.musicbase.player.PlayerUiState
import com.example.musicbase.player.formatDuration

@Composable
internal fun NowPlayingControlCard(
    modifier: Modifier,
    uiState: PlayerUiState,
    artist: String,
    displayTitle: String,
    dominantColor: Color,
    deepAtmosphereColor: Color,
    displayedPositionMs: Long,
    durationMs: Long,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    hasLyrics: Boolean,
    onRetryPlayback: () -> Unit,
    onToggleLike: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onDownloadCurrentTrack: () -> Unit,
    onOpenAddToPlaylist: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenQueue: () -> Unit,
    onExpandLyrics: () -> Unit,
) {
    Column(
        modifier = modifier,
    ) {
        if (!uiState.onlineErrorMessage.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xCC3B1316))
                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = uiState.onlineErrorMessage,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = Color(0xFFFFD6D9),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRetryPlayback) {
                    Text(
                        text = stringResource(R.string.action_retry),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFFFD6D9),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            lerp(dominantColor, Color(0xFF11141A), 0.62f).copy(alpha = 0.94f),
                            lerp(deepAtmosphereColor, Color(0xFF080A0D), 0.30f).copy(alpha = 0.97f),
                        ),
                    ),
                )
                .border(
                    width = 0.8.dp,
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(28.dp),
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = artist,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                if (uiState.currentSavedTrack != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (uiState.isCurrentTrackLiked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                },
                            )
                            .border(
                                width = 1.2.dp,
                                color = if (uiState.isCurrentTrackLiked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.34f)
                                },
                                shape = CircleShape,
                            )
                            .clickable(onClick = onToggleLike),
                        contentAlignment = Alignment.Center,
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
                                Color(0xFF111318)
                            } else {
                                Color.White.copy(alpha = 0.88f)
                            },
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            SleekThinSeekBar(
                positionMs = displayedPositionMs,
                durationMs = durationMs,
                onSeekTo = onSeekTo,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatDuration(displayedPositionMs),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.56f),
                )
                Text(
                    text = "-${formatDuration((durationMs - displayedPositionMs).coerceAtLeast(0L))}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.56f),
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            Color.White.copy(alpha = 0.52f)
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
                        modifier = Modifier.size(30.dp),
                    )
                }

                FilledIconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(62.dp),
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
                        modifier = Modifier.size(28.dp),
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
                        modifier = Modifier.size(30.dp),
                    )
                }

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        painter = painterResource(
                            if (uiState.repeatMode == Player.REPEAT_MODE_ONE) {
                                R.drawable.ic_repeat_one
                            } else {
                                R.drawable.ic_repeat
                            },
                        ),
                        contentDescription = stringResource(
                            when (uiState.repeatMode) {
                                Player.REPEAT_MODE_ALL -> R.string.cd_repeat_all
                                Player.REPEAT_MODE_ONE -> R.string.cd_repeat_one
                                else -> R.string.cd_repeat_off
                            },
                        ),
                        tint = if (uiState.repeatMode != Player.REPEAT_MODE_OFF) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.52f)
                        },
                        modifier = Modifier.size(21.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.7.dp)
                    .background(Color.White.copy(alpha = 0.09f)),
            )
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (uiState.currentSavedTrack != null) {
                    IconButton(
                        onClick = { if (!isDownloaded && !isDownloading) onDownloadCurrentTrack() },
                        modifier = Modifier.size(44.dp),
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(19.dp),
                            )
                        } else {
                            Icon(
                                painter = painterResource(
                                    if (isDownloaded) {
                                        R.drawable.ic_download_done
                                    } else {
                                        R.drawable.ic_download
                                    },
                                ),
                                contentDescription = stringResource(
                                    if (isDownloaded) {
                                        R.string.cd_downloaded_track
                                    } else {
                                        R.string.cd_download_track
                                    },
                                ),
                                tint = if (isDownloaded) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.72f)
                                },
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = { onOpenAddToPlaylist() },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_playlist_add),
                            contentDescription = stringResource(R.string.cd_add_to_playlist),
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }

                IconButton(
                    onClick = { onOpenSleepTimer() },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_timer),
                        contentDescription = stringResource(R.string.you_menu_sleep_timer),
                        tint = if (uiState.sleepTimerRemainingMs != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.72f)
                        },
                        modifier = Modifier.size(21.dp),
                    )
                }

                IconButton(
                    onClick = { onOpenQueue() },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_queue_music),
                        contentDescription = stringResource(R.string.cd_open_queue),
                        tint = if (uiState.manualQueueCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.72f)
                        },
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(
                    width = 0.7.dp,
                    color = Color.White.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(16.dp),
                )
                .clickable { onExpandLyrics() }
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lyrics),
                contentDescription = null,
                tint = Color.White.copy(alpha = if (hasLyrics) 0.90f else 0.40f),
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.now_playing_lyrics_pill),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
