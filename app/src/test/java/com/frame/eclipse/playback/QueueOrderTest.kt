package com.frame.eclipse.playback

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class QueueOrderTest {
    @Test fun keepsVisitedAndCurrentThenShufflesOnlyUnheardItems() {
        val ids = listOf("a", "b", "c", "d", "e")
        val order = QueueOrder.start(ids, listOf("missing", "c", "c"), "a", Random(1))
        assertEquals(listOf("c", "a"), order.take(2))
        assertEquals(setOf("b", "d", "e"), order.drop(2).toSet())
    }

    @Test fun restoresExactOrderByIdAcrossMissingTracks() {
        val ids = listOf("a", "c", "d")
        assertArrayEquals(intArrayOf(2, 0, 1), QueueOrder.indices(ids, listOf("d", "b", "a", "d", "c")))
        assertArrayEquals(intArrayOf(1, 0, 2), QueueOrder.indices(ids, listOf("c")))
    }
}
