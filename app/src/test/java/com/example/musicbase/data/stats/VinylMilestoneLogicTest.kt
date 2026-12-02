package com.example.musicbase.data.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VinylMilestoneLogicTest {

    @Test
    fun evaluate_computesTierProgressAndBadgesAccurately() {
        val tracks = listOf(
            TrackPlayStat("v1", "Lagu 1", "Artis A", "", playCount = 5, totalMs = 1_500_000L),
            TrackPlayStat("v2", "Lagu 2", "Artis B", "", playCount = 3, totalMs = 900_000L),
            TrackPlayStat("v3", "Lagu 3", "Artis C", "", playCount = 2, totalMs = 600_000L),
            TrackPlayStat("v4", "Lagu 4", "Artis D", "", playCount = 2, totalMs = 500_000L),
            TrackPlayStat("v5", "Lagu 5", "Artis E", "", playCount = 2, totalMs = 500_000L),
        )
        val snapshot = ListeningStatsSnapshot(
            totalPlays = 14,
            totalListenMs = 4_000_000L,
            hasNightSession = true,
            tracks = tracks,
        )

        val summary = VinylMilestoneLogic.evaluate(snapshot)
        assertEquals(VinylTier.BRONZE, summary.currentTier)
        assertEquals(VinylTier.SILVER, summary.nextTier)
        assertEquals(16, summary.remainingToNext)
        assertEquals(0.2f, summary.progressFraction, 0.001f)
        assertEquals(6, summary.unlockedCount)
        assertTrue(summary.badges.all { it.unlocked })
    }

    @Test
    fun evaluate_handlesPlatinumMaxTierAndNightHourBoundaries() {
        val snapshot = ListeningStatsSnapshot(totalPlays = 180, totalListenMs = 1_000L)
        val summary = VinylMilestoneLogic.evaluate(snapshot)
        assertEquals(VinylTier.PLATINUM, summary.currentTier)
        assertNull(summary.nextTier)
        assertEquals(1f, summary.progressFraction, 0.001f)

        assertTrue(VinylMilestoneLogic.isNightHour(22))
        assertTrue(VinylMilestoneLogic.isNightHour(2))
        assertFalse(VinylMilestoneLogic.isNightHour(5))
        assertFalse(VinylMilestoneLogic.isNightHour(21))
    }
}
