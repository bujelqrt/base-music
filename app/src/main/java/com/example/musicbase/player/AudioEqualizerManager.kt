package com.example.musicbase.player

import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import java.util.concurrent.atomic.AtomicInteger

data class EqualizerBandState(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int,
)

data class EqualizerUiState(
    val isAvailable: Boolean = false,
    val isEnabled: Boolean = false,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bands: List<EqualizerBandState> = emptyList(),
    val presets: List<String> = emptyList(),
    val selectedPresetIndex: Int = -1,
)

/**
 * Publishes ExoPlayer's live audioSessionId from MusicService so AudioEqualizerManager
 * can attach Android's real hardware/DSP Equalizer directly to active playback.
 */
object AudioSessionRegistry {
    private val sessionIdRef = AtomicInteger(0)

    fun setSessionId(sessionId: Int) {
        sessionIdRef.set(sessionId)
    }

    fun currentSessionId(): Int = sessionIdRef.get()
}

class AudioEqualizerManager {

    private var equalizer: Equalizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var attachedSessionId: Int = 0
    private var selectedPresetIndex: Int = -1
    private var normalizeEnabled: Boolean = false

    fun refreshState(): EqualizerUiState {
        ensureAttached()
        return readState()
    }

    fun setEnabled(enabled: Boolean): EqualizerUiState {
        ensureAttached()
        try {
            equalizer?.enabled = enabled
        } catch (_: Exception) {
        }
        return readState()
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int): EqualizerUiState {
        ensureAttached()
        val eq = equalizer ?: return readState()
        try {
            val range = eq.bandLevelRange
            val clamped = levelMb.coerceIn(range[0].toInt(), range[1].toInt()).toShort()
            if (!eq.enabled) {
                eq.enabled = true
            }
            eq.setBandLevel(bandIndex.toShort(), clamped)
            selectedPresetIndex = -1
        } catch (_: Exception) {
        }
        return readState()
    }

    fun applyPreset(presetIndex: Int): EqualizerUiState {
        ensureAttached()
        val eq = equalizer ?: return readState()
        try {
            val count = eq.numberOfPresets.toInt()
            if (presetIndex in 0 until count) {
                if (!eq.enabled) {
                    eq.enabled = true
                }
                eq.usePreset(presetIndex.toShort())
                selectedPresetIndex = presetIndex
            }
        } catch (_: Exception) {
        }
        return readState()
    }

    fun setNormalizeVolume(enabled: Boolean) {
        normalizeEnabled = enabled
        ensureLoudnessAttached()
        try {
            loudnessEnhancer?.setTargetGain(if (enabled) NORMALIZE_GAIN_MB else 0)
            loudnessEnhancer?.enabled = enabled
        } catch (_: Exception) {
        }
    }

    fun release() {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        try {
            loudnessEnhancer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        loudnessEnhancer = null
        attachedSessionId = 0
        selectedPresetIndex = -1
    }

    private fun ensureLoudnessAttached() {
        val sessionId = AudioSessionRegistry.currentSessionId()
        if (sessionId <= 0) return
        if (loudnessEnhancer != null && attachedSessionId == sessionId) return
        try {
            loudnessEnhancer?.release()
        } catch (_: Exception) {
        }
        loudnessEnhancer = try {
            LoudnessEnhancer(sessionId).apply {
                setTargetGain(if (normalizeEnabled) NORMALIZE_GAIN_MB else 0)
                enabled = normalizeEnabled
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun ensureAttached() {
        val sessionId = AudioSessionRegistry.currentSessionId()
        if (sessionId <= 0) return
        if (equalizer != null && attachedSessionId == sessionId) return
        release()
        try {
            equalizer = Equalizer(0, sessionId)
            attachedSessionId = sessionId
        } catch (_: Exception) {
            equalizer = null
            attachedSessionId = 0
        }
        if (normalizeEnabled) {
            ensureLoudnessAttached()
        }
    }

    private fun readState(): EqualizerUiState {
        val eq = equalizer ?: return EqualizerUiState(isAvailable = false)
        return try {
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val bandCount = eq.numberOfBands.toInt().coerceIn(0, 10)
            val bands = (0 until bandCount).map { i ->
                EqualizerBandState(
                    index = i,
                    centerFreqHz = eq.getCenterFreq(i.toShort()) / 1000,
                    levelMb = eq.getBandLevel(i.toShort()).toInt(),
                )
            }
            val presetCount = eq.numberOfPresets.toInt().coerceIn(0, 16)
            val presets = (0 until presetCount).map { i ->
                eq.getPresetName(i.toShort())
            }
            EqualizerUiState(
                isAvailable = bands.isNotEmpty(),
                isEnabled = eq.enabled,
                minLevelMb = minMb,
                maxLevelMb = maxMb,
                bands = bands,
                presets = presets,
                selectedPresetIndex = selectedPresetIndex,
            )
        } catch (_: Exception) {
            EqualizerUiState(isAvailable = false)
        }
    }

    companion object {
        private const val NORMALIZE_GAIN_MB = 450
    }
}
