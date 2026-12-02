package com.example.musicbase.ui

import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.musicbase.R
import com.example.musicbase.data.Track
import com.example.musicbase.data.youtube.YouTubeHomeSection
import com.example.musicbase.data.youtube.YouTubeMusicParser
import com.example.musicbase.data.youtube.YouTubeSearchItem
import com.example.musicbase.player.PlayerUiState
import com.example.musicbase.player.formatDuration
import java.util.Calendar

private data class MoodChipItem(
    val id: String,
    val labelRes: Int,
    val query: String?,
)

private data class BrowseGenreCard(
    val labelRes: Int,
    val query: String,
    val accent: Color,
)

private val HomeMoodChips = listOf(
    MoodChipItem("all", R.string.mood_all, null),
    MoodChipItem("pop_id", R.string.mood_pop_id, "pop indonesia official music video"),
    MoodChipItem("indie", R.string.mood_indie, "indie indonesia official music video"),
    MoodChipItem("acoustic", R.string.mood_acoustic, "akustik indonesia official music video"),
    MoodChipItem("global", R.string.mood_global, "pop song official music video vevo"),
    MoodChipItem("rock", R.string.mood_rock, "rock indonesia official music video"),
)

private val BrowseGenres = listOf(
    BrowseGenreCard(R.string.mood_pop_id, "pop indonesia official music video", Color(0xFF7B3E19)),
    BrowseGenreCard(R.string.mood_indie, "indie indonesia official music video", Color(0xFF1E5159)),
    BrowseGenreCard(R.string.mood_acoustic, "akustik indonesia official music video", Color(0xFF3E4E2C)),
    BrowseGenreCard(R.string.mood_global, "pop song official music video vevo", Color(0xFF4A2E6B)),
    BrowseGenreCard(R.string.mood_rock, "rock indonesia official music video", Color(0xFF6B2632)),
    BrowseGenreCard(R.string.mood_lofi, "lofi chill beats music", Color(0xFF233B5D)),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: PlayerUiState,
    hasAudioPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onReloadTracks: () -> Unit,
    onRetryHome: () -> Unit,
    onSelectMood: (moodId: String, moodTitle: String, query: String?) -> Unit,
    onTrackClick: (Int) -> Unit,
    onSearchCatalog: (String) -> Unit,
    onClearSearch: () -> Unit,
    onYouTubeItemClick: (YouTubeSearchItem) -> Unit,
    onOnlineTrackClick: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var selectedNav by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val topBarTitle = when (selectedNav) {
        0 -> greetingText()
        1 -> stringResource(R.string.nav_search)
        else -> stringResource(R.string.nav_library)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = topBarTitle,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                },
                actions = {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.cd_open_settings),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                val activeTrack = uiState.currentTrack
                if (activeTrack != null) {
                    MiniPlayer(
                        track = activeTrack,
                        isPlaying = uiState.isPlaying,
                        onTogglePlayPause = onTogglePlayPause,
                        onClick = onOpenNowPlaying,
                    )
                }
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    val itemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.background,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    NavigationBarItem(
                        selected = selectedNav == 0,
                        onClick = { selectedNav = 0 },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_home),
                                contentDescription = stringResource(R.string.nav_home),
                            )
                        },
                        label = { Text(text = stringResource(R.string.nav_home)) },
                        colors = itemColors,
                    )
                    NavigationBarItem(
                        selected = selectedNav == 1,
                        onClick = { selectedNav = 1 },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_search),
                                contentDescription = stringResource(R.string.nav_search),
                            )
                        },
                        label = { Text(text = stringResource(R.string.nav_search)) },
                        colors = itemColors,
                    )
                    NavigationBarItem(
                        selected = selectedNav == 2,
                        onClick = { selectedNav = 2 },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_library_music),
                                contentDescription = stringResource(R.string.nav_library),
                            )
                        },
                        label = { Text(text = stringResource(R.string.nav_library)) },
                        colors = itemColors,
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedNav) {
                0 -> HomeTabContent(
                    uiState = uiState,
                    hasAudioPermission = hasAudioPermission,
                    onOpenSearchTab = { selectedNav = 1 },
                    onOpenLibraryTab = { selectedNav = 2 },
                    onRequestPermissions = onRequestPermissions,
                    onRetryHome = onRetryHome,
                    onSelectMood = onSelectMood,
                    onLocalTrackClick = onTrackClick,
                    onOnlineTrackClick = onOnlineTrackClick,
                    onYouTubeItemClick = onYouTubeItemClick,
                )

                1 -> SearchTabContent(
                    query = searchQuery,
                    onQueryChange = {
                        searchQuery = it
                        if (it.isBlank()) onClearSearch()
                    },
                    onSearchSubmit = { onSearchCatalog(searchQuery) },
                    onGenreClick = { genreQuery ->
                        searchQuery = genreQuery
                        onSearchCatalog(genreQuery)
                    },
                    onClear = {
                        searchQuery = ""
                        onClearSearch()
                    },
                    uiState = uiState,
                    onYouTubeItemClick = onYouTubeItemClick,
                )

                else -> PustakaTabContent(
                    uiState = uiState,
                    hasAudioPermission = hasAudioPermission,
                    onRequestPermissions = onRequestPermissions,
                    onOpenAppSettings = onOpenAppSettings,
                    onReloadTracks = onReloadTracks,
                    onLocalTrackClick = onTrackClick,
                    onOnlineTrackClick = onOnlineTrackClick,
                )
            }
        }
    }
}

