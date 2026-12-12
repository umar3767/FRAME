package com.frame.eclipse.playback

import androidx.media3.common.C
import androidx.media3.common.Player

internal fun playbackIndices(player: Player): List<Int> {
    val timeline = player.currentTimeline
    val shuffle = player.shuffleModeEnabled
    return buildList {
        var index = timeline.getFirstWindowIndex(shuffle)
        while (index != C.INDEX_UNSET) {
            add(index)
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffle)
        }
    }
}
