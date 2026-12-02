package com.example.musicbase.data.stats

data class TrackPlayStat(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val playCount: Int,
    val totalMs: Long,
    val lastPlayedAtMs: Long = 0L,
)

data class ArtistPlayStat(
    val artist: String,
    val playCount: Int,
    val totalMs: Long,
    val thumbnailUrl: String,
)

data class ListeningStatsSnapshot(
    val totalPlays: Int = 0,
    val totalListenMs: Long = 0L,
    val hasNightSession: Boolean = false,
    val tracks: List<TrackPlayStat> = emptyList(),
)

/**
 * Pure-Kotlin listening statistics engine (free of Android/org.json imports for JVM testing).
 */
object ListeningStatsLogic {

    private const val MAX_TRACK_ENTRIES = 120

    fun recordPlay(
        snapshot: ListeningStatsSnapshot,
        videoId: String,
        title: String,
        artist: String,
        thumbnailUrl: String,
        durationMs: Long,
        nowMs: Long,
        isNightHour: Boolean = false,
    ): ListeningStatsSnapshot {
        val id = videoId.trim()
        if (id.isEmpty()) return snapshot
        val safeDuration = durationMs.coerceIn(0L, 60L * 60L * 1000L)

        val existing = snapshot.tracks.firstOrNull { it.videoId == id }
        val updatedEntry = if (existing != null) {
            existing.copy(
                title = title.ifBlank { existing.title },
                artist = artist.ifBlank { existing.artist },
                thumbnailUrl = thumbnailUrl.ifBlank { existing.thumbnailUrl },
                playCount = existing.playCount + 1,
                totalMs = existing.totalMs + safeDuration,
                lastPlayedAtMs = nowMs,
            )
        } else {
            TrackPlayStat(
                videoId = id,
                title = title,
                artist = artist,
                thumbnailUrl = thumbnailUrl,
                playCount = 1,
                totalMs = safeDuration,
                lastPlayedAtMs = nowMs,
            )
        }

        val updatedList = buildList {
            add(updatedEntry)
            snapshot.tracks.filterTo(this) { it.videoId != id }
        }
            .sortedWith(
                compareByDescending<TrackPlayStat> { it.playCount }
                    .thenByDescending { it.lastPlayedAtMs },
            )
            .take(MAX_TRACK_ENTRIES)

        return ListeningStatsSnapshot(
            totalPlays = snapshot.totalPlays + 1,
            totalListenMs = snapshot.totalListenMs + safeDuration,
            hasNightSession = snapshot.hasNightSession || isNightHour,
            tracks = updatedList,
        )
    }

    fun topTracks(snapshot: ListeningStatsSnapshot, limit: Int = 10): List<TrackPlayStat> {
        return snapshot.tracks
            .sortedWith(
                compareByDescending<TrackPlayStat> { it.playCount }
                    .thenByDescending { it.totalMs },
            )
            .take(limit.coerceAtLeast(1))
    }

    fun topArtists(snapshot: ListeningStatsSnapshot, limit: Int = 8): List<ArtistPlayStat> {
        val grouped = LinkedHashMap<String, ArtistPlayStat>()
        for (track in snapshot.tracks) {
            val cleanArtist = track.artist.trim()
            if (cleanArtist.isEmpty() || cleanArtist == "-") continue
            val key = cleanArtist.lowercase()
            val prev = grouped[key]
            grouped[key] = if (prev == null) {
                ArtistPlayStat(
                    artist = cleanArtist,
                    playCount = track.playCount,
                    totalMs = track.totalMs,
                    thumbnailUrl = track.thumbnailUrl,
                )
            } else {
                prev.copy(
                    playCount = prev.playCount + track.playCount,
                    totalMs = prev.totalMs + track.totalMs,
                )
            }
        }
        return grouped.values
            .sortedWith(
                compareByDescending<ArtistPlayStat> { it.playCount }
                    .thenByDescending { it.totalMs },
            )
            .take(limit.coerceAtLeast(1))
    }

    fun formatDurationSummary(totalMs: Long): String {
        val totalMinutes = (totalMs / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes > 0L -> "$hours jam $minutes mnt"
            hours > 0L -> "$hours jam"
            else -> "$minutes mnt"
        }
    }
}
