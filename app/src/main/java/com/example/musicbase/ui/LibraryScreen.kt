package com.example.musicbase.ui

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.example.musicbase.R
import com.example.musicbase.data.library.SavedTrack
import com.example.musicbase.data.youtube.YouTubeHomeSection
import com.example.musicbase.data.youtube.YouTubeMusicParser
import com.example.musicbase.data.youtube.YouTubeSearchItem
import com.example.musicbase.player.PlayerUiState
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.util.Calendar

private data class MoodChipItem(
    val id: String,
    val labelRes: Int,
    val query: String,
)

private data class BrowseGenreCard(
    val labelRes: Int,
    val query: String,
    val accent: Color,
)

private val HomeMoodChips = listOf(
    MoodChipItem("relax", R.string.mood_relax, "akustik santai indonesia official music video"),
    MoodChipItem("feel_good", R.string.mood_feel_good, "pop indonesia ceria official music video"),
    MoodChipItem("commute", R.string.mood_commute, "indie indonesia official music video"),
    MoodChipItem("energize", R.string.mood_energize, "pop song upbeat official music video vevo"),
    MoodChipItem("pop_id", R.string.mood_pop_id, "pop indonesia official music video"),
    MoodChipItem("indie", R.string.mood_indie, "indie indonesia official music video"),
)

private val BrowseGenres = listOf(
    BrowseGenreCard(R.string.mood_pop_id, "pop indonesia official music video", Color(0xFF7B3E19)),
    BrowseGenreCard(R.string.mood_indie, "indie indonesia official music video", Color(0xFF1E5159)),
    BrowseGenreCard(R.string.mood_acoustic, "akustik indonesia official music video", Color(0xFF3E4E2C)),
    BrowseGenreCard(R.string.mood_global, "pop song official music video vevo", Color(0xFF4A2E6B)),
    BrowseGenreCard(R.string.mood_rock, "rock indonesia official music video", Color(0xFF6B2632)),
    BrowseGenreCard(R.string.mood_lofi, "lofi chill beats music", Color(0xFF233B5D)),
)

