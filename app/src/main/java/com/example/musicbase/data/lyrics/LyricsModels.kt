package com.example.musicbase.data.lyrics

data class LyricsWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
)

data class LyricsLine(
    val timeMs: Long,
    val text: String,
    val endTimeMs: Long = -1L,
    val words: List<LyricsWord> = emptyList(),
)

data class TrackLyrics(
    val lines: List<LyricsLine>,
    val isSynced: Boolean,
    val hasWordSync: Boolean = false,
)

data class LyricsCandidate(
    val trackName: String,
    val artistName: String,
    val durationSec: Long,
    val syncedLyrics: String,
    val plainLyrics: String,
    val lyricsFile: String = "",
)
