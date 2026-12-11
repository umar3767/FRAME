package com.frame.eclipse

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.frame.eclipse.acquisition.TransferService
import com.frame.eclipse.data.JobRow
import com.frame.eclipse.data.Stage
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransferTest {
    @Test
    fun confirmedRemoteJobRequestsItsOriginalLinkAfterProcessLoss() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FrameApp
        app.startup.await()
        val dao = app.db.catalog()
        val id = UUID.randomUUID().toString()
        val row = JobRow(id, com.frame.eclipse.data.SourceLinks.descriptor(
            "https://media.example.org/owned.mp4?signature=fixture"
        ), "Проверка восстановления", "MP4", 180, null, System.currentTimeMillis())
        val activity = ActivityScenario.launch(MainActivity::class.java)
        try {
            dao.enqueue(listOf(row))
            activity.onActivity { TransferService.start(it) }
            val state = withTimeout(60_000) {
                dao.jobs().first { rows -> rows.any { it.id == id &&
                    it.stage !in listOf(Stage.QUEUED, Stage.RESOLVING) } }.single { it.id == id }
            }
            assertEquals(state.problem, Stage.NEEDS_SOURCE, state.stage)
            assertEquals(1, state.attempt)
            assertEquals(0, state.retries)
            assertEquals(0L, state.bytes)
            assertNull(dao.find(id))
            assertNull(dao.pending(id))
        } finally {
            activity.close()
            app.db.openHelper.writableDatabase.execSQL("DELETE FROM jobs WHERE id=?", arrayOf(id))
        }
        Unit
    }

    @Test
    fun localQueuePublishesOnlyVerifiedMp3AndPreservesSource() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as FrameApp
        app.startup.await()
        val dao = app.db.catalog()
        val original = instrumentation.context.assets.open("owned.mp4").use { it.readBytes() }
        val id = UUID.randomUUID().toString()
        val input = File(app.media.staging(id), "source").apply { writeBytes(original) }
        val source = app.media.publish(id, "Фильм для очереди", input)
        val good =
            JobRow(
                UUID.randomUUID().toString(),
                "media:$id",
                "Звуковая дорожка",
                "MP3",
                null,
                null,
                System.currentTimeMillis(),
                expectedDurationMs = source.duration,
            )
        val bad =
            good.copy(
                id = UUID.randomUUID().toString(),
                expectedDurationMs = source.duration + 10000,
            )
        val activity = ActivityScenario.launch(MainActivity::class.java)
        try {
            dao.enqueue(listOf(good, bad))
            activity.onActivity { TransferService.start(it) }
            withTimeout(90000) {
                dao.jobs().first { rows ->
                    listOf(good, bad).all { expected ->
                        rows.any {
                            it.id == expected.id && it.stage in setOf(Stage.COMPLETE, Stage.FAILED)
                        }
                    }
                }
            }
            assertEquals(Stage.COMPLETE, dao.job(good.id)?.stage)
            val result = requireNotNull(dao.find(good.id))
            app.engine.verify(app.media.file(result), true, null, source.duration)
            assertEquals(Stage.FAILED, dao.job(bad.id)?.stage)
            assertNull(dao.find(bad.id))
            assertNull(dao.pending(bad.id))
            assertArrayEquals(original, app.media.file(source).readBytes())
        } finally {
            activity.close()
            dao.find(good.id)?.let { app.media.delete(it) }
            dao.find(bad.id)?.let { app.media.delete(it) }
            app.media.delete(source)
            app.db.openHelper.writableDatabase.execSQL(
                "DELETE FROM jobs WHERE id IN (?,?)",
                arrayOf(good.id, bad.id),
            )
        }
        Unit
    }
}
