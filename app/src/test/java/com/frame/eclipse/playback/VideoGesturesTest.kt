package com.frame.eclipse.playback

import org.junit.Assert.*
import org.junit.Test

class VideoGesturesTest {
    @Test fun previousSpeedIsRestoredOnlyOnceAndLateCallbacksAreIgnored() {
        val speeds = mutableListOf<Float>()
        val gestures = VideoGestures { speeds.add(it) }
        val first = gestures.begin(2)
        assertFalse(gestures.accelerate(3, first, 1.25f, 2f))
        assertTrue(gestures.accelerate(2, first, 1.25f, 2f))
        gestures.cancel()
        gestures.cancel()
        val second = gestures.begin(2)
        assertFalse(gestures.accelerate(2, first, 1.25f, 2f))
        assertTrue(gestures.owns(2, second))
        assertEquals(listOf(2f, 1.25f), speeds)
    }

    @Test fun slowerHoldCannotReduceSpeedOrRestoreOverNextGesture() {
        val speeds = mutableListOf<Float>()
        val gestures = VideoGestures { speeds.add(it) }
        val first = gestures.begin(1)
        assertFalse(gestures.accelerate(1, first, 2.5f, 2f))
        assertTrue(speeds.isEmpty())
        assertTrue(gestures.accelerate(1, first, 2.5f, 3f))
        gestures.begin(5)
        assertEquals(listOf(3f, 2.5f), speeds)
        assertFalse(gestures.owns(1, first))
    }
}
