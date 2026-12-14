package com.frame.eclipse.playback

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class ScrubFramesTest {
    @Test fun throttlesEvenCacheHitsAndEvictsLeastRecentlyUsedFrames() = runBlocking {
        var clock = 0L
        val loads = mutableListOf<Long>()
        val frames = ScrubFrames<Long>({ clock }, { clock += it }) {
            loads.add(it)
            clock += 25
            it
        }
        val displayed = mutableListOf<Long>()
        for (ms in listOf(0L, 199, 200, 400, 600, 800, 1000, 1200, 1400, 0, 1600, 200)) {
            assertEquals(ms / 200 * 200, frames.at { ms })
            displayed.add(clock)
        }
        assertTrue(displayed.zipWithNext().all { (a, b) -> b - a >= 200 })
        assertEquals(listOf(0L, 200, 400, 600, 800, 1000, 1200, 1400, 1600, 200), loads)
    }

    @Test fun cancellationDuringDecodeNeverPublishesOrCachesTheLateFrame() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        var attempts = 0
        val frames = ScrubFrames<String>({ 0L }, {}) {
            if (++attempts == 1) {
                started.complete(Unit)
                withContext(NonCancellable) { finish.await() }
                "late"
            } else "current"
        }
        val stale = launch { frames.at { 200L }; fail("Cancelled frame published") }
        started.await()
        stale.cancel()
        finish.complete(Unit)
        stale.join()
        assertEquals("current", frames.at { 200L })
        assertEquals(2, attempts)
    }
}
