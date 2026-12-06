package com.frame.eclipse

import com.frame.eclipse.acquisition.StreamFormat
import org.junit.Assert.*
import org.junit.Test

class FormatsTest {
    private val video =
        StreamFormat("avc", "https://example.org/v", "mp4", 720, "avc1", "none", 1200.0, 500L)
    private val audio =
        StreamFormat("aac", "https://example.org/a", "m4a", 0, "none", "mp4a", 128.0, 100L)

    @Test
    fun choicesPreferCompatibleTracksAtExactHeights() {
        val alternatives =
            listOf(
                video.copy(id = "vp9", videoCodec = "vp09", audioCodec = "opus"),
                video,
                audio,
                video.copy(id = "too-high", height = 4320),
            )
        val choice = StreamFormat.choices(alternatives).single()
        assertEquals(720, choice.height)
        assertEquals("avc", choice.format)
        assertEquals(600L, choice.bytes)
        val mux = video.copy(id = "combined", audioCodec = "mp4a")
        assertEquals(mux.id, StreamFormat.choices(alternatives + mux).single().format)
    }

    @Test
    fun unknownOrOverflowingSizesRemainUnknown() {
        assertNull(StreamFormat.choices(listOf(video, audio.copy(bytes = null))).single().bytes)
        assertNull(
            StreamFormat.choices(listOf(video.copy(bytes = Long.MAX_VALUE), audio)).single().bytes
        )
        assertEquals(video.bytes, StreamFormat.choices(listOf(video)).single().bytes)
    }
}
