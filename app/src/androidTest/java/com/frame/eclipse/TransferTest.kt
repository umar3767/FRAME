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
