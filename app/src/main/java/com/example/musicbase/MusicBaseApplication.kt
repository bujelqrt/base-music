package com.example.musicbase

import android.app.Application
import android.content.Context
import com.example.musicbase.data.library.UserLibraryStore
import com.example.musicbase.data.youtube.YouTubeMusicClient

class AppContainer(context: Context) {
    val youTubeMusicClient: YouTubeMusicClient = YouTubeMusicClient()
    val userLibraryStore: UserLibraryStore = UserLibraryStore(context.applicationContext)
}

class MusicBaseApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
