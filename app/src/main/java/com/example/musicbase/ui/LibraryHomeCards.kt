package com.example.musicbase.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicbase.data.lyrics.LyricsParser
import com.example.musicbase.data.youtube.YouTubeHomeSection
import com.example.musicbase.data.youtube.YouTubeMusicParser
import com.example.musicbase.data.youtube.YouTubeSearchItem
@Composable
internal fun QuickGlassTrackCard(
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
internal fun GlassMoodPill(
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
internal fun SpeedDialGridTile(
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
internal fun HomeCarouselSection(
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
internal fun SectionHeader(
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
internal fun TrackSquareCard(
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
