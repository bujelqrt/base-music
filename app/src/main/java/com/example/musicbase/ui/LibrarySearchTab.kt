package com.example.musicbase.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.example.musicbase.R
import com.example.musicbase.data.library.SavedTrack
import com.example.musicbase.data.lyrics.LyricsParser
import com.example.musicbase.data.offline.DownloadedTrack
import com.example.musicbase.data.platform.PlatformTrack
import com.example.musicbase.data.youtube.YouTubeHomeSection
import com.example.musicbase.data.youtube.YouTubeMusicParser
import com.example.musicbase.data.youtube.YouTubeSearchItem
import com.example.musicbase.player.PlayerUiState
import com.example.musicbase.player.QueueEntry
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.util.Calendar
import kotlinx.coroutines.delay

private data class BrowseGenreCard(
    val labelRes: Int,
    val query: String,
    val accent: Color,
)

private val BrowseGenres = listOf(
    BrowseGenreCard(R.string.mood_pop_id, "pop indonesia official music video", Color(0xFF7B3E19)),
    BrowseGenreCard(R.string.mood_indie, "indie indonesia official music video", Color(0xFF1E5159)),
    BrowseGenreCard(R.string.mood_acoustic, "akustik indonesia official music video", Color(0xFF3E4E2C)),
    BrowseGenreCard(R.string.mood_global, "pop song official music video vevo", Color(0xFF4A2E6B)),
    BrowseGenreCard(R.string.mood_rock, "rock indonesia official music video", Color(0xFF6B2632)),
    BrowseGenreCard(R.string.mood_lofi, "lofi chill beats music", Color(0xFF233B5D)),
)

