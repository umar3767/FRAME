package com.frame.eclipse.playback

import android.content.Intent
import android.media.audiofx.Equalizer
import android.os.Bundle
import android.os.SystemClock
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.*
import com.frame.eclipse.FrameApp
import com.frame.eclipse.data.Preferences
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.*

@androidx.annotation.OptIn(UnstableApi::class)
class AudioService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private lateinit var session: MediaSession
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app get() = application as FrameApp
    private var sleepJob: Job? = null
    private var sleepAt = 0L
    private var equalizer: Equalizer? = null
    companion object { const val SLEEP = "frame.sleep"; const val EQ = "frame.eq" }
    private fun remember(id: String?, position: Long) {
        if (id != null) scope.launch { app.db.catalog().position(id, position.coerceAtLeast(0), System.currentTimeMillis()) }
    }
    override fun onCreate() {
        super.onCreate()
        val attributes = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()
        player = ExoPlayer.Builder(this).setAudioAttributes(attributes,true).setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10000).setSeekForwardIncrementMs(10000).setWakeMode(C.WAKE_MODE_LOCAL).build()
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (player.playbackState != Player.STATE_IDLE) remember(player.currentMediaItem?.mediaId,player.currentPosition)
            }
            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo,newPosition: Player.PositionInfo,reason: Int) {
                if (oldPosition.mediaItem?.mediaId != newPosition.mediaItem?.mediaId)
                    remember(oldPosition.mediaItem?.mediaId,oldPosition.positionMs)
                remember(newPosition.mediaItem?.mediaId,newPosition.positionMs)
            }
            override fun onAudioSessionIdChanged(audioSessionId: Int) { equalizer?.release(); equalizer = null }
            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                val ids = (0 until player.mediaItemCount).joinToString(",") { player.getMediaItemAt(it).mediaId }
                scope.launch { app.prefs.set(Preferences.audioQueue, ids) }
            }
        })
        session = MediaSession.Builder(this,player).setCallback(object : MediaSession.Callback {
            override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
                val internal = controller.packageName == packageName && controller.uid == android.os.Process.myUid()
                if (!internal && !controller.isTrusted) return MediaSession.ConnectionResult.reject()
                val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                val transport = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                if (internal) {
                    commands.add(SessionCommand(SLEEP,Bundle.EMPTY)).add(SessionCommand(EQ,Bundle.EMPTY))
                } else {
                    transport.remove(Player.COMMAND_SET_MEDIA_ITEM).remove(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                }
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(commands.build()).setAvailablePlayerCommands(transport.build()).build()
            }
            override fun onCustomCommand(session: MediaSession, controller: MediaSession.ControllerInfo,
                command: SessionCommand, args: Bundle): ListenableFuture<SessionResult> {
                var result = SessionResult.RESULT_SUCCESS
                val response = Bundle()
                when (command.customAction) {
                    SLEEP -> {
                        val minutes = args.getInt("minutes",-1)
                        if (minutes in 0..180) {
                            sleepJob?.cancel()
                            sleepAt = if (minutes == 0) 0 else SystemClock.elapsedRealtime() + minutes * 60_000L
                            if (minutes > 0) sleepJob = scope.launch {
                                while (SystemClock.elapsedRealtime() < sleepAt) delay(minOf(1000, sleepAt-SystemClock.elapsedRealtime()))
                                player.pause(); sleepAt = 0
                            }
                        }
                        response.putLong("deadline",sleepAt)
                    }
                    EQ -> try {
                        val fx = equalizer ?: Equalizer(0,player.audioSessionId).also { equalizer = it }
                        val names = (0 until fx.numberOfPresets).map { fx.getPresetName(it.toShort()) }
                        check(names.isNotEmpty())
                        response.putStringArrayList("presets",ArrayList(names))
                        if (args.containsKey("preset")) {
                            val index = args.getInt("preset")
                            if (index == -1) fx.enabled = false
                            else { require(index in names.indices); fx.usePreset(index.toShort()); fx.enabled = true }
                        }
                    } catch (_: Exception) { result = SessionError.ERROR_NOT_SUPPORTED }
                    else -> result = SessionError.ERROR_NOT_SUPPORTED
                }
                return Futures.immediateFuture(SessionResult(result,response))
            }
        }).build()
        scope.launch { while (isActive) { delay(5000); if (player.isPlaying) remember(player.currentMediaItem?.mediaId,player.currentPosition) } }
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = session
    override fun onTaskRemoved(rootIntent: Intent?) { if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf() }
    override fun onDestroy() {
        sleepJob?.cancel(); equalizer?.release()
        session.release(); player.release(); scope.cancel()
        super.onDestroy()
    }
}
