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
    onYouTubeItemClick: (YouTubeSearchItem) -> Unit,
    onPlatformTrackClick: (PlatformTrack) -> Unit,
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
        topBar = {
            if (selectedNav == 2) {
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
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = if (selectedNav == 2) innerPadding.calculateTopPadding() else 0.dp),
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
                        onOpenSettings = onOpenSettings,
                        uiState = uiState,
                        onYouTubeItemClick = onYouTubeItemClick,
                        onPlatformTrackClick = onPlatformTrackClick,
                        onPlaySavedTrack = onPlaySavedTrack,
                        onRemoveRecentTrack = onRemoveRecentTrack,
                        onClearHistory = onClearHistory,
                        onAddToQueue = onAddToQueue,
                        onAddTrackToPlaylist = onAddTrackToPlaylist,
                        onCreatePlaylist = onCreatePlaylist,
                    )

                    2 -> KoleksiTabContent(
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
                val dockHeight = if (activeTrack != null) {
                    lerp(138.dp, collapsedCircleSize, safeMorph)
                } else {
                    lerp(64.dp, collapsedCircleSize, safeMorph)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(dockHeight),
                ) {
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
