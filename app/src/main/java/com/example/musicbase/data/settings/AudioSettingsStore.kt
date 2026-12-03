package com.example.musicbase.data.settings

import android.content.Context

class AudioSettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AudioPreferences {
        return AudioPreferences(
            quality = AudioQuality.fromId(prefs.getString(KEY_QUALITY, AudioQuality.HIGH.id)),
            crossfadeSeconds = prefs.getInt(KEY_CROSSFADE_SEC, 0).coerceIn(0, 10),
            normalizeVolume = prefs.getBoolean(KEY_NORMALIZE_VOLUME, false),
            autoplayEnabled = prefs.getBoolean(KEY_AUTOPLAY, true),
            gaplessEnabled = prefs.getBoolean(KEY_GAPLESS, true),
            monoAudioEnabled = prefs.getBoolean(KEY_MONO_AUDIO, false),
            streamFallbackEnabled = prefs.getBoolean(KEY_STREAM_FALLBACK, true),
        )
    }

    fun save(settings: AudioPreferences) {
        prefs.edit()
            .putString(KEY_QUALITY, settings.quality.id)
            .putInt(KEY_CROSSFADE_SEC, settings.crossfadeSeconds.coerceIn(0, 10))
            .putBoolean(KEY_NORMALIZE_VOLUME, settings.normalizeVolume)
            .putBoolean(KEY_AUTOPLAY, settings.autoplayEnabled)
            .putBoolean(KEY_GAPLESS, settings.gaplessEnabled)
            .putBoolean(KEY_MONO_AUDIO, settings.monoAudioEnabled)
            .putBoolean(KEY_STREAM_FALLBACK, settings.streamFallbackEnabled)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "buzzle_audio_prefs"
        private const val KEY_QUALITY = "audio_quality"
        private const val KEY_CROSSFADE_SEC = "crossfade_seconds"
        private const val KEY_NORMALIZE_VOLUME = "normalize_volume"
        private const val KEY_AUTOPLAY = "autoplay_enabled"
        private const val KEY_GAPLESS = "gapless_enabled"
        private const val KEY_MONO_AUDIO = "mono_audio_enabled"
        private const val KEY_STREAM_FALLBACK = "stream_fallback_enabled"
    }
}
