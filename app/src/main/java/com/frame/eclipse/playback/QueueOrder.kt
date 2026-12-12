package com.frame.eclipse.playback

import kotlin.random.Random

internal object QueueOrder {
    fun start(ids: List<String>, visited: Iterable<String>, current: String?, random: Random = Random.Default): List<String> {
        val remaining = ids.toMutableSet()
        val prefix = visited.filter { it != current && remaining.remove(it) }.toMutableList()
        if (current != null && remaining.remove(current)) prefix.add(current)
        return prefix + remaining.shuffled(random)
    }

    fun indices(ids: List<String>, saved: List<String>): IntArray {
        val index = ids.withIndex().associate { it.value to it.index }.toMutableMap()
        val ordered = saved.mapNotNull(index::remove)
        return (ordered + index.values).toIntArray()
    }
}
