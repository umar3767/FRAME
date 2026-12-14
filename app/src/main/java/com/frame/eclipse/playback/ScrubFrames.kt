package com.frame.eclipse.playback

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Per video. Serialize native decoders even when an interrupted drag is immediately retried. */
internal class ScrubFrames<T : Any>(
    private val now: () -> Long,
    private val sleep: suspend (Long) -> Unit = { delay(it) },
    private val decode: suspend (Long) -> T?,
) {
    private val mutex = Mutex()
    private val frames = LinkedHashMap<Long, T>(8, .75f, true)
    private var nextFrameAt: Long? = null

    suspend fun at(latestPosition: () -> Long?): T? = mutex.withLock {
        nextFrameAt?.let { deadline ->
            val remaining = deadline - now()
            if (remaining > 0) sleep(remaining)
        }
        currentCoroutineContext().ensureActive()
        val position = latestPosition() ?: return@withLock null
        val key = position / 200 * 200
        try {
            frames[key] ?: decode(key)?.also {
                currentCoroutineContext().ensureActive()
                if (frames.size == 8) frames.remove(frames.keys.first())
                frames[key] = it
            }
        } finally {
            nextFrameAt = now() + 200
        }
    }
}
