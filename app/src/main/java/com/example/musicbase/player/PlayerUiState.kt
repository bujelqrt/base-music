package com.example.musicbase.player

import androidx.media3.common.Player
import com.example.musicbase.data.Track
import com.example.musicbase.data.library.SavedArtist
import com.example.musicbase.data.library.SavedTrack
import com.example.musicbase.data.library.UserPlaylist
import com.example.musicbase.data.lyrics.TrackLyrics
import com.example.musicbase.data.offline.DownloadedTrack
import com.example.musicbase.data.platform.PlatformTrack
import com.example.musicbase.data.settings.AudioPreferences
import com.example.musicbase.data.stats.ListeningStatsSnapshot
import com.example.musicbase.data.youtube.YouTubeHomeSection
import com.example.musicbase.data.youtube.YouTubeSearchItem

data class QueueToastEvent(
    val id: Long,
    val trackTitle: String,
)

/**
 * State tunggal untuk seluruh layar. Dikelompokkan per domain agar mudah dibaca;
 * nama field sengaja dipertahankan agar UI tidak perlu berubah.
 */
data class PlayerUiState(
    // Beranda dan pencarian
    val homeSections: List<YouTubeHomeSection> = emptyList(),
    val isLoadingHome: Boolean = false,
    val homeErrorMessage: String? = null,
    val selectedMoodId: String = "all",
    val searchSuggestions: List<String> = emptyList(),
    val searchResults: List<YouTubeSearchItem> = emptyList(),
    val spotifyResults: List<PlatformTrack> = emptyList(),
    val isSearchingSpotify: Boolean = false,
    val spotifyErrorMessage: String? = null,
    val isSearchingCatalog: Boolean = false,
    val hasSearchedCatalog: Boolean = false,
    val resolvingVideoId: String? = null,

    // Pemutaran dan lagu aktif
    val onlineTracks: List<Track> = emptyList(),
    val onlineQualityByTrackId: Map<Long, String> = emptyMap(),
    val currentTrack: Track? = null,
    val lyrics: TrackLyrics? = null,
    val isLoadingLyrics: Boolean = false,
    val lyricsOffsetMs: Long = 0L,
    val isSearchingOnline: Boolean = false,
    val onlineErrorMessage: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,

    // Koleksi pengguna
    val likedTracks: List<SavedTrack> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val recentTracks: List<SavedTrack> = emptyList(),
    val savedArtists: List<SavedArtist> = emptyList(),
    val currentSavedTrack: SavedTrack? = null,
    val isCurrentTrackLiked: Boolean = false,

    // Antrean putar
    val queueEntries: List<QueueEntry> = emptyList(),
    val queueIndex: Int = -1,
    val manualQueueCount: Int = 0,
    val queueToastEvent: QueueToastEvent? = null,

    // Statistik, pengaturan, unduhan, dan timer
    val listeningStats: ListeningStatsSnapshot = ListeningStatsSnapshot(),
    val equalizerState: EqualizerUiState = EqualizerUiState(),
    val audioPreferences: AudioPreferences = AudioPreferences(),
    val downloadedTracks: List<DownloadedTrack> = emptyList(),
    val downloadingVideoId: String? = null,
    val sleepTimerRemainingMs: Long? = null,
)
