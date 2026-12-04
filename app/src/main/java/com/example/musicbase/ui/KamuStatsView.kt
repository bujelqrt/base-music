package com.example.musicbase.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicbase.R
import com.example.musicbase.data.library.SavedTrack
import com.example.musicbase.data.stats.ListeningStatsLogic
import com.example.musicbase.player.PlayerUiState
import com.example.musicbase.player.QueueEntry

@Composable
internal fun KamuStatsView(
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
