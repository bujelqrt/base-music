package com.example.musicbase.data.settings

import android.content.Context

class AudioSettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AudioPreferences {
        return AudioPreferences(
            quality = AudioQuality.fromId(prefs.getString(KEY_QUALITY, AudioQuality.HIGH.id)),
            crossfadeSeconds = prefs.getInt(KEY_CROSSFADE_SEC, 0).coerceIn(0, 10),
            normalizeVolume = prefs.getBoolean(KEY_NORMALIZE_VOLUME, false),
        )
    }

    fun save(settings: AudioPreferences) {
        prefs.edit()
            .putString(KEY_QUALITY, settings.quality.id)
            .putInt(KEY_CROSSFADE_SEC, settings.crossfadeSeconds.coerceIn(0, 10))
            .putBoolean(KEY_NORMALIZE_VOLUME, settings.normalizeVolume)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "buzzle_audio_prefs"
        private const val KEY_QUALITY = "audio_quality"
        private const val KEY_CROSSFADE_SEC = "crossfade_seconds"
        private const val KEY_NORMALIZE_VOLUME = "normalize_volume"
    }
}