@Composable
private fun greetingText(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val resId = when (hour) {
        in 4..10 -> R.string.greeting_morning
        in 11..14 -> R.string.greeting_afternoon
        in 15..18 -> R.string.greeting_evening
        else -> R.string.greeting_night
    }
    return stringResource(resId)
}

@Composable
private fun HomeTabContent(
    uiState: PlayerUiState,
    hasAudioPermission: Boolean,
    onOpenSearchTab: () -> Unit,
    onOpenLibraryTab: () -> Unit,
    onRequestPermissions: () -> Unit,
    onRetryHome: () -> Unit,
    onSelectMood: (moodId: String, moodTitle: String, query: String?) -> Unit,
    onLocalTrackClick: (Int) -> Unit,
    onOnlineTrackClick: (Int) -> Unit,
    onYouTubeItemClick: (YouTubeSearchItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "home_search_pill") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clickable(onClick = onOpenSearchTab),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.home_search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        item(key = "home_mood_chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items = HomeMoodChips, key = { it.id }) { chip ->
                    val label = stringResource(chip.labelRes)
                    val selected = uiState.selectedMoodId == chip.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectMood(chip.id, label, chip.query) },
                        label = { Text(text = label) },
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

        if (uiState.isSearchingOnline && uiState.resolvingVideoId == null) {
            item(key = "home_resolving_bar") {
                LinearProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }

        val onlineError = uiState.onlineErrorMessage
        if (onlineError != null) {
            item(key = "home_online_error") {
                ErrorBanner(
                    message = onlineError,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }

        if (uiState.tracks.isNotEmpty()) {
            item(key = "home_local_shelf") {
                SectionHeader(
                    title = stringResource(R.string.home_section_local),
                    actionText = stringResource(R.string.home_see_all),
                    onActionClick = onOpenLibraryTab,
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val preview = uiState.tracks.take(12)
                    itemsIndexed(
                        items = preview,
                        key = { _, track -> "local_${track.id}" },
                    ) { index, track ->
                        TrackSquareCard(
                            title = track.title,
                            subtitle = track.artist,
                            artworkUri = track.artworkUri,
                            isActive = uiState.currentTrack?.id == track.id,
                            isResolving = false,
                            onClick = { onLocalTrackClick(index) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        if (uiState.onlineTracks.isNotEmpty()) {
            item(key = "home_recent_shelf") {
                SectionHeader(title = stringResource(R.string.home_section_recent))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(
                        items = uiState.onlineTracks.take(10),
                        key = { _, track -> "recent_${track.id}" },
                    ) { index, track ->
                        TrackSquareCard(
                            title = track.title,
                            subtitle = track.artist,
                            artworkUri = track.artworkUri,
                            isActive = uiState.currentTrack?.id == track.id,
                            isResolving = false,
                            onClick = { onOnlineTrackClick(index) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        when {
            uiState.isLoadingHome && uiState.homeSections.isEmpty() -> {
                item(key = "home_loading") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.home_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            uiState.homeErrorMessage != null && uiState.homeSections.isEmpty() -> {
                item(key = "home_error") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = uiState.homeErrorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onRetryHome,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(text = stringResource(R.string.action_retry))
                        }
                    }
                }
            }

            else -> {
                if (uiState.isLoadingHome) {
                    item(key = "home_mood_loading") {
                        LinearProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }

                uiState.homeSections.forEachIndexed { sectionIndex, section ->
                    if (sectionIndex == 0) {
                        item(key = "section_header_${section.id}") {
                            SectionHeader(title = section.title)
                        }
                        items(
                            items = section.items,
                            key = { item -> "quick_${section.id}_${item.videoId}" },
                        ) { item ->
                            val trackId = YouTubeMusicParser.toStableNegativeTrackId(item.videoId)
                            YouTubeTrackRow(
                                item = item,
                                isActive = uiState.currentTrack?.id == trackId,
                                isResolving = uiState.resolvingVideoId == item.videoId,
                                onClick = { onYouTubeItemClick(item) },
                            )
                        }
                        item(key = "section_spacer_${section.id}") {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    } else {
                        item(key = "carousel_${section.id}") {
                            HomeCarouselSection(
                                section = section,
                                activeTrackId = uiState.currentTrack?.id,
                                resolvingVideoId = uiState.resolvingVideoId,
                                onItemClick = onYouTubeItemClick,
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                        }
                    }
                }
            }
        }

        if (!hasAudioPermission) {
            item(key = "home_local_prompt") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.home_local_banner_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.home_local_banner_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        OutlinedButton(
                            onClick = onRequestPermissions,
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                        ) {
                            Text(text = stringResource(R.string.permission_grant))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeCarouselSection(
    section: YouTubeHomeSection,
    activeTrackId: Long?,
    resolvingVideoId: String?,
    onItemClick: (YouTubeSearchItem) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(title = section.title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = section.items,
                key = { item -> "${section.id}_${item.videoId}" },
            ) { item ->
                val trackId = YouTubeMusicParser.toStableNegativeTrackId(item.videoId)
                TrackSquareCard(
                    title = item.title,
                    subtitle = item.artist,
                    artworkUri = Uri.parse(item.thumbnailUrl),
                    isActive = activeTrackId == trackId,
                    isResolving = resolvingVideoId == item.videoId,
                    onClick = { onItemClick(item) },
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        if (actionText != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun TrackSquareCard(
    title: String,
    subtitle: String,
    artworkUri: Uri?,
    isActive: Boolean,
    isResolving: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(142.dp)
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.size(142.dp)) {
            ArtworkImage(
                uri = artworkUri,
                contentDescription = title,
                cornerRadius = 12.dp,
                placeholderIconSize = 36.dp,
                modifier = Modifier.fillMaxSize(),
            )
            if (isResolving) {
                Surface(
                    color = Color(0x99000000),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onBackground
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun YouTubeTrackRow(
    item: YouTubeSearchItem,
    isActive: Boolean,
    isResolving: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 66.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(
            uri = Uri.parse(item.thumbnailUrl),
            contentDescription = item.title,
            cornerRadius = 8.dp,
            placeholderIconSize = 22.dp,
            modifier = Modifier.size(50.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onBackground
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        if (isResolving) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
            )
        } else if (item.durationText.isNotBlank()) {
            Text(
                text = item.durationText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SearchTabContent(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onGenreClick: (String) -> Unit,
    onClear: () -> Unit,
    uiState: PlayerUiState,
    onYouTubeItemClick: (YouTubeSearchItem) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text(text = stringResource(R.string.youtube_input_label)) },
                placeholder = { Text(text = stringResource(R.string.youtube_input_placeholder)) },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = onClear) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = stringResource(R.string.cd_clear_search),
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (query.isNotBlank()) onSearchSubmit()
                    },
                ),
                modifier = Modifier.weight(1f),
            )
            if (query.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onSearchSubmit,
                    enabled = !uiState.isSearchingCatalog && !uiState.isSearchingOnline,
                    modifier = Modifier.defaultMinSize(minHeight = 52.dp),
                ) {
                    Text(text = stringResource(R.string.search_action_go))
                }
            }
        }

        if (uiState.isSearchingCatalog || uiState.isSearchingOnline) {
            LinearProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )
        }

        val error = uiState.onlineErrorMessage
        if (error != null) {
            ErrorBanner(
                message = error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        when {
            uiState.searchResults.isNotEmpty() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    item(key = "search_results_header") {
                        SectionHeader(title = stringResource(R.string.search_results_header))
                    }
                    items(
                        items = uiState.searchResults,
                        key = { item -> "search_${item.videoId}" },
                    ) { item ->
                        val trackId = YouTubeMusicParser.toStableNegativeTrackId(item.videoId)
                        YouTubeTrackRow(
                            item = item,
                            isActive = uiState.currentTrack?.id == trackId,
                            isResolving = uiState.resolvingVideoId == item.videoId,
                            onClick = { onYouTubeItemClick(item) },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }

            uiState.hasSearchedCatalog && !uiState.isSearchingCatalog -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.search_empty_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "browse_title") {
                        Text(
                            text = stringResource(R.string.search_browse_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    items(
                        items = BrowseGenres.chunked(2),
                        key = { row -> row.joinToString("_") { it.labelRes.toString() } },
                    ) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { card ->
                                Surface(
                                    color = card.accent,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(78.dp)
                                        .clickable { onGenreClick(card.query) },
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(14.dp),
                                        contentAlignment = Alignment.BottomStart,
                                    ) {
                                        Text(
                                            text = stringResource(card.labelRes),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PustakaTabContent(
    uiState: PlayerUiState,
    hasAudioPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onReloadTracks: () -> Unit,
    onLocalTrackClick: (Int) -> Unit,
    onOnlineTrackClick: (Int) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        if (uiState.onlineTracks.isNotEmpty()) {
            item(key = "pustaka_recent_header") {
                SectionHeader(title = stringResource(R.string.youtube_recent_header))
            }
            itemsIndexed(
                items = uiState.onlineTracks,
                key = { _, track -> "pustaka_online_${track.id}" },
            ) { index, track ->
                TrackRow(
                    track = track,
                    isActive = uiState.currentTrack?.id == track.id,
                    subtitleExtra = uiState.onlineQualityByTrackId[track.id],
                    onClick = { onOnlineTrackClick(index) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            item(key = "pustaka_recent_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        item(key = "pustaka_local_header") {
            SectionHeader(
                title = stringResource(R.string.home_section_local),
                actionText = if (hasAudioPermission) stringResource(R.string.action_reload) else null,
                onActionClick = if (hasAudioPermission) onReloadTracks else null,
            )
        }

        when {
            !hasAudioPermission -> {
                item(key = "pustaka_permission") {
                    PermissionDeniedState(
                        onGrantClick = onRequestPermissions,
                        onOpenSettingsClick = onOpenAppSettings,
                    )
                }
            }

            uiState.isLoading -> {
                item(key = "pustaka_loading") {
                    LoadingState()
                }
            }

            uiState.errorMessage != null -> {
                item(key = "pustaka_error") {
                    ErrorState(
                        message = uiState.errorMessage,
                        onRetryClick = onReloadTracks,
                    )
                }
            }

            uiState.tracks.isEmpty() -> {
                item(key = "pustaka_empty") {
                    EmptyLibraryState(onReloadClick = onReloadTracks)
                }
            }

            else -> {
                itemsIndexed(
                    items = uiState.tracks,
                    key = { _, track -> "pustaka_local_${track.id}" },
                ) { index, track ->
                    TrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.id == track.id,
                        subtitleExtra = null,
                        onClick = { onLocalTrackClick(index) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun TrackRow(
    track: Track,
    isActive: Boolean,
    subtitleExtra: String?,
    onClick: () -> Unit,
) {
    val subtitle = if (!subtitleExtra.isNullOrBlank()) {
        "${track.artist} · $subtitleExtra"
    } else {
        track.artist
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(
            uri = track.artworkUri,
            contentDescription = track.title,
            cornerRadius = 8.dp,
            placeholderIconSize = 22.dp,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onBackground
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = formatDuration(track.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MiniPlayer(
    track: Track,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .clickable(
                        onClickLabel = stringResource(R.string.cd_mini_player),
                        onClick = onClick,
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtworkImage(
                    uri = track.artworkUri,
                    contentDescription = track.title,
                    cornerRadius = 6.dp,
                    placeholderIconSize = 20.dp,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(
                            if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                        ),
                        contentDescription = stringResource(
                            if (isPlaying) R.string.cd_pause else R.string.cd_play,
                        ),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionDeniedState(
    onGrantClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.permission_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.permission_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onGrantClick,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(text = stringResource(R.string.permission_grant))
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenSettingsClick,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(text = stringResource(R.string.permission_open_settings))
        }
    }
}

@Composable
private fun LoadingState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.loading_library),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyLibraryState(
    onReloadClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.empty_library_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_library_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(
            onClick = onReloadClick,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(text = stringResource(R.string.action_reload))
        }
    }
}

@Composable
private fun ErrorState(
    message: String,
    onRetryClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onRetryClick,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(text = stringResource(R.string.action_retry))
        }
    }
}
