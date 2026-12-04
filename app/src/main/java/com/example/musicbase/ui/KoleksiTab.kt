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

internal val LikedGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF450AF5), Color(0xFF8E8EE5)),
)

internal val DownloadsGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF0E7A65), Color(0xFF28B596)),
)

@OptIn(ExperimentalMaterial3Api::class)

@Composable
fun KoleksiTabContent(
    uiState: PlayerUiState,
    bottomContentPadding: Dp,
    onPlaySavedTrack: (SavedTrack) -> Unit,
    onPlayDownloadedTrack: (DownloadedTrack) -> Unit,
    onDeleteDownloadedTrack: (String) -> Unit,
    onAddToQueue: (QueueEntry) -> Unit,
    onToggleLikeTrack: (SavedTrack) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (playlistId: String, track: SavedTrack) -> Unit,
    onRemoveTrackFromPlaylist: (playlistId: String, videoId: String) -> Unit,
    onSearchArtist: (String) -> Unit,
    onOpenCreateDialogExternal: () -> Unit,
) {
    var activeFilterName by rememberSaveable { mutableStateOf(KoleksiFilter.ALL.name) }
    val activeFilter = KoleksiFilter.entries.firstOrNull { it.name == activeFilterName } ?: KoleksiFilter.ALL
    var sortAlphabetical by rememberSaveable { mutableStateOf(false) }
    var isGridView by rememberSaveable { mutableStateOf(false) }
    var openCollectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPlaylistTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteConfirmPlaylist by rememberSaveable { mutableStateOf<String?>(null) }

    val likedVideoIds = uiState.likedTracks.map { it.videoId }.toSet()

    // Track object lookup for Add-to-Playlist dialog
    val trackForAddDialog = pendingPlaylistTarget?.let { vid ->
        uiState.recentTracks.firstOrNull { it.videoId == vid }
            ?: uiState.likedTracks.firstOrNull { it.videoId == vid }
    }
    if (trackForAddDialog != null) {
        AddToPlaylistDialog(
            playlists = uiState.playlists,
            onSelectPlaylist = { playlistId ->
                onAddTrackToPlaylist(playlistId, trackForAddDialog)
                pendingPlaylistTarget = null
            },
            onCreateNewPlaylist = { name ->
                onCreatePlaylist(name)
            },
            onDismiss = { pendingPlaylistTarget = null },
        )
    }

    val playlistPendingDelete = deleteConfirmPlaylist?.let { id ->
        uiState.playlists.firstOrNull { it.id == id }
    }
    if (playlistPendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteConfirmPlaylist = null },
            title = { Text(text = stringResource(R.string.koleksi_delete_playlist_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.koleksi_delete_playlist_body,
                        playlistPendingDelete.name,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlaylist(playlistPendingDelete.id)
                        deleteConfirmPlaylist = null
                        if (openCollectionId == playlistPendingDelete.id) {
                            openCollectionId = null
                        }
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmPlaylist = null }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }

    // Detail screen inside Koleksi tab (Liked Songs, Offline Downloads, or a User Playlist)
    val currentDetailId = openCollectionId
    if (currentDetailId != null) {
        if (currentDetailId == DETAIL_DOWNLOADS_ID) {
            val downloadTracksAsSaved = uiState.downloadedTracks.map { dl ->
                SavedTrack(
                    videoId = dl.videoId,
                    title = dl.title,
                    artist = dl.artist,
                    durationSec = dl.durationSec,
                    thumbnailUrl = dl.thumbnailUrl,
                    addedAtMs = dl.downloadedAtMs,
                )
            }
            CollectionDetailView(
                title = stringResource(R.string.koleksi_downloads_title),
                isLikedCollection = false,
                tracks = downloadTracksAsSaved,
                activeTrackId = uiState.currentTrack?.id,
                resolvingVideoId = uiState.resolvingVideoId,
                bottomContentPadding = bottomContentPadding,
                onBack = { openCollectionId = null },
                onPlayTrack = { saved ->
                    val dl = uiState.downloadedTracks.firstOrNull { it.videoId == saved.videoId }
                    if (dl != null) onPlayDownloadedTrack(dl) else onPlaySavedTrack(saved)
                },
                onAddToQueue = onAddToQueue,
                onRemoveOrUnlike = { track -> onDeleteDownloadedTrack(track.videoId) },
                onDeletePlaylist = null,
            )
            return
        }

        val isLikedCollection = currentDetailId == DETAIL_LIKED_ID
        val playlist = if (!isLikedCollection) {
            uiState.playlists.firstOrNull { it.id == currentDetailId }
        } else {
            null
        }

        if (!isLikedCollection && playlist == null) {
            openCollectionId = null
        } else {
            val detailTitle = if (isLikedCollection) {
                stringResource(R.string.koleksi_liked_title)
            } else {
                playlist!!.name
            }
            val detailTracks = if (isLikedCollection) uiState.likedTracks else playlist!!.tracks
            CollectionDetailView(
                title = detailTitle,
                isLikedCollection = isLikedCollection,
                tracks = detailTracks,
                activeTrackId = uiState.currentTrack?.id,
                resolvingVideoId = uiState.resolvingVideoId,
                bottomContentPadding = bottomContentPadding,
                onBack = { openCollectionId = null },
                onPlayTrack = onPlaySavedTrack,
                onAddToQueue = onAddToQueue,
                onRemoveOrUnlike = { track ->
                    if (isLikedCollection) {
                        onToggleLikeTrack(track)
                    } else {
                        onRemoveTrackFromPlaylist(playlist!!.id, track.videoId)
                    }
                },
                onDeletePlaylist = if (!isLikedCollection) {
                    { deleteConfirmPlaylist = playlist!!.id }
                } else {
                    null
                },
            )
            return
        }
    }

    val sortedPlaylists = if (sortAlphabetical) {
        uiState.playlists.sortedBy { it.name.lowercase() }
    } else {
        uiState.playlists
    }
    val sortedArtists = if (sortAlphabetical) {
        uiState.savedArtists.sortedBy { it.name.lowercase() }
    } else {
        uiState.savedArtists
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
    ) {
        item(key = "koleksi_filters") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items = KoleksiFilter.entries, key = { it.name }) { filter ->
                    val selected = activeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { activeFilterName = filter.name },
                        label = { Text(text = stringResource(filter.labelRes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
            }
        }

        item(key = "koleksi_sort_row") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { sortAlphabetical = !sortAlphabetical }) {
                    Text(
                        text = stringResource(
                            if (sortAlphabetical) R.string.koleksi_sort_az else R.string.koleksi_sort_recent,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        painter = painterResource(
                            if (isGridView) R.drawable.ic_view_list else R.drawable.ic_grid_view,
                        ),
                        contentDescription = stringResource(
                            if (isGridView) R.string.cd_toggle_list else R.string.cd_toggle_grid,
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Offline Downloads filter view
        if (activeFilter == KoleksiFilter.DOWNLOADS) {
            if (uiState.downloadedTracks.isEmpty()) {
                item(key = "downloads_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.koleksi_downloads_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                items(
                    items = uiState.downloadedTracks,
                    key = { dl -> "dl_row_${dl.videoId}" },
                ) { dl ->
                    val trackId = YouTubeMusicParser.toStableNegativeTrackId(dl.videoId)
                    val isActive = uiState.currentTrack?.id == trackId
                    val sizeBadge = YouTubeMusicParser.formatByteSize(dl.sizeBytes)
                    SwipeToQueueRow(
                        onAddToQueue = {
                            onAddToQueue(
                                QueueEntry(
                                    videoId = dl.videoId,
                                    title = dl.title,
                                    artist = dl.artist,
                                    durationSec = dl.durationSec,
                                    thumbnailUrl = dl.thumbnailUrl,
                                ),
                            )
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 64.dp)
                                .clickable { onPlayDownloadedTrack(dl) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtworkImage(
                                uri = Uri.parse(dl.thumbnailUrl),
                                contentDescription = dl.title,
                                cornerRadius = 8.dp,
                                placeholderIconSize = 22.dp,
                                modifier = Modifier.size(50.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dl.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isActive) MaterialTheme.colorScheme.primary else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (sizeBadge.isNotBlank()) "${dl.artist} \u2022 $sizeBadge" else dl.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onDeleteDownloadedTrack(dl.videoId) },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete),
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pinned Liked Songs + User Playlists (in ALL or PLAYLISTS filter)
        if (activeFilter == KoleksiFilter.ALL || activeFilter == KoleksiFilter.PLAYLISTS) {
            if (isGridView) {
                val tiles = buildList<CollectionTileData> {
                    add(
                        CollectionTileData(
                            id = DETAIL_LIKED_ID,
                            title = "",
                            trackCount = uiState.likedTracks.size,
                            thumbnailUrl = null,
                            isLikedPinned = true,
                        ),
                    )
                    sortedPlaylists.forEach { pl ->
                        add(
                            CollectionTileData(
                                id = pl.id,
                                title = pl.name,
                                trackCount = pl.tracks.size,
                                thumbnailUrl = pl.tracks.firstOrNull()?.thumbnailUrl,
                                isLikedPinned = false,
                            ),
                        )
                    }
                }
                items(
                    items = tiles.chunked(2),
                    key = { pair -> "grid_" + pair.joinToString("_") { it.id } },
                ) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { tile ->
                            CollectionGridCard(
                                tile = tile,
                                onClick = { openCollectionId = tile.id },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                item(key = "koleksi_liked_pinned") {
                    LikedSongsListRow(
                        trackCount = uiState.likedTracks.size,
                        onClick = { openCollectionId = DETAIL_LIKED_ID },
                    )
                }
                if (activeFilter == KoleksiFilter.ALL) {
                    item(key = "koleksi_downloads_pinned") {
                        OfflineDownloadsPinnedRow(
                            count = uiState.downloadedTracks.size,
                            totalBytes = uiState.downloadedTracks.sumOf { it.sizeBytes },
                            onClick = { openCollectionId = DETAIL_DOWNLOADS_ID },
                        )
                    }
                }
                items(
                    items = sortedPlaylists,
                    key = { pl -> "playlist_${pl.id}" },
                ) { playlist ->
                    PlaylistListRow(
                        playlist = playlist,
                        onClick = { openCollectionId = playlist.id },
                    )
                }
            }

            if (activeFilter == KoleksiFilter.PLAYLISTS && sortedPlaylists.isEmpty()) {
                item(key = "koleksi_create_prompt") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.koleksi_no_playlists_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onOpenCreateDialogExternal,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(text = stringResource(R.string.koleksi_create_playlist))
                        }
                    }
                }
            }
        }

        // Artists section
        if ((activeFilter == KoleksiFilter.ALL || activeFilter == KoleksiFilter.ARTISTS) &&
            sortedArtists.isNotEmpty()
        ) {
            item(key = "koleksi_artists_header") {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.koleksi_section_artists),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            items(
                items = sortedArtists.take(if (activeFilter == KoleksiFilter.ALL) 6 else 30),
                key = { artist -> "artist_${artist.name}" },
            ) { artist ->
                ArtistListRow(
                    artist = artist,
                    onClick = { onSearchArtist(artist.name) },
                )
            }
        }

        // Recently played section
        if ((activeFilter == KoleksiFilter.ALL || activeFilter == KoleksiFilter.RECENT) &&
            uiState.recentTracks.isNotEmpty()
        ) {
            item(key = "koleksi_recent_header") {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.koleksi_section_recent),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            items(
                items = uiState.recentTracks,
                key = { track -> "recent_track_${track.videoId}" },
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
                    SavedTrackActionRow(
                        track = track,
                        isActive = uiState.currentTrack?.id == trackId,
                        isResolving = uiState.resolvingVideoId == track.videoId,
                        isLiked = track.videoId in likedVideoIds,
                        onClick = { onPlaySavedTrack(track) },
                        onToggleLike = { onToggleLikeTrack(track) },
                        onAddToPlaylist = { pendingPlaylistTarget = track.videoId },
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
