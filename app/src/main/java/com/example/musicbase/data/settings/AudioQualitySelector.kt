package com.example.musicbase.data.settings

import com.example.musicbase.data.youtube.YouTubeAudioStream

enum class AudioQuality(val id: String) {
    HIGH("high"),
    NORMAL("normal"),
    DATA_SAVER("data_saver");

    companion object {
        fun fromId(raw: String?): AudioQuality {
            return entries.firstOrNull { it.id == raw } ?: HIGH
        }
    }
}

data class AudioPreferences(
    val quality: AudioQuality = AudioQuality.HIGH,
    val crossfadeSeconds: Int = 0,
    val normalizeVolume: Boolean = false,
    val autoplayEnabled: Boolean = true,
    val gaplessEnabled: Boolean = true,
    val monoAudioEnabled: Boolean = false,
    val streamFallbackEnabled: Boolean = true,
)

/**
 * Pure-Kotlin audio quality stream selector and crossfade gain curve calculator.
 */
object AudioQualitySelector {

    fun orderStreamsForQuality(
        streams: List<YouTubeAudioStream>,
        quality: AudioQuality,
    ): List<YouTubeAudioStream> {
        if (streams.size <= 1 || quality == AudioQuality.HIGH) return streams
        return when (quality) {
            AudioQuality.HIGH -> streams
            AudioQuality.DATA_SAVER -> {
                // Pick the lowest playable bitrate first, keeping higher bitrates as fallbacks
                val sorted = streams.sortedBy { if (it.bitrateKbps > 0) it.bitrateKbps else Int.MAX_VALUE }
                sorted
            }
            AudioQuality.NORMAL -> {
                // Prefer ~128 kbps streams closest to 128 kbps
                streams.sortedBy { stream ->
                    val kbps = if (stream.bitrateKbps > 0) stream.bitrateKbps else 128
                    kotlin.math.abs(kbps - 128)
                }
            }
        }
    }

    /**
     * Computes smooth volume scalar [0.08f..1.0f] for crossfade fade-in and fade-out windows.
     */
    fun computeCrossfadeVolume(
        positionMs: Long,
        durationMs: Long,
        crossfadeSeconds: Int,
    ): Float {
        if (crossfadeSeconds <= 0 || durationMs <= 0L) return 1f
        val fadeWindowMs = (crossfadeSeconds * 1000L).coerceAtMost(durationMs / 3L)
        if (fadeWindowMs < 500L) return 1f

        val fadeInFactor = if (positionMs in 0L until fadeWindowMs) {
            (positionMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0.15f, 1f)
        } else {
            1f
        }
        val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
        val fadeOutFactor = if (remainingMs < fadeWindowMs) {
            (remainingMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0.08f, 1f)
        } else {
            1f
        }
        return minOf(fadeInFactor, fadeOutFactor).coerceIn(0.08f, 1f)
    }
}
