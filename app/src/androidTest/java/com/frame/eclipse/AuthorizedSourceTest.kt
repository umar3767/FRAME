package com.frame.eclipse

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.frame.eclipse.acquisition.TransferService
import com.frame.eclipse.data.JobRow
import com.frame.eclipse.data.Stage
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Separate opt-in external integration. Big Buck Bunny, Blender Foundation, CC BY 3.0. */
@RunWith(AndroidJUnit4::class)
class AuthorizedSourceTest {
    @Test fun ownerSuppliedYouTube() = exercise("https://www.youtube.com/watch?v=YE7VzlLtp-4")

    @Test
    fun blenderPublishedFile() =
        exercise("https://download.blender.org/peach/bigbuckbunny_movies/BigBuckBunny_320x180.mp4")

    @Test fun w3cPublishedTrailer() = exercise("https://media.w3.org/2010/05/bunny/trailer.mp4")

    private fun exercise(url: String) = runBlocking {
        val app =
            InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
                as FrameApp
        val source = withTimeout(65000) { app.engine.inspect(url).single() }
        val height =
            requireNotNull(source.choices.minOfOrNull { it.height }) {
                "Нет доступного разрешения MP4"
            }
        assertTrue(source.audio)
        val dao = app.db.catalog()
        val jobs =
            listOf("MP4", "MP3").map { kind ->
                JobRow(
                    UUID.randomUUID().toString(),
                    url,
                    source.title,
                    kind,
                    if (kind == "MP4") height else null,
                    null,
                    System.currentTimeMillis(),
                    expectedDurationMs = source.duration,
                )
            }
        val scenario = androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java)
        try {
            dao.enqueue(jobs)
            scenario.onActivity { TransferService.start(it) }
            for (job in jobs) {
                val end =
                    withTimeout(12 * 60_000L) {
                        dao.jobs()
                            .first { rows ->
                                rows.any {
                                    it.id == job.id &&
                                        it.stage in
                                            setOf(Stage.COMPLETE, Stage.FAILED, Stage.CANCELLED)
                                }
                            }
                            .single { it.id == job.id }
                    }
                assertEquals(end.problem, Stage.COMPLETE, end.stage)
                val media = requireNotNull(dao.find(job.id))
                app.engine.verify(
                    app.media.file(media),
                    job.kind == "MP3",
                    job.quality,
                    source.duration,
                )
                android.util.Log.i(
                    "FrameSourceTest",
                    "${job.kind} ${media.height}p ${media.duration}ms ${media.bytes} bytes",
                )
            }
        } finally {
            for (job in jobs) {
                dao.job(job.id)?.let { dao.cancel(it.id, it.attempt) }
                dao.find(job.id)?.let { app.media.delete(it) }
            }
            scenario.close()
        }
        Unit
    }
}
