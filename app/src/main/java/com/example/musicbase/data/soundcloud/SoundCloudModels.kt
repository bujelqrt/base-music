package com.example.musicbase.data.soundcloud

data class SoundCloudSearchHit(
    val trackId: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artworkUrl: String,
    val permalinkUrl: String,
    /** SoundCloud hanya mengizinkan preview 30 detik untuk track ini (policy SNIP). */
    val isPreview: Boolean = false,
)

data class SoundCloudResolvedAudio(
    val trackId: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artworkUrl: String,
    val permalinkUrl: String,
    val streamUrl: String,
    val mimeType: String,
    val quality: String,
    val isHls: Boolean = false,
)

class SoundCloudException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

internal class InvalidClientIdException : Exception("client_id SoundCloud tidak valid")
