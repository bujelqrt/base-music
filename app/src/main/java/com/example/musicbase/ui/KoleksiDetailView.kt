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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.musicbase.R
import com.example.musicbase.data.library.SavedArtist
import com.example.musicbase.data.library.SavedTrack
import com.example.musicbase.data.library.UserPlaylist
import com.example.musicbase.data.offline.DownloadedTrack
import com.example.musicbase.data.youtube.YouTubeMusicParser
import com.example.musicbase.player.PlayerUiState
import com.example.musicbase.player.QueueEntry
import com.example.musicbase.player.formatDuration

private enum class KoleksiFilter(val labelRes: Int) {
    ALL(R.string.koleksi_filter_all),
    DOWNLOADS(R.string.koleksi_filter_downloads),
    PLAYLISTS(R.string.koleksi_filter_playlists),
    ARTISTS(R.string.koleksi_filter_artists),
    RECENT(R.string.koleksi_filter_recent),
}

private const val DETAIL_LIKED_ID = "__liked__"
private const val DETAIL_DOWNLOADS_ID = "__downloads__"


@Composable
internal fun CollectionDetailView(
    title: String,
    isLikedCollection: Boolean,
    tracks: List<SavedTrack>,
    activeTrackId: Long?,
    resolvingVideoId: String?,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayTrack: (SavedTrack) -> Unit,
    onAddToQueue: (QueueEntry) -> Unit,
    onRemoveOrUnlike: (SavedTrack) -> Unit,
    onDeletePlaylist: (() -> Unit)?,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
    ) {
        item(key = "detail_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.cd_navigate_back),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (onDeletePlaylist != null) {
                        IconButton(onClick = onDeletePlaylist, modifier = Modifier.size(44.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = stringResource(R.string.cd_delete_playlist),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isLikedCollection) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(LikedGradient),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_favorite),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    } else {
                        ArtworkImage(
                            uri = tracks.firstOrNull()?.thumbnailUrl?.let(Uri::parse),
                            contentDescription = title,
                            cornerRadius = 14.dp,
                            placeholderIconSize = 36.dp,
                            modifier = Modifier.size(84.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.koleksi_playlist_subtitle, tracks.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (tracks.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onPlayTrack(tracks.first()) },
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                            ) {
                                Text(text = stringResource(R.string.koleksi_play_all))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        if (tracks.isEmpty()) {
            item(key = "detail_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(
                            if (isLikedCollection) R.string.koleksi_liked_empty else R.string.koleksi_playlist_empty,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            items(
                items = tracks,
                key = { track -> "detail_${track.videoId}" },
            ) { track ->
                val trackId = YouTubeMusicParser.toStableNegativeTrackId(track.videoId)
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
                            .defaultMinSize(minHeight = 64.dp)
                            .clickable { onPlayTrack(track) }
                            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArtworkImage(
                            uri = Uri.parse(track.thumbnailUrl),
                            contentDescription = track.title,
                            cornerRadius = 8.dp,
                            placeholderIconSize = 20.dp,
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (activeTrackId == trackId) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${track.artist} · ${formatDuration(track.durationSec * 1000L)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (resolvingVideoId == track.videoId) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .size(20.dp),
                            )
                        } else {
                            IconButton(
                                onClick = { onRemoveOrUnlike(track) },
                                modifier = Modifier.size(42.dp),
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (isLikedCollection) R.drawable.ic_favorite else R.drawable.ic_close,
                                    ),
                                    contentDescription = stringResource(
                                        if (isLikedCollection) R.string.cd_unlike_track else R.string.cd_remove_track,
                                    ),
                                    tint = if (isLikedCollection) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