@Composable
private fun SpotifySearchTrackRow(
    title: String,
    artist: String,
    thumbnailUrl: String,
    isActive: Boolean,
    isResolving: Boolean,
    onClick: () -> Unit,
    onAddClick: () -> Unit,
    onRemoveClick: (() -> Unit)? = null,
) {
    val cleanTitle = remember(title, artist) {
        cleanHomeDisplayTitle(title, artist)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 62.dp)
            .clickable(onClick = onClick)
            .padding(
                start = 16.dp,
                end = if (onRemoveClick != null) 8.dp else 16.dp,
                top = 7.dp,
                bottom = 7.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(
            uri = Uri.parse(thumbnailUrl),
            contentDescription = cleanTitle,
            cornerRadius = 6.dp,
            placeholderIconSize = 22.dp,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = cleanTitle,
                fontSize = 15.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.White
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${stringResource(R.string.search_song_type_prefix)} \u2022 $artist",
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.60f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        if (isResolving) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .padding(end = if (onRemoveClick != null) 8.dp else 0.dp)
                    .size(22.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.2.dp,
                        color = Color.White.copy(alpha = 0.45f),
                        shape = CircleShape,
                    )
                    .clickable(onClick = onAddClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.cd_add_to_playlist),
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp),
                )
            }
            if (onRemoveClick != null) {
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onRemoveClick,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cd_remove_recent_search),
                        tint = Color.White.copy(alpha = 0.56f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformTrackRow(
    title: String,
    artist: String,
    thumbnailUrl: String,
    durationMs: Long,
    isResolving: Boolean,
    onClick: () -> Unit,
) {
    val cleanTitle = remember(title, artist) {
        cleanHomeDisplayTitle(title, artist)
    }
    val durationText = remember(durationMs) {
        YouTubeMusicParser.formatSecondsDuration(durationMs / 1000L)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 62.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(
            uri = Uri.parse(thumbnailUrl),
            contentDescription = cleanTitle,
            cornerRadius = 6.dp,
            placeholderIconSize = 22.dp,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = cleanTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (durationText.isNotBlank()) "$artist \u2022 $durationText" else artist,
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.60f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        if (isResolving) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_play),
                contentDescription = stringResource(R.string.cd_play_platform_track),
                tint = Color.White.copy(alpha = 0.80f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SpotifySuggestionRow(
    query: String,
    suggestion: String,
    onSelect: () -> Unit,
    onFill: () -> Unit,
) {
    val styled = remember(query, suggestion) {
        val trimmedQuery = query.trim()
        buildAnnotatedString {
            if (trimmedQuery.isNotEmpty() && suggestion.startsWith(trimmedQuery, ignoreCase = true)) {
                withStyle(SpanStyle(color = Color.White.copy(alpha = 0.52f), fontWeight = FontWeight.Normal)) {
                    append(suggestion.substring(0, trimmedQuery.length))
                }
                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                    append(suggestion.substring(trimmedQuery.length))
                }
            } else {
                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Medium)) {
                    append(suggestion)
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp)
            .clickable(onClick = onSelect)
            .padding(start = 18.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.56f),
            modifier = Modifier.size(19.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = styled,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onFill),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "\u2196",
                fontSize = 17.sp,
                color = Color.White.copy(alpha = 0.50f),
            )
        }
    }
}

@Composable
internal fun SearchTabContent(
    query: String,
    ambientColor: Color,
    baseBackgroundColor: Color,
    bottomContentPadding: Dp,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSuggestionSelect: (String) -> Unit,
    onSuggestionFill: (String) -> Unit,
    onGenreClick: (String) -> Unit,
    onClear: () -> Unit,
    onOpenSettings: () -> Unit,
    uiState: PlayerUiState,
    onYouTubeItemClick: (YouTubeSearchItem) -> Unit,
    onPlatformTrackClick: (PlatformTrack) -> Unit,
    onPlaySavedTrack: (SavedTrack) -> Unit,
    onRemoveRecentTrack: (String) -> Unit,
    onClearHistory: () -> Unit,
    onAddToQueue: (QueueEntry) -> Unit,
    onAddTrackToPlaylist: (playlistId: String, track: SavedTrack) -> Unit,
    onCreatePlaylist: (String) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var pendingPlaylistTrack by remember { mutableStateOf<SavedTrack?>(null) }

    val showTypeAheadMode = isSearchActive || query.isNotEmpty() || uiState.hasSearchedCatalog

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    pendingPlaylistTrack?.let { chosen ->
        AddToPlaylistDialog(
            playlists = uiState.playlists,
            onSelectPlaylist = { playlistId ->
                onAddTrackToPlaylist(playlistId, chosen)
                pendingPlaylistTrack = null
            },
            onCreateNewPlaylist = onCreatePlaylist,
            onDismiss = { pendingPlaylistTrack = null },
        )
    }

    val topGlow = lerpColor(ambientColor, baseBackgroundColor, 0.48f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to if (showTypeAheadMode) baseBackgroundColor else topGlow,
                        0.28f to baseBackgroundColor,
                        1.0f to baseBackgroundColor,
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            if (!showTypeAheadMode) {
                // Cohesive Liquid Glass header matching Beranda
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.nav_search),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.cd_open_settings),
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Frosted glass capsule search trigger (matches Beranda glass cards)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .height(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(
                            width = 0.8.dp,
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(16.dp),
                        )
                        .clickable { isSearchActive = true }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.youtube_input_label),
                        fontSize = 15.sp,
                        color = Color.White.copy(alpha = 0.56f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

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
                    item(key = "browse_title") {
                        Text(
                            text = stringResource(R.string.search_browse_title),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    items(
                        items = BrowseGenres.chunked(2),
                        key = { row -> row.joinToString("_") { it.labelRes.toString() } },
                    ) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { card ->
                                val darkEnd = lerpColor(card.accent, Color(0xFF0A0B0E), 0.42f)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(88.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(card.accent, darkEnd),
                                            ),
                                        )
                                        .border(
                                            width = 0.7.dp,
                                            color = Color.White.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(16.dp),
                                        )
                                        .clickable {
                                            isSearchActive = true
                                            onGenreClick(card.query)
                                        }
                                        .padding(14.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_music_note),
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .size(54.dp)
                                            .align(Alignment.BottomEnd)
                                            .rotate(-14f),
                                    )
                                    Text(
                                        text = stringResource(card.labelRes),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.align(Alignment.BottomStart),
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                // Spotify-style Live Search Header: Back arrow + dark capsule BasicTextField + circular clear button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            focusManager.clearFocus()
                            isSearchActive = false
                            onClear()
                        },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.cd_navigate_back),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.White.copy(alpha = 0.11f))
                            .border(
                                width = 0.7.dp,
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(22.dp),
                            )
                            .padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.youtube_input_placeholder),
                                    fontSize = 15.sp,
                                    color = Color.White.copy(alpha = 0.45f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Normal,
                                ),
                                cursorBrush = SolidColor(Color.White),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        if (query.isNotBlank()) {
                                            focusManager.clearFocus()
                                            onSearchSubmit()
                                        }
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                                    .onFocusChanged { state ->
                                        if (state.isFocused) isSearchActive = true
                                    },
                            )
                        }
                        if (query.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f))
                                    .clickable {
                                        onClear()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }

                if (uiState.isSearchingCatalog || uiState.isSearchingOnline) {
                    LinearProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                    )
                }

                val error = uiState.onlineErrorMessage
                if (error != null) {
                    ErrorBanner(
                        message = error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

                val hasLiveContent = uiState.searchSuggestions.isNotEmpty() ||
                    uiState.spotifyResults.isNotEmpty() ||
                    uiState.isSearchingSpotify ||
                    uiState.searchResults.isNotEmpty()
                when {
                    hasLiveContent -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = bottomContentPadding),
                        ) {
                            if (uiState.searchSuggestions.isNotEmpty()) {
                                items(
                                    items = uiState.searchSuggestions,
                                    key = { suggestion -> "suggest_$suggestion" },
                                ) { suggestion ->
                                    SpotifySuggestionRow(
                                        query = query,
                                        suggestion = suggestion,
                                        onSelect = {
                                            focusManager.clearFocus()
                                            onSuggestionSelect(suggestion)
                                        },
                                        onFill = { onSuggestionFill(suggestion) },
                                    )
                                }
                                if (uiState.searchResults.isNotEmpty()) {
                                    item(key = "suggest_gap") {
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                }
                            }

                            if (uiState.spotifyResults.isNotEmpty() || uiState.isSearchingSpotify) {
                                item(key = "spotify_header") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.platform_spotify_title),
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                            )
                                            Text(
                                                text = stringResource(R.string.platform_spotify_subtitle),
                                                fontSize = 12.sp,
                                                color = Color.White.copy(alpha = 0.55f),
                                            )
                                        }
                                        if (uiState.isSearchingSpotify) {
                                            CircularProgressIndicator(
                                                color = MaterialTheme.colorScheme.primary,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }

                                items(
                                    items = uiState.spotifyResults,
                                    key = { item -> "spotify_${item.spotifyId}" },
                                ) { item ->
                                    PlatformTrackRow(
                                        title = item.title,
                                        artist = item.artist,
                                        thumbnailUrl = item.thumbnailUrl,
                                        durationMs = item.durationMs,
                                        isResolving = uiState.resolvingVideoId == "sp:${item.spotifyId}",
                                        onClick = {
                                            focusManager.clearFocus()
                                            onPlatformTrackClick(item)
                                        },
                                    )
                                }

                                uiState.spotifyErrorMessage?.takeIf { it.isNotBlank() }?.let { message ->
                                    item(key = "spotify_error") {
                                        Text(
                                            text = message,
                                            fontSize = 12.sp,
                                            color = Color(0xFFFFB4AB),
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                        )
                                    }
                                }

                                if (uiState.searchResults.isNotEmpty()) {
                                    item(key = "spotify_gap") {
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }
                                }
                            }

                            if (uiState.searchResults.isNotEmpty()) {
                                items(
                                    items = uiState.searchResults,
                                    key = { item -> "search_${item.videoId}" },
                                ) { item ->
                                    val trackId = YouTubeMusicParser.toStableNegativeTrackId(item.videoId)
                                    SwipeToQueueRow(
                                        onAddToQueue = {
                                            onAddToQueue(
                                                QueueEntry(
                                                    videoId = item.videoId,
                                                    title = item.title,
                                                    artist = item.artist,
                                                    durationSec = item.durationSec,
                                                    thumbnailUrl = item.thumbnailUrl,
                                                ),
                                            )
                                        },
                                        contentBackground = baseBackgroundColor,
                                    ) {
                                        SpotifySearchTrackRow(
                                            title = item.title,
                                            artist = item.artist,
                                            thumbnailUrl = item.thumbnailUrl,
                                            isActive = uiState.currentTrack?.id == trackId,
                                            isResolving = uiState.resolvingVideoId == item.videoId,
                                            onClick = {
                                                focusManager.clearFocus()
                                                onYouTubeItemClick(item)
                                            },
                                            onAddClick = {
                                                pendingPlaylistTrack = SavedTrack(
                                                    videoId = item.videoId,
                                                    title = cleanHomeDisplayTitle(item.title, item.artist),
                                                    artist = item.artist,
                                                    durationSec = item.durationSec,
                                                    thumbnailUrl = item.thumbnailUrl,
                                                    addedAtMs = System.currentTimeMillis(),
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    uiState.hasSearchedCatalog && !uiState.isSearchingCatalog && query.isNotBlank() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.search_empty_results),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.58f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    query.isBlank() && uiState.recentTracks.isNotEmpty() -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 6.dp, bottom = bottomContentPadding),
                        ) {
                            item(key = "recent_search_header") {
                                Text(
                                    text = stringResource(R.string.search_recent_title),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 6.dp,
                                        bottom = 8.dp,
                                    ),
                                )
                            }

                            items(
                                items = uiState.recentTracks.take(20),
                                key = { saved -> "recent_search_${saved.videoId}" },
                            ) { saved ->
                                val trackId = YouTubeMusicParser.toStableNegativeTrackId(saved.videoId)
                                SwipeToQueueRow(
                                    onAddToQueue = {
                                        onAddToQueue(
                                            QueueEntry(
                                                videoId = saved.videoId,
                                                title = saved.title,
                                                artist = saved.artist,
                                                durationSec = saved.durationSec,
                                                thumbnailUrl = saved.thumbnailUrl,
                                            ),
                                        )
                                    },
                                    contentBackground = baseBackgroundColor,
                                ) {
                                    SpotifySearchTrackRow(
                                        title = saved.title,
                                        artist = saved.artist,
                                        thumbnailUrl = saved.thumbnailUrl,
                                        isActive = uiState.currentTrack?.id == trackId,
                                        isResolving = uiState.resolvingVideoId == saved.videoId,
                                        onClick = {
                                            focusManager.clearFocus()
                                            onPlaySavedTrack(saved)
                                        },
                                        onAddClick = { pendingPlaylistTrack = saved },
                                        onRemoveClick = { onRemoveRecentTrack(saved.videoId) },
                                    )
                                }
                            }

                            item(key = "clear_recent_searches") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 18.dp, bottom = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .border(
                                                width = 1.dp,
                                                color = Color.White.copy(alpha = 0.36f),
                                                shape = CircleShape,
                                            )
                                            .clickable(onClick = onClearHistory)
                                            .padding(horizontal = 22.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.search_clear_recent),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.youtube_input_label),
                                fontSize = 14.sp,
                                color = Color.White.copy(alpha = 0.45f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}