private val NavDestinations = listOf(
    FloatingNavDestination(R.string.nav_home, R.drawable.ic_home),
    FloatingNavDestination(R.string.nav_search, R.drawable.ic_search),
    FloatingNavDestination(R.string.nav_library, R.drawable.ic_library_music),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: PlayerUiState,
    onRetryHome: () -> Unit,
    onSelectMood: (moodId: String, moodTitle: String, query: String?) -> Unit,
    onSearchCatalog: (String) -> Unit,
    onClearSearch: () -> Unit,
    onYouTubeItemClick: (YouTubeSearchItem) -> Unit,
    onPlaySavedTrack: (SavedTrack) -> Unit,
    onToggleLikeCurrent: () -> Unit,
    onToggleLikeSavedTrack: (SavedTrack) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (playlistId: String, track: SavedTrack) -> Unit,
    onRemoveTrackFromPlaylist: (playlistId: String, videoId: String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var selectedNav by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isNavCollapsed by rememberSaveable { mutableStateOf(false) }
    var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onConfirm = onCreatePlaylist,
            onDismiss = { showCreatePlaylistDialog = false },
        )
    }

    val activeTrack = uiState.currentTrack
    val bottomScrollPadding = if (activeTrack != null) 224.dp else 108.dp
    val backgroundColor = MaterialTheme.colorScheme.background

    // Ambient warm top glow on Beranda matching the active track / hero cover
    val ambientSeedUri = remember(activeTrack?.artworkUri, uiState.recentTracks, uiState.homeSections) {
        activeTrack?.artworkUri
            ?: uiState.recentTracks.firstOrNull()?.thumbnailUrl?.let(Uri::parse)
            ?: uiState.homeSections.firstOrNull()?.items?.firstOrNull()?.thumbnailUrl?.let(Uri::parse)
    }
    val rawAmbient = rememberArtworkDominantColor(
        uri = ambientSeedUri,
        fallback = Color(0xFF4F3B30),
    )
    val ambientColor by animateColorAsState(
        targetValue = rawAmbient,
        animationSpec = tween(600),
        label = "home_ambient_glow",
    )

    val contentBackdrop = rememberLayerBackdrop {
        drawRect(backgroundColor)
        drawContent()
    }

    val density = LocalDensity.current
    val collapseThresholdPx = remember(density) { with(density) { 28.dp.toPx() } }
    val expandThresholdPx = remember(density) { with(density) { 16.dp.toPx() } }

    val nestedScrollConnection = remember(collapseThresholdPx, expandThresholdPx) {
        var scrollAccumulator = 0f
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy == 0f) return Offset.Zero
                if ((scrollAccumulator > 0f && dy < 0f) || (scrollAccumulator < 0f && dy > 0f)) {
                    scrollAccumulator = 0f
                }
                scrollAccumulator += dy
                if (scrollAccumulator < -collapseThresholdPx && !isNavCollapsed) {
                    isNavCollapsed = true
                    scrollAccumulator = 0f
                } else if (scrollAccumulator > expandThresholdPx && isNavCollapsed) {
                    isNavCollapsed = false
                    scrollAccumulator = 0f
                }
                return Offset.Zero
            }
        }
    }

    val morphProgress by animateFloatAsState(
        targetValue = if (isNavCollapsed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.84f,
            stiffness = 340f,
        ),
        label = "liquid_dock_morph",
    )
    val safeMorph = morphProgress.coerceIn(0f, 1f)

    Scaffold(
        containerColor = backgroundColor,
        topBar = {
            if (selectedNav != 0) {
                val topBarTitle = if (selectedNav == 1) {
                    stringResource(R.string.nav_search)
                } else {
                    stringResource(R.string.screen_library)
                }
                TopAppBar(
                    title = {
                        Text(
                            text = topBarTitle,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    },
                    actions = {
                        if (selectedNav == 2) {
                            IconButton(
                                onClick = { showCreatePlaylistDialog = true },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_add),
                                    contentDescription = stringResource(R.string.cd_create_playlist),
                                    tint = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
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
                        containerColor = backgroundColor,
                    ),
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = if (selectedNav == 0) 0.dp else innerPadding.calculateTopPadding()),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(nestedScrollConnection)
                    .layerBackdrop(contentBackdrop),
            ) {
                when (selectedNav) {
                    0 -> HomeTabContent(
                        uiState = uiState,
                        ambientColor = ambientColor,
                        baseBackgroundColor = backgroundColor,
                        bottomContentPadding = bottomScrollPadding,
                        onOpenHistory = {
                            selectedNav = 2
                            isNavCollapsed = false
                        },
                        onOpenSettings = onOpenSettings,
                        onRetryHome = onRetryHome,
                        onSelectMood = onSelectMood,
                        onPlaySavedTrack = onPlaySavedTrack,
                        onYouTubeItemClick = onYouTubeItemClick,
                    )

                    1 -> SearchTabContent(
                        query = searchQuery,
                        bottomContentPadding = bottomScrollPadding,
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

                    else -> KoleksiTabContent(
                        uiState = uiState,
                        bottomContentPadding = bottomScrollPadding,
                        onPlaySavedTrack = onPlaySavedTrack,
                        onToggleLikeTrack = onToggleLikeSavedTrack,
                        onCreatePlaylist = onCreatePlaylist,
                        onDeletePlaylist = onDeletePlaylist,
                        onAddTrackToPlaylist = onAddTrackToPlaylist,
                        onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                        onSearchArtist = { artistName ->
                            searchQuery = artistName
                            selectedNav = 1
                            isNavCollapsed = false
                            onSearchCatalog(artistName)
                        },
                        onOpenCreateDialogExternal = { showCreatePlaylistDialog = true },
                    )
                }
            }

            // Soft bottom scrim smoothly scales height with the continuous morph
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(
                        if (activeTrack != null) {
                            lerp(210.dp, 108.dp, safeMorph)
                        } else {
                            lerp(112.dp, 100.dp, safeMorph)
                        },
                    )
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                backgroundColor.copy(alpha = 0.65f),
                            ),
                        ),
                    ),
            )

            // Continuous Spring Morphing Floating Liquid Glass Dock
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                val totalWidth = maxWidth
                val collapsedCircleSize = 60.dp
                val dockGap = 10.dp
                val navWidth = lerp(totalWidth, collapsedCircleSize, safeMorph)
                val miniTargetCollapsedWidth = (totalWidth - collapsedCircleSize - dockGap)
                    .coerceAtLeast(160.dp)
                val miniWidth = lerp(totalWidth, miniTargetCollapsedWidth, safeMorph)
                val miniBottomPad = lerp(74.dp, 0.dp, safeMorph)
                val shuffleBottomPad = lerp(148.dp, 8.dp, safeMorph)
                val shuffleAlpha = (1f - safeMorph * 1.7f).coerceIn(0f, 1f)
                val dockHeight = if (activeTrack != null) {
                    lerp(194.dp, collapsedCircleSize, safeMorph)
                } else {
                    lerp(64.dp, collapsedCircleSize, safeMorph)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(dockHeight),
                ) {
                    if (activeTrack != null && shuffleAlpha > 0.02f) {
                        FloatingGlassCircleButton(
                            backdrop = contentBackdrop,
                            iconRes = R.drawable.ic_shuffle,
                            contentDescription = stringResource(
                                if (uiState.isShuffleEnabled) {
                                    R.string.cd_shuffle_on
                                } else {
                                    R.string.cd_shuffle_off
                                },
                            ),
                            isActive = uiState.isShuffleEnabled,
                            onClick = onToggleShuffle,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = shuffleBottomPad)
                                .graphicsLayer {
                                    alpha = shuffleAlpha
                                    val s = 0.65f + 0.35f * shuffleAlpha
                                    scaleX = s
                                    scaleY = s
                                },
                        )
                    }

                    if (activeTrack != null) {
                        FloatingLiquidGlassMiniPlayer(
                            backdrop = contentBackdrop,
                            track = activeTrack,
                            isPlaying = uiState.isPlaying,
                            isLiked = uiState.isCurrentTrackLiked,
                            positionMs = uiState.positionMs,
                            durationMs = uiState.durationMs,
                            collapseProgress = safeMorph,
                            onToggleLike = onToggleLikeCurrent,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipNext = onSkipNext,
                            onClick = onOpenNowPlaying,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = miniBottomPad)
                                .width(miniWidth),
                        )
                    }

                    MorphingLiquidGlassNavBar(
                        backdrop = contentBackdrop,
                        destinations = NavDestinations,
                        selectedIndex = selectedNav,
                        collapseProgress = safeMorph,
                        onSelect = { index ->
                            selectedNav = index
                            isNavCollapsed = false
                        },
                        onExpand = { isNavCollapsed = false },
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .width(navWidth),
                    )
                }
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
    ambientColor: Color,
    baseBackgroundColor: Color,
    bottomContentPadding: Dp,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryHome: () -> Unit,
    onSelectMood: (moodId: String, moodTitle: String, query: String?) -> Unit,
    onPlaySavedTrack: (SavedTrack) -> Unit,
    onYouTubeItemClick: (YouTubeSearchItem) -> Unit,
) {
    // Merge all available tracks once so the 2x3 quick grid & 3x3 Speed dial are instantly filled
    val combinedQuickItems = remember(uiState.recentTracks, uiState.homeSections) {
        val seen = HashSet<String>()
        buildList {
            uiState.recentTracks.forEach { saved ->
                if (seen.add(saved.videoId)) {
                    add(
                        YouTubeSearchItem(
                            videoId = saved.videoId,
                            title = saved.title,
                            artist = saved.artist,
                            durationText = "",
                            durationSec = saved.durationSec,
                            thumbnailUrl = saved.thumbnailUrl,
                        ),
                    )
                }
            }
            uiState.homeSections.forEach { section ->
                section.items.forEach { item ->
                    if (seen.add(item.videoId)) {
                        add(item)
                    }
                }
            }
        }
    }

    val quickSix = combinedQuickItems.take(6)
    val speedDialNine = remember(uiState.homeSections, combinedQuickItems) {
        val firstSectionItems = uiState.homeSections.firstOrNull()?.items.orEmpty()
        if (firstSectionItems.size >= 9) {
            firstSectionItems.take(9)
        } else {
            val seen = HashSet<String>()
            buildList {
                firstSectionItems.forEach { if (seen.add(it.videoId)) add(it) }
                combinedQuickItems.forEach { if (seen.add(it.videoId)) add(it) }
            }.take(9)
        }
    }

    val topAmbient = lerpColor(ambientColor, Color(0xFF2C231E), 0.25f)
    val midAmbient = lerpColor(ambientColor, baseBackgroundColor, 0.72f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to topAmbient,
                        0.36f to midAmbient,
                        0.72f to baseBackgroundColor,
                        1.0f to baseBackgroundColor,
                    ),
                ),
            ),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomContentPadding),
        ) {
            // Top Bar + Bold Greeting (exact layout of gDPmjf93Xd.jpg, no search bar!)
            item(key = "home_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.nav_home),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFEDE6E1),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = onOpenHistory,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_history),
                                contentDescription = stringResource(R.string.cd_open_history),
                                tint = Color(0xFFEAE2DC),
                                modifier = Modifier.size(23.dp),
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = stringResource(R.string.cd_open_settings),
                                tint = Color(0xFFEAE2DC),
                                modifier = Modifier.size(23.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = greetingText(),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = Color.White,
                    )
                }
            }

            // 2-column x 3-row quick-access frosted glass cards (6 tracks)
            if (quickSix.isNotEmpty()) {
                item(key = "home_quick_grid") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        quickSix.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEach { item ->
                                    val trackId = YouTubeMusicParser.toStableNegativeTrackId(item.videoId)
                                    QuickGlassTrackCard(
                                        item = item,
                                        isActive = uiState.currentTrack?.id == trackId,
                                        isResolving = uiState.resolvingVideoId == item.videoId,
                                        onClick = { onYouTubeItemClick(item) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            // Capsule translucent mood chips ("Relax", "Feel good", "Commute", "Energize", ...)
            item(key = "home_mood_chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items = HomeMoodChips, key = { it.id }) { chip ->
                        val label = stringResource(chip.labelRes)
                        val selected = uiState.selectedMoodId == chip.id
                        GlassMoodPill(
                            label = label,
                            selected = selected,
                            onClick = { onSelectMood(chip.id, label, chip.query) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (uiState.isLoadingHome) {
                item(key = "home_mood_loading") {
                    LinearProgressIndicator(
                        color = Color.White.copy(alpha = 0.85f),
                        trackColor = Color.White.copy(alpha = 0.14f),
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

            if (uiState.homeErrorMessage != null && uiState.homeSections.isEmpty()) {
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
            } else {
                // "Speed dial" 3x3 square artwork grid (exact match to gDPmjf93Xd.jpg)
                if (speedDialNine.isNotEmpty()) {
                    item(key = "home_speed_dial_header") {
                        val dialTitle = if (uiState.selectedMoodId == "all") {
                            stringResource(R.string.home_speed_dial)
                        } else {
                            uiState.homeSections.firstOrNull()?.title
                                ?: stringResource(R.string.home_speed_dial)
                        }
                        Text(
                            text = dialTitle,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }

                    item(key = "home_speed_dial_grid") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            speedDialNine.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    rowItems.forEach { item ->
                                        val trackId = YouTubeMusicParser.toStableNegativeTrackId(item.videoId)
                                        SpeedDialGridTile(
                                            item = item,
                                            isActive = uiState.currentTrack?.id == trackId,
                                            isResolving = uiState.resolvingVideoId == item.videoId,
                                            onClick = { onYouTubeItemClick(item) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(22.dp))
                    }
                }

                // "Lanjutkan mendengarkan" horizontal shelf
                if (uiState.recentTracks.isNotEmpty()) {
                    item(key = "home_continue_listening") {
                        SectionHeader(title = stringResource(R.string.home_continue_listening))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(
                                items = uiState.recentTracks.take(10),
                                key = { track -> "continue_${track.videoId}" },
                            ) { track ->
                                val trackId = YouTubeMusicParser.toStableNegativeTrackId(track.videoId)
                                TrackSquareCard(
                                    title = track.title,
                                    subtitle = track.artist,
                                    artworkUri = Uri.parse(track.thumbnailUrl),
                                    isActive = uiState.currentTrack?.id == trackId,
                                    isResolving = uiState.resolvingVideoId == track.videoId,
                                    onClick = { onPlaySavedTrack(track) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }

                // 2-line editorial session banner ("Nikmati sesi berdasarkan seleramu" / "Mulai mendengarkan")
                val remainingSections = uiState.homeSections.drop(1)
                if (remainingSections.isNotEmpty()) {
                    item(key = "home_editorial_session") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.home_session_eyebrow),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.greeting_headline),
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    remainingSections.forEach { section ->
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
    }
}

@Composable
private fun QuickGlassTrackCard(
    item: YouTubeSearchItem,
    isActive: Boolean,
    isResolving: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .height(58.dp)
            .clip(cardShape)
            .background(
                if (isActive) {
                    Color.White.copy(alpha = 0.18f)
                } else {
                    Color.White.copy(alpha = 0.09f)
                },
            )
            .border(
                width = 0.85.dp,
                color = Color.White.copy(alpha = if (isActive) 0.34f else 0.16f),
                shape = cardShape,
            )
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(58.dp)) {
            ArtworkImage(
                uri = Uri.parse(item.thumbnailUrl),
                contentDescription = item.title,
                cornerRadius = 0.dp,
                placeholderIconSize = 20.dp,
                modifier = Modifier.fillMaxSize(),
            )
            if (isResolving) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x88000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Text(
            text = item.title,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) MaterialTheme.colorScheme.primary else Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
        )
    }
}

@Composable
private fun GlassMoodPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(
                if (selected) Color.White else Color.White.copy(alpha = 0.08f),
            )
            .border(
                width = 1.dp,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.32f),
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Color(0xFF0C0E13) else Color.White,
            maxLines = 1,
        )
    }
}

@Composable
private fun SpeedDialGridTile(
    item: YouTubeSearchItem,
    isActive: Boolean,
    isResolving: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            ArtworkImage(
                uri = Uri.parse(item.thumbnailUrl),
                contentDescription = item.title,
                cornerRadius = 14.dp,
                placeholderIconSize = 28.dp,
                modifier = Modifier.fillMaxSize(),
            )
            if (isResolving) {
                Surface(
                    color = Color(0x99000000),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = item.title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) MaterialTheme.colorScheme.primary else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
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
    bottomContentPadding: Dp,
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
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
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
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = bottomContentPadding,
                    ),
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
