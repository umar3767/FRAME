package com.frame.eclipse.playback

/** Counts forward playhead movement between transport discontinuities. */
internal class PlaybackProgress {
    private var last = 0L
    private var playing = false
    private var advanced = 0L
    var moved = false
        private set

    fun reset(position: Long, active: Boolean) {
        advanced = 0
        jump(position, active)
    }

    fun jump(position: Long, active: Boolean) {
        last = position.coerceAtLeast(0)
        playing = active
    }

    fun sample(position: Long, active: Boolean, duration: Long): Boolean {
        val delta = if (playing) (position - last).coerceAtLeast(0) else 0L
        moved = delta > 0
        advanced = (advanced + delta).coerceAtMost(3000)
        jump(position, active)
        val threshold = if (duration > 0) minOf(duration, 3000) else 3000
        return delta > 0 && advanced >= threshold
    }
}
