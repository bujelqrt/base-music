package com.example.musicbase.ui

import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicbase.R
import com.example.musicbase.data.youtube.YouTubeMusicParser

@Composable
internal fun SpotifySearchTrackRow(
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
internal fun PlatformTrackRow(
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
internal fun SpotifySuggestionRow(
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
