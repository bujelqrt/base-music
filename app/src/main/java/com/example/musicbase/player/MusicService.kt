package com.example.musicbase.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.musicbase.MainActivity
import com.example.musicbase.MusicBaseApplication
import com.example.musicbase.R
import com.example.musicbase.data.settings.AudioSettingsStore
import java.util.concurrent.atomic.AtomicReference

/**
 * Bridges notification / lockscreen / Bluetooth Next & Previous button events
 * from MusicService's ForwardingPlayer straight to PlayerViewModel's smart queue.
 */
object MediaControlCallbackRegistry {
    private val skipNextRef = AtomicReference<(() -> Unit)?>(null)
    private val skipPreviousRef = AtomicReference<(() -> Unit)?>(null)

    fun register(onSkipNext: () -> Unit, onSkipPrevious: () -> Unit) {
        skipNextRef.set(onSkipNext)
        skipPreviousRef.set(onSkipPrevious)
    }

    fun clear() {
        skipNextRef.set(null)
        skipPreviousRef.set(null)
    }

    fun triggerSkipNext(): Boolean {
        val action = skipNextRef.get() ?: return false
        action()
        return true
    }

    fun triggerSkipPrevious(): Boolean {
        val action = skipPreviousRef.get() ?: return false
        action()
        return true
    }
}

class MusicService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var artworkBitmapLoader: SquareArtworkBitmapLoader? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        MonoAudioRegistry.setEnabled(AudioSettingsStore(this).load().monoAudioEnabled)

        val playbackCache = (application as MusicBaseApplication).container.playbackCache
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val dataSourceFactory = DefaultDataSource.Factory(
            this,
            playbackCache.dataSourceFactory,
        )

        val monoAudioProcessor = MonoAudioProcessor()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioOutputPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                    .setAudioProcessors(arrayOf<AudioProcessor>(monoAudioProcessor))
                    .build()
            }
        }

        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val generatedSessionId = audioManager?.generateAudioSessionId() ?: AudioManager.ERROR
        if (generatedSessionId != AudioManager.ERROR && generatedSessionId > 0) {
            exoPlayer.audioSessionId = generatedSessionId
            AudioSessionRegistry.setSessionId(generatedSessionId)
        } else if (exoPlayer.audioSessionId > 0) {
            AudioSessionRegistry.setSessionId(exoPlayer.audioSessionId)
        }
        exoPlayer.addListener(
            object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    if (audioSessionId > 0) {
                        AudioSessionRegistry.setSessionId(audioSessionId)
                    }
                }
            },
        )

        // Keep Next & Previous always enabled on the media notification, lockscreen, and headset controls
        val sessionPlayer = object : ForwardingPlayer(exoPlayer) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands()
                    .buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    -> true
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun hasNextMediaItem(): Boolean = true

            override fun hasPreviousMediaItem(): Boolean = true

            override fun seekToNext() {
                if (!MediaControlCallbackRegistry.triggerSkipNext()) {
                    super.seekToNext()
                }
            }

            override fun seekToNextMediaItem() {
                if (!MediaControlCallbackRegistry.triggerSkipNext()) {
                    super.seekToNextMediaItem()
                }
            }

            override fun seekToPrevious() {
                if (!MediaControlCallbackRegistry.triggerSkipPrevious()) {
                    super.seekToPrevious()
                }
            }

            override fun seekToPreviousMediaItem() {
                if (!MediaControlCallbackRegistry.triggerSkipPrevious()) {
                    super.seekToPreviousMediaItem()
                }
            }
        }

        val sessionActivityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            sessionActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val loader = SquareArtworkBitmapLoader()
        artworkBitmapLoader = loader

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(sessionActivity)
            .setBitmapLoader(loader)
            .build()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification)
            }
        setMediaNotificationProvider(notificationProvider)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        AudioSessionRegistry.setSessionId(0)
        artworkBitmapLoader?.shutdown()
        artworkBitmapLoader = null
        super.onDestroy()
    }
}
