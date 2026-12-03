package com.example.musicbase.data.library

data class SavedTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationSec: Long,
    val thumbnailUrl: String,
    val addedAtMs: Long = 0L,
)

data class UserPlaylist(
    val id: String,
    val name: String,
    val tracks: List<SavedTrack> = emptyList(),
    val createdAtMs: Long = 0L,
)

data class SavedArtist(
    val name: String,
    val trackCount: Int,
    val thumbnailUrl: String,
)

data class UserLibrarySnapshot(
    val likedTracks: List<SavedTrack> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val recentTracks: List<SavedTrack> = emptyList(),
    val searchHistory: List<SavedTrack> = emptyList(),
)

object UserLibraryLogic {

    fun toggleLiked(
        current: List<SavedTrack>,
        track: SavedTrack,
        nowMs: Long,
    ): List<SavedTrack> {
        val exists = current.any { it.videoId == track.videoId }
        return if (exists) {
            current.filterNot { it.videoId == track.videoId }
        } else {
            buildList {
                add(track.copy(addedAtMs = nowMs))
                addAll(current)
            }
        }
    }

    fun recordRecent(
        current: List<SavedTrack>,
        track: SavedTrack,
        nowMs: Long,
        maxSize: Int = 40,
    ): List<SavedTrack> {
        val updated = buildList {
            add(track.copy(addedAtMs = nowMs))
            current.filterTo(this) { it.videoId != track.videoId }
        }
        return updated.take(maxSize.coerceAtLeast(1))
    }

    fun removeTrackById(
        current: List<SavedTrack>,
        videoId: String,
    ): List<SavedTrack> {
        return current.filterNot { it.videoId == videoId }
    }

    fun createPlaylist(
        current: List<UserPlaylist>,
        name: String,
        id: String,
        nowMs: Long,
    ): List<UserPlaylist> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return current
        val created = UserPlaylist(
            id = id,
            name = trimmed,
            tracks = emptyList(),
            createdAtMs = nowMs,
        )
        return buildList {
            add(created)
            addAll(current)
        }
    }

    fun deletePlaylist(
        current: List<UserPlaylist>,
        playlistId: String,
    ): List<UserPlaylist> {
        return current.filterNot { it.id == playlistId }
    }

    fun addTrackToPlaylist(
        current: List<UserPlaylist>,
        playlistId: String,
        track: SavedTrack,
        nowMs: Long,
    ): List<UserPlaylist> {
        return current.map { playlist ->
            if (playlist.id != playlistId) {
                playlist
            } else if (playlist.tracks.any { it.videoId == track.videoId }) {
                playlist
            } else {
                playlist.copy(
                    tracks = buildList {
                        add(track.copy(addedAtMs = nowMs))
                        addAll(playlist.tracks)
                    },
                )
            }
        }
    }

    fun removeTrackFromPlaylist(
        current: List<UserPlaylist>,
        playlistId: String,
        videoId: String,
    ): List<UserPlaylist> {
        return current.map { playlist ->
            if (playlist.id != playlistId) {
                playlist
            } else {
                playlist.copy(tracks = playlist.tracks.filterNot { it.videoId == videoId })
            }
        }
    }

    fun extractDistinctArtists(snapshot: UserLibrarySnapshot): List<SavedArtist> {
        val allTracks = buildList {
            addAll(snapshot.likedTracks)
            addAll(snapshot.recentTracks)
            snapshot.playlists.forEach { addAll(it.tracks) }
        }
        val uniqueByVideo = LinkedHashMap<String, SavedTrack>()
        for (track in allTracks) {
            if (track.artist.isNotBlank() && track.artist != "-") {
                uniqueByVideo.putIfAbsent(track.videoId, track)
            }
        }
        return uniqueByVideo.values
            .groupBy { it.artist.trim() }
            .map { (artistName, tracks) ->
                SavedArtist(
                    name = artistName,
                    trackCount = tracks.size,
                    thumbnailUrl = tracks.first().thumbnailUrl,
                )
            }
            .sortedByDescending { it.trackCount }
    }
}
