package com.example.musicbase.data.youtube

data class YouTubeSession(
    val visitorData: String,
    val cookie: String,
)

data class YouTubeSearchItem(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationText: String,
    val durationSec: Long,
    val thumbnailUrl: String,
)

data class YouTubeHomeSection(
    val id: String,
    val title: String,
    val items: List<YouTubeSearchItem>,
)

data class YouTubeCollectionItem(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String,
    val kind: String,
)

data class YouTubeCollectionSearchResult(
    val albums: List<YouTubeCollectionItem> = emptyList(),
    val playlists: List<YouTubeCollectionItem> = emptyList(),
)

data class RawAudioFormat(
    val url: String,
    val mimeType: String,
    val audioBitrate: Int? = null,
    val bitrate: Long? = null,
    val contentLength: Long? = null,
)

data class YouTubeAudioStream(
    val quality: String,
    val ext: String,
    val mime: String,
    val size: String,
    val url: String,
    val bitrateKbps: Int,
    val bytes: Long,
    val userAgent: String = YouTubeMusicClient.USER_AGENT,
    val clientTag: String = "VISIONOS",
)

data class YouTubeTrackResult(
    val type: String = "audio",
    val source: String = "youtube-music",
    val id: String,
    val title: String,
    val artist: String,
    val channelId: String,
    val duration: String,
    val durationSec: Long,
    val views: Long,
    val published: String,
    val category: String,
    val thumbnail: String,
    val permalink: String,
    val searched: String? = null,
    val audio: List<YouTubeAudioStream>,
    val best: YouTubeAudioStream,
    val elapsedMs: Long,
)

class YouTubeMusicException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
