package com.frame.eclipse

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.frame.eclipse.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CatalogTest {
    @Test fun claimOnceAndCancellationWins() = runBlocking {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val db=Room.inMemoryDatabaseBuilder(ctx,FrameDb::class.java).build()
        try {
            val dao=db.catalog()
            val job=JobRow("job","https://example.org/a","Тест","MP4",180,null,1)
            dao.enqueue(listOf(job))
            assertEquals(1,(1..8).map {async(Dispatchers.IO){dao.claim(job.id)}}.awaitAll().sum())
            assertEquals(1,dao.cancel(job.id))
            assertEquals(0,dao.stage(job.id,1,Stage.COMPLETE))
            assertEquals(Stage.CANCELLED,dao.job(job.id)?.stage)
        } finally {db.close()}
    }
    @Test fun recoverVerifiedFileAfterRenameAndPreserveSource() = runBlocking {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val app=instrumentation.targetContext.applicationContext as FrameApp
        val dao=app.db.catalog()
        val id=UUID.randomUUID().toString()
        val original=File(app.cacheDir,"owned.mp4")
        instrumentation.context.assets.open("owned.mp4").use {input->original.outputStream().use {input.copyTo(it)}}
        val data=Media(id,"Тест сохранения","$id.mp4","video/mp4",2000,original.length(),180,1)
        try {
            dao.prepare(Publication(id,data,"result.mp4",null))
            original.copyTo(app.media.file(data))
            app.media.recover();app.media.recover()
            assertEquals(1,dao.media().first().count {it.id==id})
            assertNull(dao.pending(id))
            dao.favorite(id);dao.position(id,300,3);dao.rename(id,"Фильм")
            val saved=requireNotNull(dao.find(id))
            assertEquals("Фильм",saved.title);assertEquals(300L,saved.position);assertTrue(saved.favorite)
            app.media.delete(saved)
            assertTrue(original.isFile);assertNull(dao.find(id))
        } finally {original.delete()}
    }
}
