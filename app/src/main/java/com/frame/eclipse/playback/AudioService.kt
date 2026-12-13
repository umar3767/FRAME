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
import com.frame.eclipse.domain.Rules
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

@androidx.annotation.OptIn(UnstableApi::class)
class AudioService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private lateinit var session: MediaSession
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app
        get() = application as FrameApp

    private val visited = linkedSetOf<String>()

    private fun queueIds() = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }

    private fun installOrder(ids: List<String>, order: List<String>) {
        player.setShuffleOrder(androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder(
            QueueOrder.indices(ids, order), kotlin.random.Random.nextLong()))
    }

    private fun shuffleRemaining() {
        val ids = queueIds()
        installOrder(ids, QueueOrder.start(ids, visited, player.currentMediaItem?.mediaId))
    }

    private var queueGeneration = 0L
    private var sleepJob: Job? = null
    private var sleepAt = 0L
    private var equalizer: Equalizer? = null

    companion object {
        const val SLEEP = "frame.sleep"
        const val EQ = "frame.eq"
    }

    private val pauseForVideo: () -> Unit = { player.pause() }
    private lateinit var positions: PlayerPositions

    override fun onCreate() {
        super.onCreate()
        val attributes =
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()
        player =
            ExoPlayer.Builder(this)
                .setAudioAttributes(attributes, true)
                .setHandleAudioBecomingNoisy(true)
                .setMaxSeekToPreviousPositionMs(3000L)
                .setSeekBackIncrementMs(10000)
                .setSeekForwardIncrementMs(10000)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build()
        app.playbackOwner.attachAudio(pauseForVideo)
        positions = PlayerPositions(player, app)
        player.addListener(positions)
        player.addListener(
            object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    mediaItem?.mediaId?.let(visited::add)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) player.pause()
                }

                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    equalizer?.release()
                    equalizer = null
                }

                override fun onEvents(player: Player, events: Player.Events) {
                    if (
                        !events.containsAny(
                            Player.EVENT_TIMELINE_CHANGED,
                            Player.EVENT_MEDIA_ITEM_TRANSITION,
                            Player.EVENT_REPEAT_MODE_CHANGED,
                            Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                            Player.EVENT_PLAYBACK_PARAMETERS_CHANGED,
                        )
                    )
                        return
                    queueGeneration++
                    val ids = queueIds()
                    val current = player.currentMediaItem?.mediaId
                    val repeat = player.repeatMode
                    val shuffle = player.shuffleModeEnabled
                    val speed = player.playbackParameters.speed
                    val order = if (shuffle) playbackIndices(player).map(ids::get) else emptyList()
                    app.saveAudioQueue(ids, current, repeat, shuffle, speed, order)
                }
            }
        )
        scope.launch {
            val generation = queueGeneration
            val saved = app.prefs.values.first()
            val ids = saved[Preferences.audioQueue].orEmpty().split(',').filter(String::isNotEmpty)
            val media =
                withContext(Dispatchers.IO) {
                    ids.mapNotNull { app.db.catalog().find(it) }
                        .filter { !it.video && app.media.file(it).isFile }
                }
            if (queueGeneration == generation && player.mediaItemCount == 0 && media.isNotEmpty()) {
                val index =
                    media.indexOfFirst { it.id == saved[Preferences.currentAudio] }.coerceAtLeast(0)
                val current = media[index]
                player.setMediaItems(
                    media.map { app.media.playbackItem(it) },
                    index,
                    Rules.resume(current.position, current.duration, current.playbackComplete),
                )
                player.repeatMode =
                    (saved[Preferences.repeatMode] ?: Player.REPEAT_MODE_OFF).coerceIn(0, 2)
                if (saved[Preferences.shuffleEnabled] == true) {
                    val available = media.map { it.id }
                    val order = saved[Preferences.shuffleOrder].orEmpty().split(',').filter(String::isNotEmpty)
                        .ifEmpty { QueueOrder.start(available, emptyList(), current.id) }
                    installOrder(available, order)
                    val availableIds = available.toHashSet()
                    visited.addAll(order.takeWhile { it != current.id }.filter(availableIds::contains))
                    player.shuffleModeEnabled = true
                }
                player.setPlaybackSpeed((saved[Preferences.audioSpeed] ?: 1f).coerceIn(.25f, 3f))
                player.prepare()
            }
        }
        // Route system media buttons, Bluetooth and MediaController play through the same owner.
        val sessionPlayer = object : ForwardingSimpleBasePlayer(player) {
            override fun handleSetShuffleModeEnabled(shuffleModeEnabled: Boolean): ListenableFuture<*> {
                if (shuffleModeEnabled && !player.shuffleModeEnabled) shuffleRemaining()
                return super.handleSetShuffleModeEnabled(shuffleModeEnabled)
            }

            override fun handleSetMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long): ListenableFuture<*> {
                visited.clear()
                val applied = super.handleSetMediaItems(mediaItems, startIndex, startPositionMs)
                if (player.shuffleModeEnabled) shuffleRemaining()
                return applied
            }

            override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
                if (playWhenReady && !app.playbackOwner.audioAllowed) return Futures.immediateVoidFuture()
                if (playWhenReady && player.playbackState == Player.STATE_ENDED && player.currentMediaItem != null)
                    player.seekToDefaultPosition(player.currentMediaItemIndex)
                return super.handleSetPlayWhenReady(playWhenReady)
            }
        }
        session =
            MediaSession.Builder(this, sessionPlayer)
                .setCallback(
                    object : MediaSession.Callback {
                        override fun onConnect(
                            session: MediaSession,
                            controller: MediaSession.ControllerInfo,
                        ): MediaSession.ConnectionResult {
                            val internal =
                                controller.packageName == packageName &&
                                    controller.uid == android.os.Process.myUid()
                            if (!internal && !controller.isTrusted)
                                return MediaSession.ConnectionResult.reject()
                            val commands =
                                MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                            val transport =
                                MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                            if (internal) {
                                commands
                                    .add(SessionCommand(SLEEP, Bundle.EMPTY))
                                    .add(SessionCommand(EQ, Bundle.EMPTY))
                            } else {
                                transport
                                    .remove(Player.COMMAND_SET_MEDIA_ITEM)
                                    .remove(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                            }
                            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                                .setAvailableSessionCommands(commands.build())
                                .setAvailablePlayerCommands(transport.build())
                                .build()
                        }

                        override fun onCustomCommand(
                            session: MediaSession,
                            controller: MediaSession.ControllerInfo,
                            command: SessionCommand,
                            args: Bundle,
                        ): ListenableFuture<SessionResult> {
                            var result = SessionResult.RESULT_SUCCESS
                            val response = Bundle()
                            when (command.customAction) {
                                SLEEP -> {
                                    val minutes = args.getInt("minutes", -1)
                                    if (minutes in 0..180) {
                                        sleepJob?.cancel()
                                        sleepAt =
                                            if (minutes == 0) 0
                                            else SystemClock.elapsedRealtime() + minutes * 60_000L
                                        if (minutes > 0)
                                            sleepJob =
                                                scope.launch {
                                                    while (
                                                        SystemClock.elapsedRealtime() < sleepAt
                                                    ) delay(
                                                        minOf(
                                                            1000,
                                                            sleepAt - SystemClock.elapsedRealtime(),
                                                        )
                                                    )
                                                    player.pause()
                                                    sleepAt = 0
                                                }
                                    }
                                    response.putLong("deadline", sleepAt)
                                }
                                EQ ->
                                    try {
                                        val fx =
                                            equalizer
                                                ?: Equalizer(0, player.audioSessionId).also {
                                                    equalizer = it
                                                }
                                        val names =
                                            (0 until fx.numberOfPresets).map {
                                                fx.getPresetName(it.toShort())
                                            }
                                        check(names.isNotEmpty())
                                        response.putStringArrayList("presets", ArrayList(names))
                                        if (args.containsKey("preset")) {
                                            val index = args.getInt("preset")
                                            if (index == -1) fx.enabled = false
                                            else {
                                                require(index in names.indices)
                                                fx.usePreset(index.toShort())
                                                fx.enabled = true
                                            }
                                        }
                                    } catch (_: Exception) {
                                        result = SessionError.ERROR_NOT_SUPPORTED
                                    }
                                else -> result = SessionError.ERROR_NOT_SUPPORTED
                            }
                            return Futures.immediateFuture(SessionResult(result, response))
                        }
                    }
                )
                .build()
        scope.launch {
            while (isActive) {
                delay(5000)
                if (player.isPlaying)
                    positions.checkpoint()
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        app.playbackOwner.detachAudio(pauseForVideo)
        sleepJob?.cancel()
        equalizer?.release()
        positions.checkpoint()
        player.removeListener(positions)
        session.release()
        player.release()
        scope.cancel()
        super.onDestroy()
    }
}
