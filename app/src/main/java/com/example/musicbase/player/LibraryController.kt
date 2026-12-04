package com.example.musicbase.player

import com.example.musicbase.data.library.SavedTrack
import com.example.musicbase.data.library.UserLibraryLogic
import com.example.musicbase.data.library.UserLibrarySnapshot
import com.example.musicbase.data.library.UserLibraryStore
import com.example.musicbase.data.youtube.YouTubeMusicParser
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Koleksi pengguna: lagu disukai, playlist, riwayat, dan indeks lagu tersimpan.
 * Menyimpan snapshot di memori supaya setiap perubahan tidak perlu membaca ulang state UI.
 */
class LibraryController(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<PlayerUiState>,
    private val store: UserLibraryStore,
) {

    private var snapshot = UserLibrarySnapshot()
    private val savedTrackById = HashMap<Long, SavedTrack>()
    private var loadJob: Job? = null

    fun load() {
        loadJob = scope.launch {
            snapshot = store.load()
            index(snapshot)
            apply(snapshot)
        }
    }

    fun trackFor(trackId: Long): SavedTrack? = savedTrackById[trackId]

    fun remember(track: SavedTrack) {
        savedTrackById[YouTubeMusicParser.toStableNegativeTrackId(track.videoId)] = track
    }

    fun contextTracks(videoId: String): List<SavedTrack> =
        snapshot.playlists
            .firstOrNull { playlist -> playlist.tracks.any { it.videoId == videoId } }
            ?.tracks
            ?: snapshot.likedTracks.takeIf { list -> list.any { it.videoId == videoId } }
            ?: snapshot.recentTracks.takeIf { list -> list.any { it.videoId == videoId } }
            ?: emptyList()

    fun clearRecentHistory() {
        persist { it.copy(recentTracks = emptyList()) }
    }

    fun removeRecentTrack(videoId: String) {
        persist { it.copy(recentTracks = UserLibraryLogic.removeTrackById(it.recentTracks, videoId)) }
    }

    fun recordRecent(track: SavedTrack, nowMs: Long) {
        persist { it.copy(recentTracks = UserLibraryLogic.recordRecent(it.recentTracks, track, nowMs)) }
    }

    fun toggleLikeCurrentTrack() {
        val saved = state.value.currentSavedTrack ?: return
        toggleLikeSavedTrack(saved)
    }

    fun toggleLikeSavedTrack(track: SavedTrack) {
        val now = System.currentTimeMillis()
        persist { it.copy(likedTracks = UserLibraryLogic.toggleLiked(it.likedTracks, track, now)) }
    }

    fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        persist { it.copy(playlists = UserLibraryLogic.createPlaylist(it.playlists, trimmed, id, now)) }
    }

    fun deletePlaylist(playlistId: String) {
        persist { it.copy(playlists = UserLibraryLogic.deletePlaylist(it.playlists, playlistId)) }
    }

    fun addTrackToPlaylist(playlistId: String, track: SavedTrack) {
        val now = System.currentTimeMillis()
        persist { it.copy(playlists = UserLibraryLogic.addTrackToPlaylist(it.playlists, playlistId, track, now)) }
    }

    fun addCurrentTrackToPlaylist(playlistId: String) {
        val saved = state.value.currentSavedTrack ?: return
        addTrackToPlaylist(playlistId, saved)
    }

    fun removeTrackFromPlaylist(playlistId: String, videoId: String) {
        persist {
            it.copy(playlists = UserLibraryLogic.removeTrackFromPlaylist(it.playlists, playlistId, videoId))
        }
    }

    fun cancel() {
        loadJob?.cancel()
        loadJob = null
    }

    private fun persist(transform: (UserLibrarySnapshot) -> UserLibrarySnapshot) {
        val after = transform(snapshot)
        snapshot = after
        index(after)
        apply(after)
        scope.launch { store.save(after) }
    }

    private fun index(snapshot: UserLibrarySnapshot) {
        snapshot.likedTracks.forEach(::remember)
        snapshot.recentTracks.forEach(::remember)
        snapshot.playlists.forEach { playlist -> playlist.tracks.forEach(::remember) }
    }

    private fun apply(snapshot: UserLibrarySnapshot) {
        val artists = UserLibraryLogic.extractDistinctArtists(snapshot)
        state.update { current ->
            val currentSaved = current.currentTrack?.let { savedTrackById[it.id] } ?: current.currentSavedTrack
            val isLiked = currentSaved != null && snapshot.likedTracks.any { it.videoId == currentSaved.videoId }
            current.copy(
                likedTracks = snapshot.likedTracks,
                playlists = snapshot.playlists,
                recentTracks = snapshot.recentTracks,
                savedArtists = artists,
                currentSavedTrack = currentSaved,
                isCurrentTrackLiked = isLiked,
            )
        }
    }
}
