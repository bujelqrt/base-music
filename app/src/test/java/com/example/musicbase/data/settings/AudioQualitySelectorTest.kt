package com.example.musicbase.data.settings

import com.example.musicbase.data.youtube.YouTubeAudioStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioQualitySelectorTest {

    private fun fakeStream(kbps: Int): YouTubeAudioStream = YouTubeAudioStream(
        quality = "${kbps}kbps",
        ext = "m4a",
        mime = "audio/mp4",
        size = "3 MB",
        url = "https://example.com/$kbps",
        bitrateKbps = kbps,
        bytes = 3_000_000L,
    )

    @Test
    fun orderStreamsForQuality_selectsHighestNormalAndDataSaverAccurately() {
        val streams = listOf(fakeStream(256), fakeStream(128), fakeStream(48))

        val high = AudioQualitySelector.orderStreamsForQuality(streams, AudioQuality.HIGH)
        assertEquals(256, high.first().bitrateKbps)

        val normal = AudioQualitySelector.orderStreamsForQuality(streams, AudioQuality.NORMAL)
        assertEquals(128, normal.first().bitrateKbps)

        val saver = AudioQualitySelector.orderStreamsForQuality(streams, AudioQuality.DATA_SAVER)
        assertEquals(48, saver.first().bitrateKbps)
    }

    @Test
    fun computeCrossfadeVolume_fadesInAtStartFullInMiddleAndFadesOutAtEnd() {
        assertEquals(1f, AudioQualitySelector.computeCrossfadeVolume(500L, 180_000L, 0), 0.001f)
        assertEquals(1f, AudioQualitySelector.computeCrossfadeVolume(90_000L, 180_000L, 6), 0.001f)

        val earlyFadeIn = AudioQualitySelector.computeCrossfadeVolume(1_500L, 180_000L, 6)
        assertTrue(earlyFadeIn in 0.20f..0.30f)

        val lateFadeOut = AudioQualitySelector.computeCrossfadeVolume(178_500L, 180_000L, 6)
        assertTrue(lateFadeOut in 0.20f..0.30f)
    }
}
