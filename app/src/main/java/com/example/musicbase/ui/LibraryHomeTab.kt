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

private data class MoodChipItem(
    val id: String,
    val labelRes: Int,
    val query: String,
)

private val HomeMoodChips = listOf(
    MoodChipItem("relax", R.string.mood_relax, "akustik santai indonesia official music video"),
    MoodChipItem("feel_good", R.string.mood_feel_good, "pop indonesia ceria official music video"),
    MoodChipItem("commute", R.string.mood_commute, "indie indonesia official music video"),
    MoodChipItem("energize", R.string.mood_energize, "pop song upbeat official music video vevo"),
    MoodChipItem("pop_id", R.string.mood_pop_id, "pop indonesia official music video"),
    MoodChipItem("indie", R.string.mood_indie, "indie indonesia official music video"),
)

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
internal fun HomeTabContent(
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

internal fun cleanHomeDisplayTitle(rawTitle: String, rawArtist: String): String {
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
