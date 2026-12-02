package com.example.musicbase.data

interface MusicRepository {
    suspend fun loadTracks(): List<Track>
}
