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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.example.musicbase.R
import com.example.musicbase.player.PlayerUiState

@Composable
internal fun NowPlayingExpandedControls(
    uiState: PlayerUiState,
    hasQueue: Boolean,
    hasLyrics: Boolean,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    isLyricsExpanded: Boolean,
    onToggleLike: () -> Unit,
    onDownloadCurrentTrack: () -> Unit,
    onOpenAddToPlaylist: () -> Unit,
    onOpenQueue: () -> Unit,
    onToggleExpandLyrics: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        val lyricsPillBg = Color.White.copy(alpha = 0.22f)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(46.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .border(0.7.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(18.dp))
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (uiState.currentSavedTrack != null) {
                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier.size(40.dp),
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
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.84f)
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = { if (!isDownloaded && !isDownloading) onDownloadCurrentTrack() },
                    modifier = Modifier.size(40.dp),
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            painter = painterResource(
                                if (isDownloaded) R.drawable.ic_download_done else R.drawable.ic_download,
                            ),
                            contentDescription = stringResource(
                                if (isDownloaded) R.string.cd_downloaded_track else R.string.cd_download_track,
                            ),
                            tint = if (isDownloaded) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.White.copy(alpha = 0.84f)
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(
                    onClick = { onOpenAddToPlaylist() },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_playlist_add),
                        contentDescription = stringResource(R.string.cd_add_to_playlist),
                        tint = Color.White.copy(alpha = 0.84f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (hasQueue) {
                IconButton(
                    onClick = { onOpenQueue() },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_queue_music),
                        contentDescription = stringResource(R.string.cd_open_queue),
                        tint = if (uiState.manualQueueCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.84f)
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(lyricsPillBg)
                    .clickable { onToggleExpandLyrics() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_lyrics),
                    contentDescription = stringResource(R.string.lyrics_show_full),
                    tint = when {
                        isLyricsExpanded -> Color.White
                        hasLyrics -> Color.White.copy(alpha = 0.86f)
                        else -> Color.White.copy(alpha = 0.44f)
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 12.dp),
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
                        Color.White.copy(alpha = 0.48f)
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
                    modifier = Modifier.size(27.dp),
                )
            }

            FilledIconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.size(58.dp),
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
                    modifier = Modifier.size(27.dp),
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
                    modifier = Modifier.size(27.dp),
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
                        Color.White.copy(alpha = 0.48f)
                    },
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}
