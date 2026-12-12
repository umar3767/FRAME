package com.frame.eclipse.playback

import org.junit.Assert.*
import org.junit.Test

class PlaybackProgressTest {
    @Test fun seekingAndRestoringDoNotCreateHistory() {
        val progress = PlaybackProgress()
        progress.reset(52000, false)
        assertFalse(progress.sample(52000, true, 90000))
        assertFalse(progress.sample(52200, true, 90000))
        progress.jump(80000, true)
        assertFalse(progress.sample(82500, false, 90000))
        assertFalse(progress.sample(82500, false, 90000))
        progress.sample(82500, true, 90000)
        assertTrue(progress.sample(82800, false, 90000))
        progress.jump(4000, false)
        assertFalse(progress.sample(4000, false, 90000))
    }

    @Test fun shortTrackAndUnknownDurationUseTheirRespectiveThresholds() {
        val progress = PlaybackProgress()
        progress.reset(0, true)
        assertTrue(progress.sample(840, false, 840))
        progress.reset(0, true)
        assertFalse(progress.sample(2999, true, -1))
        assertTrue(progress.sample(3000, false, -1))
    }
}
