package com.example.musicbase.data.stats

enum class VinylTier(
    val id: String,
    val minPlays: Int,
) {
    CLASSIC("classic", 0),
    BRONZE("bronze", 10),
    SILVER("silver", 30),
    GOLD("gold", 75),
    PLATINUM("platinum", 150),
}

enum class VinylBadgeId {
    FIRST_SPIN,
    TEN_TRACKS,
    FIVE_ARTISTS,
    ONE_HOUR,
    NIGHT_OWL,
    REPLAY_FAN,
}

data class VinylBadgeStatus(
    val id: VinylBadgeId,
    val unlocked: Boolean,
)

data class VinylMilestoneSummary(
    val currentTier: VinylTier,
    val nextTier: VinylTier?,
    val totalPlays: Int,
    val progressFraction: Float,
    val remainingToNext: Int,
    val unlockedCount: Int,
    val badges: List<VinylBadgeStatus>,
)

/**
 * Pure-Kotlin Vinyl Milestone & Badge calculator (100% JVM unit-testable).
 */
object VinylMilestoneLogic {

    fun evaluate(snapshot: ListeningStatsSnapshot): VinylMilestoneSummary {
        val plays = snapshot.totalPlays.coerceAtLeast(0)
        val tiers = VinylTier.entries
        val currentIdx = tiers.indexOfLast { plays >= it.minPlays }.coerceAtLeast(0)
        val currentTier = tiers[currentIdx]
        val nextTier = tiers.getOrNull(currentIdx + 1)

        val progressFraction = if (nextTier == null) {
            1f
        } else {
            val span = (nextTier.minPlays - currentTier.minPlays).coerceAtLeast(1)
            ((plays - currentTier.minPlays).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }
        val remaining = if (nextTier == null) 0 else (nextTier.minPlays - plays).coerceAtLeast(0)

        val distinctArtists = snapshot.tracks
            .asSequence()
            .map { it.artist.trim().lowercase() }
            .filter { it.isNotEmpty() && it != "-" }
            .toSet()
            .size
        val maxSingleTrackPlays = snapshot.tracks.maxOfOrNull { it.playCount } ?: 0

        val badges = listOf(
            VinylBadgeStatus(VinylBadgeId.FIRST_SPIN, plays >= 1),
            VinylBadgeStatus(VinylBadgeId.TEN_TRACKS, plays >= 10),
            VinylBadgeStatus(VinylBadgeId.FIVE_ARTISTS, distinctArtists >= 5),
            VinylBadgeStatus(VinylBadgeId.ONE_HOUR, snapshot.totalListenMs >= 60L * 60_000L),
            VinylBadgeStatus(VinylBadgeId.NIGHT_OWL, snapshot.hasNightSession),
            VinylBadgeStatus(VinylBadgeId.REPLAY_FAN, maxSingleTrackPlays >= 5),
        )

        return VinylMilestoneSummary(
            currentTier = currentTier,
            nextTier = nextTier,
            totalPlays = plays,
            progressFraction = progressFraction,
            remainingToNext = remaining,
            unlockedCount = badges.count { it.unlocked },
            badges = badges,
        )
    }

    fun isNightHour(hourOfDay24: Int): Boolean {
        return hourOfDay24 >= 22 || hourOfDay24 < 5
    }
}
