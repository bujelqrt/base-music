package com.example.musicbase.data.spotify

/**
 * Metadata hasil pencarian Spotify. Audio tidak diambil dari Spotify; field ini
 * hanya dipakai sebagai katalog metadata; audio diputar lewat YouTube Music.
 */
data class SpotifyTrack(
    val id: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val thumbnailUrl: String,
    val url: String,
)

class SpotifyException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
