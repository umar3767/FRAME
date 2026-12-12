package com.frame.eclipse.playback

import org.junit.Assert.*
import org.junit.Test

class PlaybackOwnerTest {
    @Test fun supersededVideoCannotReleaseOrRestartOverNewPlayback() {
        val owner = PlaybackOwner()
        var audioPauses = 0
        val audio = { audioPauses++; Unit }
        var oldPauses = 0
        val old = { oldPauses++; Unit }
        var newPauses = 0
        val new = { newPauses++; Unit }
        owner.attachAudio(audio)
        owner.openVideo(old)
        assertFalse(owner.audioAllowed)
        owner.openVideo(new)
        assertEquals(1, oldPauses)
        assertFalse(owner.ownsVideo(old))
        owner.closeVideo(old)
        assertTrue(owner.ownsVideo(new))
        owner.chooseAudio()
        assertEquals(1, newPauses)
        assertTrue(owner.audioAllowed)
        assertEquals(2, audioPauses)
        owner.closeVideo(new)
        assertTrue(owner.audioAllowed)
    }
}
