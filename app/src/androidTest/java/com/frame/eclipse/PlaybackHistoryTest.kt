package com.frame.eclipse

import android.content.ComponentName
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.frame.eclipse.playback.AudioService
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaybackHistoryTest {
    @Test fun pausedSeeksSavePositionAndOnlyPlaybackPromotesHistory(): Unit = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as FrameApp
        val id = UUID.randomUUID().toString()
        val staged = File(app.media.staging(id), "tone")
        instrumentation.context.assets.open("tone.mp3").use { input ->
            staged.outputStream().use { input.copyTo(it) }
        }
        val track = app.media.publish(id, "История воспроизведения", staged)
        val dao = app.db.catalog()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val connection = withContext(Dispatchers.Main) {
            MediaController.Builder(app, SessionToken(app, ComponentName(app, AudioService::class.java))).buildAsync()
        }
        try {
            val controller = connection.get(10, TimeUnit.SECONDS)
            withContext(Dispatchers.Main) {
                controller.pause()
                controller.setMediaItem(app.media.playbackItem(track))
                controller.prepare()
            }
            withTimeout(10000) {
                while (!withContext(Dispatchers.Main) { controller.playbackState == Player.STATE_READY }) delay(50)
            }
            withContext(Dispatchers.Main) { controller.seekTo(20000L) }
            withTimeout(10000) { while (dao.find(id)?.position != 20000L) delay(50) }
            assertEquals(0L, requireNotNull(dao.find(id)).played)
            withContext(Dispatchers.Main) { controller.play() }
            withTimeout(12000) { while (requireNotNull(dao.find(id)).played == 0L) delay(50) }
            withContext(Dispatchers.Main) { controller.pause(); controller.seekTo(30000L) }
            withTimeout(10000) { while (dao.find(id)?.position != 30000L) delay(50) }
            val playedAt = requireNotNull(dao.find(id)).played
            withContext(Dispatchers.Main) { controller.seekTo(10000L) }
            withTimeout(10000) { while (dao.find(id)?.position != 10000L) delay(50) }
            assertEquals(playedAt, requireNotNull(dao.find(id)).played)
            val nearEnd = track.duration - 1200L
            withContext(Dispatchers.Main) { controller.seekTo(nearEnd) }
            withTimeout(10000) { while (dao.find(id)?.position != nearEnd) delay(50) }
            assertFalse("Seeking near the end cannot mark the track complete", requireNotNull(dao.find(id)).playbackComplete)
            withContext(Dispatchers.Main) { controller.play() }
            withTimeout(10000) { while (!requireNotNull(dao.find(id)).playbackComplete) delay(50) }
            withTimeout(5000) {
                while (!withContext(Dispatchers.Main) { controller.playbackState == Player.STATE_ENDED }) delay(50)
            }
            withContext(Dispatchers.Main) { controller.play() }
            withTimeout(5000) {
                while (!withContext(Dispatchers.Main) { controller.isPlaying && controller.currentPosition in 1L..4000L }) delay(50)
            }
        } finally {
            withContext(Dispatchers.Main) {
                if (connection.isDone && !connection.isCancelled) runCatching {
                    connection.get().pause()
                    connection.get().clearMediaItems()
                }
                MediaController.releaseFuture(connection)
            }
            scenario.close()
            app.media.delete(track)
        }
    }
}
