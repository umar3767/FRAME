package com.frame.eclipse.playback

/** One foreground player owns the active pointer and any temporary speed change. */
internal class VideoGestures(private val setSpeed: (Float) -> Unit) {
    private var owner: Long? = null
    private var restoreSpeed: Float? = null
    var generation = 0L
        private set

    fun begin(pointer: Long): Long {
        cancel()
        owner = pointer
        return generation
    }

    fun owns(pointer: Long, session: Long) = owner == pointer && session == generation

    fun accelerate(pointer: Long, session: Long, current: Float, requested: Float): Boolean {
        if (!owns(pointer, session) || restoreSpeed != null || requested <= current) return false
        restoreSpeed = current
        setSpeed(requested)
        return true
    }

    fun cancel() {
        owner = null
        generation++
        val prior = restoreSpeed ?: return
        restoreSpeed = null
        setSpeed(prior)
    }
}
