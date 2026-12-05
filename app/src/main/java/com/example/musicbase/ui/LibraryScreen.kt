package com.example.musicbase.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.musicbase.data.youtube.YouTubeCollectionItem
import com.example.musicbase.data.youtube.YouTubeHomeSection
import com.example.musicbase.data.youtube.YouTubeMusicParser
import com.example.musicbase.data.youtube.YouTubeSearchItem
import com.example.musicbase.player.PlayerUiState
import com.example.musicbase.player.SearchFilter
import com.example.musicbase.player.QueueEntry
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.util.Calendar
import kotlinx.coroutines.delay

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
    FloatingNavDestination(R.string.nav_you, R.drawable.ic_person),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: PlayerUiState,
    onRetryHome: () -> Unit,
    onSelectMood: (moodId: String, moodTitle: String, query: String?) -> Unit,
    onSearchQueryTyping: (String) -> Unit,
    onSearchCatalog: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSearchFilterChange: (SearchFilter) -> Unit,
    onYouTubeItemClick: (YouTubeSearchItem) -> Unit,
    onSearchCollectionClick: (YouTubeCollectionItem) -> Unit,
    onCloseSearchCollection: () -> Unit,
    onPlaySearchCollectionTrack: (YouTubeSearchItem) -> Unit,
    onShuffleSearchCollection: () -> Unit,
    onPlatformTrackClick: (PlatformTrack) -> Unit,
    onAddPlatformTrackToQueue: (PlatformTrack) -> Unit,
    onPlaySavedTrack: (SavedTrack) -> Unit,
    onRemoveRecentTrack: (String) -> Unit,
    onPlayDownloadedTrack: (DownloadedTrack) -> Unit,
    onDeleteDownloadedTrack: (String) -> Unit,
    onToggleLikeCurrent: () -> Unit,
    onToggleLikeSavedTrack: (SavedTrack) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (playlistId: String, track: SavedTrack) -> Unit,
    onRemoveTrackFromPlaylist: (playlistId: String, videoId: String) -> Unit,
    onAddToQueue: (QueueEntry) -> Unit,
    onDismissQueueToast: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onClearHistory: () -> Unit,
    onClearStats: () -> Unit,
    onRefreshEqualizer: () -> Unit,
    onSetEqualizerEnabled: (Boolean) -> Unit,
    onSetEqualizerBandLevel: (Int, Int) -> Unit,
    onApplyEqualizerPreset: (Int) -> Unit,
    onSetSleepTimerMinutes: (Int) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenSettings: () -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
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
    val bottomScrollPadding = if (activeTrack != null) 176.dp else 104.dp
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
    ) { _ ->
        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(nestedScrollConnection)
                    .layerBackdrop(contentBackdrop),
            ) {
                AnimatedContent(
                    targetState = selectedNav,
                    transitionSpec = {
                        // Fade-through: tab lama hilang lebih dulu, tab baru baru muncul
                        // setelahnya. Dengan begitu isi dua tab tidak pernah bertumpuk.
                        fadeIn(tween(durationMillis = 210, delayMillis = 90)) togetherWith
                            fadeOut(tween(durationMillis = 90))
                    },
                    label = "library_tab_transition",
                ) { tab ->
                when (tab) {
                    0 -> HomeTabContent(
                        uiState = uiState,
                        ambientColor = ambientColor,
                        baseBackgroundColor = backgroundColor,
                        bottomContentPadding = bottomScrollPadding,
                        onOpenHistory = {
                            selectedNav = 3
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
                        ambientColor = ambientColor,
                        baseBackgroundColor = backgroundColor,
                        bottomContentPadding = bottomScrollPadding,
                        onQueryChange = { next ->
                            searchQuery = next
                            onSearchQueryTyping(next)
                        },
                        onSearchSubmit = { onSearchCatalog(searchQuery) },
                        onSuggestionSelect = { suggestion ->
                            searchQuery = suggestion
                            onSearchCatalog(suggestion)
                        },
                        onSuggestionFill = { suggestion ->
                            searchQuery = suggestion
                            onSearchQueryTyping(suggestion)
                        },
                        onGenreClick = { genreQuery ->
                            searchQuery = genreQuery
                            onSearchCatalog(genreQuery)
                        },
                        onClear = {
                            searchQuery = ""
                            onClearSearch()
                        },
                        onSearchFilterChange = onSearchFilterChange,
                        onOpenSettings = onOpenSettings,
                        uiState = uiState,
                        onYouTubeItemClick = onYouTubeItemClick,
                        onSearchCollectionClick = onSearchCollectionClick,
                        onCloseSearchCollection = onCloseSearchCollection,
                        onPlaySearchCollectionTrack = onPlaySearchCollectionTrack,
                        onShuffleSearchCollection = onShuffleSearchCollection,
                        onPlatformTrackClick = onPlatformTrackClick,
                        onAddPlatformTrackToQueue = onAddPlatformTrackToQueue,
                        onPlaySavedTrack = onPlaySavedTrack,
                        onRemoveRecentTrack = onRemoveRecentTrack,
                        onClearHistory = onClearHistory,
                        onAddToQueue = onAddToQueue,
                        onAddTrackToPlaylist = onAddTrackToPlaylist,
                        onCreatePlaylist = onCreatePlaylist,
                    )

                    2 -> Column(modifier = Modifier.fillMaxSize()) {
                        // Header ikut dianimasikan bersama isi tab, jadi judul dan
                        // konten tidak pernah tampil dari halaman yang berbeda.
                        TopAppBar(
                            title = {
                                Text(
                                    text = stringResource(R.string.screen_library),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            },
                            actions = {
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
                        Box(modifier = Modifier.weight(1f)) {
                            KoleksiTabContent(
                            uiState = uiState,
                            bottomContentPadding = bottomScrollPadding,
                            onPlaySavedTrack = onPlaySavedTrack,
                            onPlayDownloadedTrack = onPlayDownloadedTrack,
                            onDeleteDownloadedTrack = onDeleteDownloadedTrack,
                            onAddToQueue = onAddToQueue,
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

                    else -> KamuTabContent(
                        uiState = uiState,
                        ambientColor = ambientColor,
                        baseBackgroundColor = backgroundColor,
                        bottomContentPadding = bottomScrollPadding,
                        onPlaySavedTrack = onPlaySavedTrack,
                        onAddToQueue = onAddToQueue,
                        onClearHistory = onClearHistory,
                        onClearStats = onClearStats,
                        onRefreshEqualizer = onRefreshEqualizer,
                        onSetEqualizerEnabled = onSetEqualizerEnabled,
                        onSetEqualizerBandLevel = onSetEqualizerBandLevel,
                        onApplyEqualizerPreset = onApplyEqualizerPreset,
                        onSetSleepTimerMinutes = onSetSleepTimerMinutes,
                        onOpenSettings = onOpenSettings,
                    )
                }
                }
            }

            // Deep smooth bottom scrim so floating liquid glass stays crisp & legible over artwork
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(
                        if (activeTrack != null) {
                            lerp(182.dp, 114.dp, safeMorph)
                        } else {
                            lerp(112.dp, 102.dp, safeMorph)
                        },
                    )
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.52f to backgroundColor.copy(alpha = 0.62f),
                                1.0f to backgroundColor.copy(alpha = 0.92f),
                            ),
                        ),
                    ),
            )

            // Floating toast pill when a song is swiped into the Up Next queue
            val activeToast = uiState.queueToastEvent
            var lastToastTitle by remember { mutableStateOf("") }
            LaunchedEffect(activeToast?.id) {
                if (activeToast != null) {
                    lastToastTitle = activeToast.trackTitle
                    delay(2_200L)
                    onDismissQueueToast(activeToast.id)
                }
            }
            val toastBottomPad = if (activeTrack != null) {
                lerp(164.dp, 92.dp, safeMorph)
            } else {
                lerp(90.dp, 86.dp, safeMorph)
            }
            AnimatedVisibility(
                visible = activeToast != null,
                enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = toastBottomPad),
            ) {
                val toastTitle = activeToast?.trackTitle ?: lastToastTitle
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xEE181C25))
                        .border(0.9.dp, Color(0xFF1DB954).copy(alpha = 0.65f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_queue_music),
                        contentDescription = null,
                        tint = Color(0xFF1DB954),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (toastTitle.isNotBlank()) {
                            "${stringResource(R.string.queue_added_toast)} \u2022 $toastTitle"
                        } else {
                            stringResource(R.string.queue_added_toast)
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Continuous Spring Morphing Floating Liquid Glass Dock (clean: MiniPlayer + NavBar only)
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
                val dockHeight by animateDpAsState(
                    targetValue = if (activeTrack != null) {
                        lerp(138.dp, collapsedCircleSize, safeMorph)
                    } else {
                        lerp(64.dp, collapsedCircleSize, safeMorph)
                    },
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = 380f,
                    ),
                    label = "dock_height",
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(dockHeight),
                ) {
                    val miniTrack = activeTrack
                    AnimatedVisibility(
                        visible = miniTrack != null,
                        enter = fadeIn(tween(200)) + slideInVertically(tween(280)) { it / 3 },
                        exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 3 },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(bottom = miniBottomPad)
                            .width(miniWidth),
                    ) {
                        if (miniTrack != null) {
                        FloatingLiquidGlassMiniPlayer(
                            backdrop = contentBackdrop,
                            track = miniTrack,
                            isPlaying = uiState.isPlaying,
                            isLiked = uiState.isCurrentTrackLiked,
                            positionMs = uiState.positionMs,
                            durationMs = uiState.durationMs,
                            collapseProgress = safeMorph,
                            onToggleLike = onToggleLikeCurrent,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipNext = onSkipNext,
                            onClick = onOpenNowPlaying,
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        }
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
    val speedDialNine = remember(uiState.selectedMoodId, uiState.homeSections, quickSix, combinedQuickItems) {
        val quickIds = quickSix.map { it.videoId }.toSet()
        if (uiState.selectedMoodId != "all") {
            // When user picks a mood chip, prioritize that mood's tracks in Speed dial
            uiState.homeSections.firstOrNull()?.items.orEmpty().take(9)
        } else {
            // Strictly exclude quickSix tracks so Home NEVER repeats the same songs twice
            val distinct = combinedQuickItems.filter { it.videoId !in quickIds }
            if (distinct.size >= 9) {
                distinct.take(9)
            } else {
                distinct
            }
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
                    Spacer(modifier = Modifier.height(18.dp))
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
                Spacer(modifier = Modifier.height(16.dp))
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
            text = cleanHomeDisplayTitle(item.title, item.artist),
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
            text = cleanHomeDisplayTitle(item.title, item.artist),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) MaterialTheme.colorScheme.primary else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun cleanHomeDisplayTitle(rawTitle: String, rawArtist: String): String {
    val (cleaned, _) = LyricsParser.cleanQueryMetadata(rawTitle, rawArtist)
    return cleaned.ifBlank { rawTitle.trim() }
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
                    title = cleanHomeDisplayTitle(item.title, item.artist),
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
private fun SearchTabContent(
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
    onSearchFilterChange: (SearchFilter) -> Unit,
    onOpenSettings: () -> Unit,
    uiState: PlayerUiState,
    onYouTubeItemClick: (YouTubeSearchItem) -> Unit,
    onSearchCollectionClick: (YouTubeCollectionItem) -> Unit,
    onCloseSearchCollection: () -> Unit,
    onPlaySearchCollectionTrack: (YouTubeSearchItem) -> Unit,
    onShuffleSearchCollection: () -> Unit,
    onPlatformTrackClick: (PlatformTrack) -> Unit,
    onAddPlatformTrackToQueue: (PlatformTrack) -> Unit,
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

    BackHandler(enabled = uiState.selectedCollection != null) {
        onCloseSearchCollection()
    }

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

    AnimatedContent(
        targetState = uiState.selectedCollection,
        transitionSpec = {
            // Shared axis: halaman lama dan halaman baru bergeser bersama (tidak saling
            // menimpa), jadi tidak ada teks yang tampil dobel saat transisi.
            if (targetState != null) {
                slideInHorizontally(tween(280)) { full -> full } togetherWith
                    slideOutHorizontally(tween(280)) { full -> -full }
            } else {
                slideInHorizontally(tween(280)) { full -> -full } togetherWith
                    slideOutHorizontally(tween(280)) { full -> full }
            }
        },
        label = "search_collection_transition",
    ) { collection ->
        if (collection != null) {
            SearchCollectionDetailContent(
                uiState = uiState,
                collection = collection,
                bottomContentPadding = bottomContentPadding,
                onBack = onCloseSearchCollection,
                onPlayTrack = onPlaySearchCollectionTrack,
                onShuffle = onShuffleSearchCollection,
                onAddTrack = { item ->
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
        } else {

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

                val filter = uiState.searchFilter
                val hasLiveContent = uiState.isSuggestionMode ||
                    uiState.isSearchingCatalog ||
                    uiState.isSearchingCollections ||
                    uiState.searchSuggestions.isNotEmpty() ||
                    uiState.spotifyResults.isNotEmpty() ||
                    uiState.isSearchingSpotify ||
                    uiState.searchAlbums.isNotEmpty() ||
                    uiState.searchPlaylists.isNotEmpty() ||
                    uiState.searchResults.isNotEmpty()
                when {
                    hasLiveContent || filter != SearchFilter.ALL -> {
                        val showSpotify = filter == SearchFilter.ALL || filter == SearchFilter.SONG
                        val showSongs = filter == SearchFilter.ALL || filter == SearchFilter.SONG
                        val showAlbums = filter == SearchFilter.ALL || filter == SearchFilter.ALBUM
                        val showPlaylists = filter == SearchFilter.ALL || filter == SearchFilter.PLAYLIST
                        // Selama salah satu sumber masih dimuat, tampilkan skeleton saja.
                        // Hasil muncul sekaligus supaya daftar tidak menyelip bagian per bagian.
                        val isCatalogLoading = uiState.isSearchingCatalog ||
                            uiState.isSearchingCollections ||
                            uiState.isSearchingSpotify
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 2.dp, bottom = bottomContentPadding),
                        ) {
                            // Saat masih mengetik (mode saran) chip filter disembunyikan,
                            // sama seperti YouTube: pilih saran dulu, baru hasil tampil.
                            if (!uiState.isSuggestionMode) {
                                item(key = "search_filters") {
                                    SearchFilterRow(
                                        selected = filter,
                                        onSelect = { selected ->
                                            focusManager.clearFocus()
                                            onSearchFilterChange(selected)
                                        },
                                    )
                                }
                            }

                            if ((filter == SearchFilter.ALL || uiState.isSuggestionMode) &&
                                uiState.searchSuggestions.isNotEmpty()
                            ) {
                                if (uiState.isSuggestionMode) {
                                    item(key = "suggest_header") {
                                        Text(
                                            text = stringResource(R.string.search_suggestions_title),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White.copy(alpha = 0.6f),
                                            modifier = Modifier.padding(start = 18.dp, top = 8.dp, bottom = 4.dp),
                                        )
                                    }
                                }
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

                            if (isCatalogLoading && !uiState.isSuggestionMode) {
                                items(
                                    count = 7,
                                    key = { index -> "search_skeleton_$index" },
                                ) {
                                    SearchLoadingSkeletonRow()
                                }
                            }

                            if (!isCatalogLoading && showSongs && !uiState.isSuggestionMode) {
                                if (filter == SearchFilter.SONG &&
                                    uiState.searchResults.isEmpty() &&
                                    uiState.spotifyResults.isEmpty()
                                ) {
                                    item(key = "search_songs_empty") {
                                        SearchFilterEmptyHint(stringResource(R.string.search_empty_songs))
                                    }
                                }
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
                            if (!isCatalogLoading && showAlbums && !uiState.isSuggestionMode) {
                                if (filter == SearchFilter.ALL) {
                                    if (uiState.searchAlbums.isNotEmpty()) {
                                        item(key = "search_albums") {
                                            SearchCollectionSection(
                                                title = stringResource(R.string.search_albums_title),
                                                items = uiState.searchAlbums,
                                                onCollectionClick = { item ->
                                                    focusManager.clearFocus()
                                                    onSearchCollectionClick(item)
                                                },
                                            )
                                        }
                                    }
                                } else if (uiState.searchAlbums.isEmpty()) {
                                    item(key = "search_albums_empty") {
                                        SearchFilterEmptyHint(stringResource(R.string.search_empty_albums))
                                    }
                                } else {
                                    items(
                                        items = uiState.searchAlbums,
                                        key = { item -> "${item.kind}_${item.browseId}" },
                                    ) { item ->
                                        SearchCollectionRow(
                                            item = item,
                                            onClick = {
                                                focusManager.clearFocus()
                                                onSearchCollectionClick(item)
                                            },
                                        )
                                    }
                                }
                            }

                            if (!isCatalogLoading && showPlaylists && !uiState.isSuggestionMode) {
                                if (filter == SearchFilter.ALL) {
                                    if (uiState.searchPlaylists.isNotEmpty()) {
                                        item(key = "search_playlists") {
                                            SearchCollectionSection(
                                                title = stringResource(R.string.search_playlists_title),
                                                items = uiState.searchPlaylists,
                                                onCollectionClick = { item ->
                                                    focusManager.clearFocus()
                                                    onSearchCollectionClick(item)
                                                },
                                            )
                                        }
                                    }
                                } else if (uiState.searchPlaylists.isEmpty()) {
                                    if (uiState.isSearchingCollections) {
                                        item(key = "search_playlists_loading") {
                                            CollectionSearchLoadingRow()
                                        }
                                    } else {
                                        item(key = "search_playlists_empty") {
                                            SearchFilterEmptyHint(stringResource(R.string.search_empty_playlists))
                                        }
                                    }
                                } else {
                                    items(
                                        items = uiState.searchPlaylists,
                                        key = { item -> "${item.kind}_${item.browseId}" },
                                    ) { item ->
                                        SearchPlaylistRow(
                                            item = item,
                                            onClick = {
                                                focusManager.clearFocus()
                                                onSearchCollectionClick(item)
                                            },
                                        )
                                    }
                                }
                            }

                            if (!isCatalogLoading && showSpotify &&
                                (uiState.spotifyResults.isNotEmpty() || uiState.isSearchingSpotify)
                            ) {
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
                                    SwipeToQueueRow(
                                        onAddToQueue = { onAddPlatformTrackToQueue(item) },
                                        contentBackground = baseBackgroundColor,
                                    ) {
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
    }
}

@Composable
private fun SearchFilterRow(
    selected: SearchFilter,
    onSelect: (SearchFilter) -> Unit,
) {
    val options = listOf(
        SearchFilter.ALL to R.string.search_filter_all,
        SearchFilter.PLAYLIST to R.string.search_playlists_title,
        SearchFilter.SONG to R.string.search_song_type_prefix,
        SearchFilter.ALBUM to R.string.search_albums_title,
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = options,
            key = { (filter, _) -> "filter_${filter.name}" },
        ) { (filter, labelRes) ->
            val isSelected = filter == selected
            Text(
                text = stringResource(labelRes),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (isSelected) Color.Black else Color.White,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isSelected) Color.White else Color.White.copy(alpha = 0.10f),
                    )
                    .clickable { onSelect(filter) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun SearchCollectionRow(
    item: YouTubeCollectionItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(
            uri = Uri.parse(item.thumbnailUrl),
            contentDescription = item.title,
            cornerRadius = 6.dp,
            placeholderIconSize = 24.dp,
            modifier = Modifier.size(52.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.subtitle,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.45f),
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Kerangka baris hasil pencarian selama data belum lengkap.
 * Sengaja tanpa animasi agar tidak menambah kedipan.
 */
@Composable
private fun SearchLoadingSkeletonRow() {
    val boneColor = Color.White.copy(alpha = 0.07f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(boneColor),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(boneColor),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.38f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(boneColor),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(boneColor),
        )
    }
}

@Composable
private fun CollectionSearchLoadingRow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 2.dp,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun SearchPlaylistRow(
    item: YouTubeCollectionItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(
            uri = Uri.parse(item.thumbnailUrl),
            contentDescription = item.title,
            cornerRadius = 4.dp,
            placeholderIconSize = 24.dp,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.search_playlists_title),
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.45f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SearchFilterEmptyHint(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        color = Color.White.copy(alpha = 0.55f),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
    )
}

@Composable
private fun SearchCollectionSection(
    title: String,
    items: List<YouTubeCollectionItem>,
    onCollectionClick: (YouTubeCollectionItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
    ) {
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = items,
                key = { item -> "${item.kind}_${item.browseId}" },
            ) { item ->
                Column(
                    modifier = Modifier
                        .width(140.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onCollectionClick(item) },
                ) {
                    ArtworkImage(
                        uri = Uri.parse(item.thumbnailUrl),
                        contentDescription = item.title,
                        cornerRadius = 10.dp,
                        placeholderIconSize = 30.dp,
                        modifier = Modifier.size(140.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.subtitle,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchCollectionDetailContent(
    uiState: PlayerUiState,
    collection: YouTubeCollectionItem,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onPlayTrack: (YouTubeSearchItem) -> Unit,
    onShuffle: () -> Unit,
    onAddTrack: (YouTubeSearchItem) -> Unit,
) {
    val trackCount = uiState.collectionTracks.size
    val totalDurationSec = uiState.collectionTracks.sumOf { it.durationSec }
    val collectionMeta = if (totalDurationSec > 0L) {
        stringResource(
            R.string.search_collection_meta,
            trackCount,
            formatCollectionDuration(totalDurationSec),
        )
    } else {
        stringResource(R.string.search_collection_track_count, trackCount)
    }
    val kindLabel = if (collection.kind == "album") {
        stringResource(R.string.search_albums_title)
    } else {
        stringResource(R.string.search_playlists_title)
    }
    val author = remember(collection.subtitle) {
        collection.subtitle.substringBefore("•").trim()
    }
    val artworkColor = rememberArtworkDominantColor(Uri.parse(collection.thumbnailUrl))
    val listState = rememberLazyListState()
    val collapseRangePx = with(LocalDensity.current) { 300.dp.toPx() }

    // Nilai 0 = header penuh, 1 = header sudah tergulir habis. Dipakai untuk animasi
    // transisi halus (sampul mengecil + memudar) seperti di Spotify.
    val collapse by remember(collapseRangePx) {
        derivedStateOf {
            val header = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }
            val scrolled = if (header == null) collapseRangePx else (-header.offset).toFloat()
            (scrolled / collapseRangePx).coerceIn(0f, 1f)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to artworkColor.copy(alpha = 0.95f),
                        0.30f to lerpColor(artworkColor, Color(0xFF111111), 0.60f),
                        0.68f to Color(0xFF0F0F0F),
                    ),
                ),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomContentPadding),
        ) {
        item(key = "collection_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                Spacer(
                    modifier = Modifier
                        .statusBarsPadding()
                        .height(52.dp),
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier.graphicsLayer {
                            val scale = 1f - 0.20f * collapse
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - collapse * 0.9f
                            translationY = -collapse * 36.dp.toPx()
                        },
                    ) {
                        ArtworkImage(
                            uri = Uri.parse(collection.thumbnailUrl),
                            contentDescription = collection.title,
                            cornerRadius = 6.dp,
                            placeholderIconSize = 48.dp,
                            maxDimensionPx = 640,
                            modifier = Modifier.size(232.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .padding(start = 20.dp, end = 20.dp, top = 20.dp)
                        .graphicsLayer { alpha = 1f - collapse * 0.9f },
                ) {
                    Text(
                        text = collection.title,
                        fontSize = 27.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (author.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_person),
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = author,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    Text(
                        text = "$kindLabel • $collectionMeta",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val canPlay = uiState.collectionTracks.isNotEmpty() && !uiState.isLoadingCollection
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.32f),
                                shape = CircleShape,
                            )
                            .clickable(enabled = canPlay, onClick = onShuffle),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_shuffle),
                            contentDescription = stringResource(R.string.search_collection_shuffle),
                            tint = Color.White.copy(alpha = if (canPlay) 0.92f else 0.35f),
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(
                                if (canPlay) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                },
                            )
                            .clickable(enabled = canPlay) {
                                uiState.collectionTracks.firstOrNull()?.let(onPlayTrack)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_play),
                            contentDescription = stringResource(R.string.search_collection_play_all),
                            tint = Color.Black,
                            modifier = Modifier.size(25.dp),
                        )
                    }
                }
            }
        }

        if (uiState.isLoadingCollection) {
            item(key = "collection_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        uiState.collectionErrorMessage?.let { message ->
            item(key = "collection_error") {
                ErrorBanner(
                    message = message,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        // Kegagalan pemutaran (mis. tautan stream ditolak di tengah lagu) sebelumnya tidak
        // tampil di halaman ini, sehingga lagu yang diketuk seolah tidak mau diputar.
        uiState.onlineErrorMessage?.takeIf { it.isNotBlank() }?.let { message ->
            item(key = "collection_playback_error") {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    ErrorBanner(message = message)
                    val retryItem = uiState.collectionTracks.firstOrNull { track ->
                        track.videoId == uiState.currentSavedTrack?.videoId
                    }
                    if (retryItem != null) {
                        TextButton(onClick = { onPlayTrack(retryItem) }) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }
        }

        if (!uiState.isLoadingCollection &&
            uiState.collectionErrorMessage == null &&
            uiState.collectionTracks.isEmpty()
        ) {
            item(key = "collection_empty") {
                Text(
                    text = stringResource(R.string.search_collection_empty),
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }

        itemsIndexed(
            items = uiState.collectionTracks,
            key = { _, item -> "collection_${item.videoId}" },
        ) { index, item ->
            val trackId = YouTubeMusicParser.toStableNegativeTrackId(item.videoId)
            CollectionTrackRow(
                index = index + 1,
                item = item,
                isActive = uiState.currentTrack?.id == trackId,
                isResolving = uiState.resolvingVideoId == item.videoId,
                onClick = { onPlayTrack(item) },
                onAddClick = { onAddTrack(item) },
            )
        }
        }

        // Bar atas melayang: muncul halus saat header tergulir, seperti Spotify.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0E0E0E).copy(alpha = collapse))
                .statusBarsPadding()
                .height(52.dp)
                .padding(start = 6.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.cd_navigate_back),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = collection.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 6.dp)
                    .graphicsLayer { alpha = collapse },
            )
        }
    }
}

@Composable
private fun CollectionTrackRow(
    index: Int,
    item: YouTubeSearchItem,
    isActive: Boolean,
    isResolving: Boolean,
    onClick: () -> Unit,
    onAddClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(24.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (isResolving) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp),
                )
            } else {
                Text(
                    text = index.toString(),
                    fontSize = 12.sp,
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.White.copy(alpha = 0.45f)
                    },
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        ArtworkImage(
            uri = Uri.parse(item.thumbnailUrl),
            contentDescription = item.title,
            cornerRadius = 4.dp,
            placeholderIconSize = 20.dp,
            modifier = Modifier.size(44.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (isActive) MaterialTheme.colorScheme.primary else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.artist,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.durationText.isNotBlank()) {
            Text(
                text = item.durationText,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.5f),
            )
        }
        IconButton(
            onClick = onAddClick,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = stringResource(R.string.cd_add_to_playlist),
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

private fun formatCollectionDuration(totalSec: Long): String {
    val totalMinutes = totalSec / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "$hours j $minutes mnt" else "$minutes mnt"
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
