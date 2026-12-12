package com.frame.eclipse.playback

/** Activity and MediaSessionService both issue transport commands on the main looper. */
internal class PlaybackOwner {
    private var pauseAudio: (() -> Unit)? = null
    private var pauseVideo: (() -> Unit)? = null
    val audioAllowed: Boolean get() = pauseVideo == null

    fun attachAudio(pause: () -> Unit) {
        pauseAudio = pause
        if (!audioAllowed) pause()
    }

    fun detachAudio(pause: () -> Unit) {
        if (pauseAudio === pause) pauseAudio = null
    }

    fun openVideo(pause: () -> Unit) {
        if (pauseVideo === pause) return
        val previous = pauseVideo
        pauseVideo = pause
        previous?.invoke()
        pauseAudio?.invoke()
    }

    fun ownsVideo(pause: () -> Unit) = pauseVideo === pause

    fun closeVideo(pause: () -> Unit) {
        if (ownsVideo(pause)) pauseVideo = null
    }

    fun chooseAudio() {
        val previous = pauseVideo
        pauseVideo = null
        previous?.invoke()
    }
}
