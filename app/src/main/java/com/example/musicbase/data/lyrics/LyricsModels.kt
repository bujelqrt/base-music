package com.example.musicbase.data.lyrics

data class LyricsLine(
    val timeMs: Long,
    val text: String,
)

data class TrackLyrics(
    val lines: List<LyricsLine>,
    val isSynced: Boolean,
)

data class LyricsCandidate(
    val trackName: String,
    val artistName: String,
    val durationSec: Long,
    val syncedLyrics: String,
    val plainLyrics: String,
)
