package com.example.musicbase

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.musicbase.player.PlayerViewModel
import com.example.musicbase.ui.MusicApp
import com.example.musicbase.ui.theme.MusicBaseTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        val app = application as MusicBaseApplication

        setContent {
            MusicBaseTheme {
                val playerViewModel: PlayerViewModel = viewModel(
                    factory = PlayerViewModel.provideFactory(
                        appContext = applicationContext,
                        playbackCache = app.container.playbackCache,
                        youTubeMusicClient = app.container.youTubeMusicClient,
                        homeFeedCacheStore = app.container.homeFeedCacheStore,
                        userLibraryStore = app.container.userLibraryStore,
                        listeningStatsStore = app.container.listeningStatsStore,
                        audioSettingsStore = app.container.audioSettingsStore,
                        offlineDownloadStore = app.container.offlineDownloadStore,
                        lyricsClient = app.container.lyricsClient,
                        platformCatalog = app.container.platformCatalog,
                    ),
                )
                MusicApp(viewModel = playerViewModel)
            }
        }
    }
}
