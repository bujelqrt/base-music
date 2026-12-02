package com.example.musicbase

import android.app.Application
import android.content.Context
import com.example.musicbase.data.LocalMusicRepository
import com.example.musicbase.data.MusicRepository
import com.example.musicbase.data.youtube.YouTubeMusicClient

class AppContainer(context: Context) {
    val musicRepository: MusicRepository = LocalMusicRepository(context.applicationContext)
    val youTubeMusicClient: YouTubeMusicClient = YouTubeMusicClient()
}

class MusicBaseApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
