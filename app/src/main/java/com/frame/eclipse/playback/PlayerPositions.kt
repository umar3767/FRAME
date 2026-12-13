package com.frame.eclipse.playback

import androidx.media3.common.Player
import com.frame.eclipse.FrameApp
import com.frame.eclipse.domain.Rules

/** Listens on the player's application looper. Seeks save position without creating history. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class PlayerPositions(private val player: Player, private val app: FrameApp) : Player.Listener {
    private val progress = PlaybackProgress()
    private var id = player.currentMediaItem?.mediaId
    private var duration = player.duration

    init {
        progress.reset(player.currentPosition, player.isPlaying)
    }

    private fun save(position: Long, active: Boolean, seek: Boolean = false) {
        val mediaId = id ?: return
        val ms = if (duration > 0) position.coerceIn(0, duration) else position.coerceAtLeast(0)
        val meaningful = progress.sample(ms, active, duration)
        val complete = when {
            duration <= 0 -> null
            progress.moved -> Rules.nearEnd(ms, duration)
            seek && !Rules.nearEnd(ms, duration) -> false
            else -> null
        }
        app.savePosition(mediaId, ms, meaningful, complete)
    }

    fun checkpoint() {
        if (id == player.currentMediaItem?.mediaId) {
            duration = player.duration.takeIf { it > 0 } ?: duration
            save(player.currentPosition, player.isPlaying)
        }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) = checkpoint()

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int,
    ) {
        if (oldPosition.mediaItem?.mediaId == id) save(oldPosition.positionMs, false)
        val next = newPosition.mediaItem?.mediaId
        if (next != id) progress.reset(newPosition.positionMs, player.isPlaying)
        else progress.jump(newPosition.positionMs, player.isPlaying)
        id = next
        duration = player.duration
        save(newPosition.positionMs, player.isPlaying, seek = reason == Player.DISCONTINUITY_REASON_SEEK)
    }

    override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
        // Initial prepare can send a transition without a position discontinuity.
        if (mediaItem?.mediaId != id) {
            id = mediaItem?.mediaId
            duration = player.duration
            progress.reset(player.currentPosition, player.isPlaying)
        }
    }
}
