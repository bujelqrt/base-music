package com.example.musicbase.data.platform

import com.example.musicbase.data.spotify.SpotifyClient

/**
 * Track hasil pencarian Spotify. Spotify hanya dipakai sebagai katalog metadata;
 * audio selalu diputar lewat YouTube Music.
 */
data class PlatformTrack(
    val spotifyId: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val thumbnailUrl: String,
    val spotifyUrl: String,
)

class SpotifyCatalog(
    private val spotifyClient: SpotifyClient = SpotifyClient(),
) {
    suspend fun search(query: String, limit: Int = DEFAULT_SEARCH_LIMIT): List<PlatformTrack> {
        return spotifyClient.searchTracks(query, limit).map { track ->
            PlatformTrack(
                spotifyId = track.id,
                title = track.title,
                artist = track.artist,
                durationMs = track.durationMs,
                thumbnailUrl = track.thumbnailUrl,
                spotifyUrl = track.url,
            )
        }
    }

    companion object {
        const val DEFAULT_SEARCH_LIMIT = 10
    }
}
