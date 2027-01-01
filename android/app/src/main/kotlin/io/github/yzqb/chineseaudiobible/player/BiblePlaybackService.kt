package io.github.yzqb.chineseaudiobible.player

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import io.github.yzqb.chineseaudiobible.AudioBibleApp
import io.github.yzqb.chineseaudiobible.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class BiblePlaybackService : MediaSessionService() {

    companion object {
        private const val ACTION_SEEK_BACK = "io.github.yzqb.chineseaudiobible.ACTION_SEEK_BACK"
        private const val ACTION_SEEK_FORWARD = "io.github.yzqb.chineseaudiobible.ACTION_SEEK_FORWARD"
        private const val ACTION_PREV_CHAPTER = "io.github.yzqb.chineseaudiobible.ACTION_PREV_CHAPTER"
        private const val ACTION_NEXT_CHAPTER = "io.github.yzqb.chineseaudiobible.ACTION_NEXT_CHAPTER"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    @Volatile
    private var currentSeekIncrementSec: Int = 10

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val app = application as AudioBibleApp
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()

        val routingDataSourceFactory = ZipAudioDataSource.RoutingFactory(
            audioPackManager = app.audioPackManager,
            fallbackFactory = DefaultDataSource.Factory(this)
        )
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(routingDataSourceFactory)

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(SessionCommand(ACTION_SEEK_BACK, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_SEEK_FORWARD, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_PREV_CHAPTER, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_NEXT_CHAPTER, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                val deltaMs = currentSeekIncrementSec * 1000L
                when (customCommand.customAction) {
                    ACTION_SEEK_BACK -> {
                        val target = (session.player.currentPosition - deltaMs).coerceAtLeast(0L)
                        session.player.seekTo(target)
                    }
                    ACTION_SEEK_FORWARD -> {
                        val dur = session.player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                        val target = (session.player.currentPosition + deltaMs).coerceAtMost(dur)
                        session.player.seekTo(target)
                    }
                    ACTION_PREV_CHAPTER -> {
                        app.playerController.skipToPreviousChapter()
                    }
                    ACTION_NEXT_CHAPTER -> {
                        app.playerController.skipToNextChapter()
                    }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        }

        val session = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(callback)
            .build()
        mediaSession = session

        updateNotificationButtons(session, currentSeekIncrementSec, isTraditional = false)

        // Dynamically update notification rewind/forward buttons whenever user changes seek seconds or language
        serviceScope.launch {
            app.userPreferences.settingsFlow
                .map { it.seekIncrementSeconds to it.isTraditional }
                .distinctUntilChanged()
                .collect { (sec, isTc) ->
                    currentSeekIncrementSec = sec
                    mediaSession?.let { updateNotificationButtons(it, sec, isTc) }
                }
        }
    }

    @OptIn(UnstableApi::class)
    private fun updateNotificationButtons(session: MediaSession, seconds: Int, isTraditional: Boolean) {
        val backIcon = when (seconds) {
            5 -> CommandButton.ICON_SKIP_BACK_5
            10 -> CommandButton.ICON_SKIP_BACK_10
            15 -> CommandButton.ICON_SKIP_BACK_15
            else -> CommandButton.ICON_SKIP_BACK
        }
        val forwardIcon = when (seconds) {
            5 -> CommandButton.ICON_SKIP_FORWARD_5
            10 -> CommandButton.ICON_SKIP_FORWARD_10
            15 -> CommandButton.ICON_SKIP_FORWARD_15
            else -> CommandButton.ICON_SKIP_FORWARD
        }

        val rewindBtn = CommandButton.Builder(backIcon)
            .setDisplayName("快退 $seconds 秒")
            .setSessionCommand(SessionCommand(ACTION_SEEK_BACK, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_BACK)
            .build()

        val forwardBtn = CommandButton.Builder(forwardIcon)
            .setDisplayName(if (isTraditional) "快進 $seconds 秒" else "快进 $seconds 秒")
            .setSessionCommand(SessionCommand(ACTION_SEEK_FORWARD, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_FORWARD)
            .build()

        val prevChBtn = CommandButton.Builder(CommandButton.ICON_PREVIOUS)
            .setDisplayName("上一章")
            .setSessionCommand(SessionCommand(ACTION_PREV_CHAPTER, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_BACK_SECONDARY)
            .build()

        val nextChBtn = CommandButton.Builder(CommandButton.ICON_NEXT)
            .setDisplayName("下一章")
            .setSessionCommand(SessionCommand(ACTION_NEXT_CHAPTER, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_FORWARD_SECONDARY)
            .build()

        session.setMediaButtonPreferences(listOf(rewindBtn, forwardBtn, prevChBtn, nextChBtn))
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val app = application as AudioBibleApp
        app.playerController.onTaskRemoved()
        mediaSession?.run {
            player.playWhenReady = false
            player.stop()
            player.clearMediaItems()
            player.release()
            release()
        }
        mediaSession = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        mediaSession?.run {
            player.stop()
            player.clearMediaItems()
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
