package com.example.musicbase

import android.app.Application
import android.content.Context
import com.example.musicbase.data.library.UserLibraryStore
import com.example.musicbase.data.lyrics.LyricsClient
import com.example.musicbase.data.offline.OfflineDownloadStore
import com.example.musicbase.data.platform.SpotifyCatalog
import com.example.musicbase.data.settings.AudioSettingsStore
import com.example.musicbase.data.stats.ListeningStatsStore
import com.example.musicbase.data.youtube.HomeFeedCacheStore
import com.example.musicbase.data.youtube.YouTubeMusicClient
import com.example.musicbase.player.PlaybackCache

class AppContainer(context: Context) {
    val youTubeMusicClient: YouTubeMusicClient = YouTubeMusicClient()
    val playbackCache: PlaybackCache by lazy { PlaybackCache(context.applicationContext) }
    val homeFeedCacheStore: HomeFeedCacheStore = HomeFeedCacheStore(context.applicationContext)
    val userLibraryStore: UserLibraryStore = UserLibraryStore(context.applicationContext)
    val listeningStatsStore: ListeningStatsStore = ListeningStatsStore(context.applicationContext)
    val audioSettingsStore: AudioSettingsStore = AudioSettingsStore(context.applicationContext)
    val offlineDownloadStore: OfflineDownloadStore = OfflineDownloadStore(context.applicationContext)
    val lyricsClient: LyricsClient = LyricsClient()
    val platformCatalog: SpotifyCatalog = SpotifyCatalog()
}

class MusicBaseApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
