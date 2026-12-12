package com.frame.eclipse

import com.frame.eclipse.acquisition.StreamFormat
import com.frame.eclipse.acquisition.resolve
import org.junit.Assert.*
import org.junit.Test

class FormatsTest {
    private val video =
        StreamFormat("avc", "https://example.org/v", "mp4", 720, "avc1", "none", 1200.0, 500L)
    private val audio =
        StreamFormat("aac", "https://example.org/a", "m4a", 0, "none", "mp4a", 128.0, 100L)

    @Test fun qualityDefaultRespectsSharedAvailableTiersAndUserCeiling() {
        val common = setOf(2160, 720, 480)
        assertEquals(720, StreamFormat.defaultTier(common, 1080))
        assertEquals(480, StreamFormat.defaultTier(common, 480))
        assertNull(StreamFormat.defaultTier(setOf(1440, 2160), 1080))
        assertNull(StreamFormat.defaultTier(emptySet(), 1080))
    }

    @Test fun confirmedTracksSurviveRankingChangesAndRejectReplacedCodecs() {
        val portrait = video.copy(width = 1080, height = 1920, nominalHeight = 1080)
        val first = StreamFormat.choices(listOf(portrait, audio)).single()
        assertEquals(1080, first.height)
        val selection = requireNotNull(first.selection)
        assertEquals(1920, selection.codedHeight)
        val alternate = portrait.copy(id = "new", bitrate = 9999.0)
        assertEquals(listOf(portrait, audio), selection.resolve(listOf(alternate, audio, portrait)))
        assertNull(selection.resolve(listOf(portrait.copy(videoCodec = "vp9"), audio)))
        assertNull(selection.resolve(listOf(portrait)))
        assertEquals(listOf(portrait), selection.copy(audioKey = null).resolve(listOf(portrait, audio)))
        val unknown = StreamFormat.choices(listOf(portrait.copy(nominalHeight = null), audio)).single()
        assertEquals("1080×1920", unknown.label)
    }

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
