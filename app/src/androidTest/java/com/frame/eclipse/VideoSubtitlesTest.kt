package com.frame.eclipse

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.frame.eclipse.playback.VideoSubtitles
import java.io.File
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@androidx.annotation.OptIn(UnstableApi::class)
class VideoSubtitlesTest {
    @Test fun verifiedSrtAndWebVttProduceActualPausedCues(): Unit = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext
        val video = File.createTempFile("captions-", ".mp4", app.cacheDir)
        val player = withContext(Dispatchers.Main) { ExoPlayer.Builder(app).build() }
        try {
            instrumentation.context.assets.open("visual.mp4").use { input ->
                video.outputStream().use { input.copyTo(it) }
            }
            val original = MediaItem.fromUri(Uri.fromFile(video))
            for ((cue, data) in listOf(
                "Тест SRT" to "1\n00:00:00,000 --> 00:00:06,000\nТест SRT\n\n",
                "Тест VTT" to "\uFEFFWEBVTT\n\n00:00.000 --> 00:06.000\nТест VTT\n\n",
            )) {
                val captions = requireNotNull(VideoSubtitles.parse(data.byteInputStream()))
                withContext(Dispatchers.Main) {
                    player.setMediaSource(captions.source(app, original), 2000L)
                    player.prepare()
                }
                withTimeout(12000) {
                    while (!withContext(Dispatchers.Main) {
                        player.playerError?.let { throw it }
                        player.currentCues.cues.any { it.text.toString() == cue }
                    }) delay(50)
                }
                withContext(Dispatchers.Main) {
                    assertEquals(2000L, player.currentPosition)
                    assertFalse(player.playWhenReady)
                }
            }
            for (bad in listOf("", "WEBVTT\n\n", "1\nno time range\nФайл\n", "WEBVTT\n\n00:05.000 --> 00:01.000\nОшибка\n")) {
                assertNull(VideoSubtitles.parse(bad.byteInputStream()))
            }
        } finally {
            withContext(Dispatchers.Main) { player.release() }
            video.delete()
        }
    }
}
