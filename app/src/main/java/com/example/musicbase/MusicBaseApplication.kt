package com.example.musicbase

import android.app.Application
import android.content.Context
import com.example.musicbase.data.LocalMusicRepository
import com.example.musicbase.data.MusicRepository

class AppContainer(context: Context) {
    val musicRepository: MusicRepository = LocalMusicRepository(context.applicationContext)
}

class MusicBaseApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
