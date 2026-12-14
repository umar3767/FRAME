package com.frame.eclipse

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.frame.eclipse.data.*
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatalogTest {
    @Test
    fun removingTransferHistoryPreservesMediaAndConfirmation() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        try {
            val dao = db.catalog()
            val job = JobRow("job", "https://example.org/a", "Тест", "MP4", 720, null, 1,
                stage = Stage.COMPLETE, confirmationId = "confirmed")
            dao.enqueue(listOf(job, job.copy(id = "other", stage = Stage.QUEUED, confirmationId = null)))
            val item = Media(job.id, job.title, "video.mp4", "video/mp4", 2000, 4096, 720, 1)
            dao.add(item)
            assertEquals(0, dao.hideDownloadHistory("other", 0))
            assertEquals(0, dao.hideDownloadHistory(job.id, 1))
            assertEquals(1, dao.hideDownloadHistory(job.id, 0))
            assertEquals(0, dao.hideDownloadHistory(job.id, 0))
            assertTrue(requireNotNull(dao.job(job.id)).historyHidden)
            assertEquals(item, dao.find(job.id))
            assertFalse(dao.enqueueConfirmed(listOf(job)))
        } finally { db.close() }
    }

    @Test
    fun expiredCompletionLeaseKeepsGroupAndDoesNotRepeatSound() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        try {
            val dao = db.catalog()
            val first = CompletionEvent("a/1", "first", 100)
            dao.addCompletion(first)
            dao.addCompletion(first)
            dao.addCompletion(CompletionEvent("b/2", "second", 120))
            val claimed = requireNotNull(dao.leaseCompletions("owner1", 200))
            assertEquals(listOf("a/1", "b/2"), claimed.events.map { it.id })
            assertTrue(claimed.trySound)
            assertNull(dao.leaseCompletions("owner2", 201))
            dao.addCompletion(CompletionEvent("c/1", "third", 230))
            val retried = requireNotNull(dao.leaseCompletions("owner2", 31_000))
            assertEquals(claimed.groupId, retried.groupId)
            assertEquals(claimed.events.map { it.id }, retried.events.map { it.id })
            assertFalse(retried.trySound)
            assertEquals(0, dao.finishCompletions(claimed.groupId, "owner1"))
            assertEquals(2, dao.finishCompletions(retried.groupId, "owner2"))
            val third = requireNotNull(dao.leaseCompletions("owner3", 31_100))
            assertEquals(listOf("c/1"), third.events.map { it.id })
            assertTrue(third.trySound)
        } finally { db.close() }
    }

    @Test
    fun claimOnceAndCancellationWins() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        try {
            val dao = db.catalog()
            val job = JobRow("job", "https://example.org/a", "Тест", "MP4", 180, null, 1)
            dao.enqueue(listOf(job))
            assertEquals(
                1,
                (1..8).map { async(Dispatchers.IO) { dao.claim(job.id) } }.awaitAll().sum(),
            )
            assertEquals(0, dao.stage(job.id, 1, Stage.VERIFYING))
            assertEquals(1, dao.stage(job.id, 1, Stage.DOWNLOADING))
            dao.canResume(job.id, 1, true)
            assertEquals(1, dao.pause(job.id, 1))
            assertEquals(0, dao.stage(job.id, 1, Stage.PROCESSING))
            dao.restart(job.id, 1)
            assertEquals(1, dao.claim(job.id))
            assertEquals(0, dao.stage(job.id, 1, Stage.DOWNLOADING))
            assertEquals(0, dao.interruptAttempt(job.id, 1))
            assertEquals(1, dao.interruptAttempt(job.id, 2))
            assertEquals(Stage.INTERRUPTED, dao.job(job.id)?.stage)
            dao.restart(job.id, 2)
            assertEquals(1, dao.claim(job.id))
            assertEquals(1, dao.cancel(job.id, 3))
            assertEquals(0, dao.stage(job.id, 1, Stage.COMPLETE))
            assertEquals(Stage.CANCELLED, dao.job(job.id)?.stage)
        } finally {
            db.close()
        }
    }

    @Test
    fun retriesAreBoundedAndPreviousAttemptsCannotChangeProgress() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        try {
            val dao = db.catalog()
            val job = JobRow("retry", "https://example.org/media", "Сеть", "MP3", null, null, 1)
            dao.enqueue(listOf(job))
            for (attempt in 1..4) {
                assertEquals(1, dao.claim(job.id))
                val claimed = requireNotNull(dao.job(job.id))
                assertEquals(attempt - 1, claimed.retries)
                assertFalse(claimed.resumable)
                assertEquals(0L, claimed.bytes)
                assertNull(claimed.total)
                assertEquals(1, dao.stage(job.id, attempt, Stage.DOWNLOADING))
                assertEquals(0, dao.pause(job.id, attempt))
                dao.progress(job.id, attempt, 50, 100, 5)
                dao.progress(job.id, attempt, 25, 100, 5)
                dao.progress(job.id, attempt - 1, 90, 100, 8)
                assertEquals(50L, requireNotNull(dao.job(job.id)).bytes)
                dao.canResume(job.id, attempt, true)
                assertEquals(1, dao.stage(job.id, attempt, Stage.FAILED))
                assertEquals(if (attempt < 4) 1 else 0, dao.transientRetry(job.id, attempt))
            }
            assertEquals(Stage.FAILED, requireNotNull(dao.job(job.id)).stage)
            assertNull(dao.next())
            dao.restart(job.id, 4)
            assertEquals(0, requireNotNull(dao.next()).retries)
        } finally {
            db.close()
        }
        Unit
    }

    @Test
    fun delayedActionsCannotAffectANewerTransferAttempt() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        try {
            val dao = db.catalog()
            val job = JobRow("generation", "media:fixture", "Файл", "MP3", null, null, 1)
            dao.enqueue(listOf(job))
            assertEquals(1, dao.claim(job.id))
            assertEquals(1, dao.interruptAttempt(job.id, 1))
            dao.restart(job.id, 1)
            assertEquals(1, dao.claim(job.id))
            assertEquals(1, dao.stage(job.id, 2, Stage.DOWNLOADING))
            dao.canResume(job.id, 2, true)
            assertEquals(0, dao.pause(job.id, 1))
            assertEquals(0, dao.cancel(job.id, 1))
            assertEquals(1, dao.pause(job.id, 2))
            dao.restart(job.id, 1)
            assertEquals(Stage.PAUSED, dao.job(job.id)?.stage)
            assertEquals(1, dao.cancel(job.id, 2))
            dao.restart(job.id, 2)
            assertEquals(Stage.CANCELLED, dao.job(job.id)?.stage)
        } finally {
            db.close()
        }
    }

    @Test
    fun retryDelaySurvivesReopenAndLeavesOtherJobsEligible() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "backoff-" + UUID.randomUUID()
        val first = JobRow("first", "media:1", "Первый", "MP3", null, null, 1)
        val second = first.copy(id = "second", created = 2)
        try {
            val writer = Room.databaseBuilder(ctx, FrameDb::class.java, name).build()
            try {
                val dao = writer.catalog()
                dao.enqueue(listOf(first, second))
                assertEquals(1, dao.claim(first.id))
                assertEquals(1, dao.stage(first.id, 1, Stage.FAILED))
                assertEquals(1, dao.transientRetry(first.id, 1, 5000))
            } finally {
                writer.close()
            }
            val reopened = Room.databaseBuilder(ctx, FrameDb::class.java, name).build()
            try {
                val dao = reopened.catalog()
                assertEquals(second.id, dao.next(4999)?.id)
                assertEquals(0, dao.claim(first.id, 4999))
                assertEquals(first.id, dao.next(5000)?.id)
                assertEquals(1, dao.claim(first.id, 5000))
                assertEquals(1, dao.job(first.id)?.retries)
            } finally {
                reopened.close()
            }
        } finally {
            ctx.deleteDatabase(name)
        }
        Unit
    }

    @Test
    fun migrateV1PreservesFavoritesPositionsAndJobs() = runBlocking {
        val test = InstrumentationRegistry.getInstrumentation()
        val context = test.targetContext
        val name = "migration-" + UUID.randomUUID() + ".db"
        val json =
            test.context.assets.open("com.frame.eclipse.data.FrameDb/1.json").bufferedReader().use {
                it.readText()
            }
        val schema = org.json.JSONObject(json).getJSONObject("database")
        val tables = schema.getJSONArray("entities")
        try {
            context.openOrCreateDatabase(name, 0, null).use { old ->
                for (i in 0 until tables.length()) {
                    val entry = tables.getJSONObject(i)
                    old.execSQL(
                        entry
                            .getString("createSql")
                            .replace("\${TABLE_NAME}", entry.getString("tableName"))
                    )
                }
                old.execSQL(
                    "INSERT INTO media VALUES ('track','Название','track.mp3','audio/mpeg',10000,2048,0,1,5000,2,1,NULL,NULL)"
                )
                old.execSQL(
                    "INSERT INTO jobs VALUES ('job','https://example.org/file','Тест','MP3',NULL,NULL,1,'QUEUED',0,0,NULL,NULL,NULL)"
                )
                old.version = 1
            }
            val db = Room.databaseBuilder(context, FrameDb::class.java, name).build()
            try {
                val track = requireNotNull(db.catalog().find("track"))
                assertTrue(track.favorite)
                assertEquals(5000L, track.position)
                assertFalse(track.playbackComplete)
                assertEquals("Название", track.title)
                val job = requireNotNull(db.catalog().job("job"))
                assertEquals(Stage.QUEUED, job.stage)
                assertFalse(job.resumable)
                assertFalse(job.silentVideo)
                assertNull(job.expectedDurationMs)
                assertEquals(0, job.retries)
            } finally {
                db.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
        Unit
    }

    @Test
    fun migrateV4ReplacesSignedSourceAndPreservesPausedJob() = runBlocking {
        val test = InstrumentationRegistry.getInstrumentation()
        val ctx = test.targetContext
        val name = "source-migration-" + UUID.randomUUID()
        val url = "https://media.example.org/file.mp4?signature=fixture"
        val schema = test.context.assets.open("com.frame.eclipse.data.FrameDb/4.json")
            .bufferedReader().use { org.json.JSONObject(it.readText()).getJSONObject("database") }
        try {
            ctx.openOrCreateDatabase(name, 0, null).use { old ->
                val entities = schema.getJSONArray("entities")
                for (i in 0 until entities.length()) {
                    val table = entities.getJSONObject(i)
                    old.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", table.getString("tableName")))
                }
                old.execSQL("""
                    INSERT INTO jobs(id,source,title,kind,created,stage,attempt,bytes)
                    VALUES('protected',?,'Файл','MP4',1,'PAUSED',2,1024)
                """, arrayOf(url))
                old.version = 4
            }
            val db = Room.databaseBuilder(ctx, FrameDb::class.java, name).build()
            try {
                val job = requireNotNull(db.catalog().job("protected"))
                assertEquals(SourceLinks.descriptor(url), job.source)
                assertEquals(1024L, job.bytes)
                assertEquals(2, job.attempt)
                assertEquals(Stage.PAUSED, job.stage)
                assertNull(SourceLinks().resolve(job))
            } finally {
                db.close()
            }
        } finally {
            ctx.deleteDatabase(name)
        }
        Unit
    }

    @Test
    fun restoredQueueKeepsOrderAcrossSqlBatchesAndSkipsMissingFiles() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        val dir = File(ctx.cacheDir, UUID.randomUUID().toString()).apply { mkdirs() }
        val wrapped = object : android.content.ContextWrapper(ctx) { override fun getFilesDir() = dir }
        try {
            val repo = MediaRepository(wrapped, db)
            val dao = db.catalog()
            val rows = (0..1003).map { index ->
                val id = UUID.randomUUID().toString()
                Media(id, "Трек $index", "$id.mp3", "audio/mpeg", 1000, 1, 0, index.toLong())
            }
            db.withTransaction { rows.forEach { dao.add(it) } }
            val ordered = rows.asReversed()
            val loaded = dao.mediaInOrder(ordered.map { it.id } + "deleted")
            assertEquals(ordered, loaded)
            val present = listOf(ordered.first(), ordered[501], ordered.last())
            present.forEach { repo.file(it).writeBytes(byteArrayOf(1)) }
            val prepared = repo.prepareAudioQueue(loaded)
            assertEquals(present, prepared.map { it.media })
            assertEquals(present.map { it.id }, prepared.map { it.playback.mediaId })
        } finally {
            db.close()
            dir.deleteRecursively()
        }
    }

    @Test
    fun concurrentCoverRequestsShareTheDecodeAndCancellationReleasesWaiters() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(ctx.cacheDir, UUID.randomUUID().toString()).apply { mkdirs() }
        val wrapped = object : android.content.ContextWrapper(ctx) { override fun getCacheDir() = dir }
        val store = CoverStore(wrapped)
        val url = "https://media.example.org/cover.mp3"
        try {
            val input = android.graphics.Bitmap.createBitmap(9, 7, android.graphics.Bitmap.Config.ARGB_8888)
            val bytes = java.io.ByteArrayOutputStream().use {
                check(input.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                it.toByteArray()
            }
            val started = CompletableDeferred<Unit>()
            val cancelled = launch { store.source(url) { started.complete(Unit); awaitCancellation() } }
            withTimeout(5000) { started.await() }
            val loads = java.util.concurrent.atomic.AtomicInteger()
            val requests = List(8) {
                async(Dispatchers.Default) { store.source(url) { loads.incrementAndGet(); bytes } }
            }
            cancelled.cancelAndJoin()
            val results = withTimeout(10000) { requests.awaitAll() }
            assertEquals(1, loads.get())
            assertEquals(9, requireNotNull(results.first()).width)
            assertTrue(results.all { it === results.first() })
            store.trimMemory(background = true)
            val reloaded = requireNotNull(store.source(url) { error("Cover should still be on disk") })
            assertNotSame(results.first(), reloaded)
            assertEquals(7, reloaded.height)
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun downloadedCoverReopensUsingOnlyThePersistedSourceDescriptor() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val isolated = File(ctx.cacheDir, "cover-test-" + UUID.randomUUID()).apply { mkdirs() }
        val wrapped = object : android.content.ContextWrapper(ctx) {
            override fun getCacheDir(): File = isolated
        }
        try {
            val bitmap = android.graphics.Bitmap.createBitmap(8, 12, android.graphics.Bitmap.Config.ARGB_8888)
            val encoded = java.io.ByteArrayOutputStream().use {
                bitmap.eraseColor(android.graphics.Color.RED)
                check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                it.toByteArray()
            }
            val url = "https://media.example.org/file.mp4?signature=cover-fixture"
            assertNotNull(CoverStore(wrapped).source(url) { encoded })
            val descriptor = SourceLinks.descriptor(url)
            assertTrue(descriptor.startsWith("link:"))
            val saved = requireNotNull(CoverStore(wrapped).source(descriptor))
            assertEquals(8, saved.width)
            assertEquals(12, saved.height)
            assertTrue(android.graphics.Color.red(saved.getPixel(4, 6)) > 245)
        } finally { isolated.deleteRecursively() }
    }

    @Test
    fun clearingCoversLeavesForeignFilesAndLinkedDirectoriesIntact() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val isolated = File(ctx.cacheDir, "cover-test-" + UUID.randomUUID()).apply { mkdirs() }
        val wrapped = object : android.content.ContextWrapper(ctx) {
            override fun getCacheDir(): File = isolated
        }
        val store = CoverStore(wrapped)
        val art = File(isolated, "art").apply { mkdirs() }
        val external = File(isolated, "other").apply { mkdirs() }
        val original = File(external, "original.mp3").apply { writeText("owned") }
        val link = File(art, "linked")
        val entry = File(art, UUID.randomUUID().toString() + ".jpg")
        try {
            entry.writeText("cached")
            java.nio.file.Files.createSymbolicLink(link.toPath(), external.toPath())
            val unknown = File(art, "notes.txt").apply { writeText("keep") }
            assertEquals(6L, store.diskBytes())
            val report = store.clearWithReport()
            assertEquals(6L, report.removedBytes)
            assertEquals(0, report.failedEntries)
            assertEquals(0L, store.diskBytes())
            assertEquals(0L, store.clearWithReport().removedBytes)
            assertFalse(entry.exists())
            assertEquals("owned", original.readText())
            assertEquals("keep", unknown.readText())
        } finally {
            java.nio.file.Files.deleteIfExists(link.toPath())
            isolated.deleteRecursively()
        }
    }

    @Test
    fun importAndExportThroughContentUrisPreserveOriginal() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as FrameApp
        val id = UUID.randomUUID().toString()
        val original = Media(id, "Исходный фильм", "$id.mp4", "video/mp4", 2000, 0, 180, 1)
        val destination = original.copy(fileName = "$id-export.mp4")
        val input = app.media.file(original)
        val output = app.media.file(destination)
        val expected = instrumentation.context.assets.open("owned.mp4").use { it.readBytes() }
        input.writeBytes(expected)
        var imported: Media? = null
        try {
            val media = app.media.import(app.media.share(original))
            imported = media
            assertNotEquals(input, app.media.file(media))
            assertArrayEquals(expected, app.media.file(media).readBytes())
            assertEquals(expected.size.toLong(), media.bytes)
            output.createNewFile()
            app.media.export(media, app.media.share(destination))
            assertArrayEquals(expected, output.readBytes())
            assertTrue(
                runCatching { app.media.export(media, app.media.share(destination)) }.isFailure
            )
            assertArrayEquals(expected, output.readBytes())
            app.media.delete(media)
            imported = null
            assertArrayEquals(expected, input.readBytes())
            assertArrayEquals(expected, output.readBytes())
        } finally {
            imported?.let { app.media.delete(it) }
            input.delete()
            output.delete()
        }
        Unit
    }

    @Test
    fun cancelledPublicationIsNeverIndexedOnRecovery() = runBlocking {
        val app =
            InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
                as FrameApp
        app.startup.await()
        val dao = app.db.catalog()
        val id = UUID.randomUUID().toString()
        val data = Media(id, "Отменено", "$id.mp4", "video/mp4", 2000, 4, 180, 1)
        try {
            dao.enqueue(listOf(JobRow(id, "media:test", "Отменено", "MP3", null, null, 1)))
            dao.prepare(Publication(id, data, "result.mp4", null))
            app.media.file(data).writeBytes(byteArrayOf(1, 2, 3, 4))
            assertEquals(1, dao.cancel(id, 0))
            app.media.recover()
            assertNull(dao.find(id))
            assertNull(dao.pending(id))
            assertFalse(app.media.file(data).exists())
            assertEquals(Stage.CANCELLED, dao.job(id)?.stage)
        } finally {
            app.media.file(data).delete()
            app.db.openHelper.writableDatabase.execSQL("DELETE FROM jobs WHERE id=?", arrayOf(id))
        }
        Unit
    }

    @Test
    fun missingRouteWaitsWithoutSpendingAnAttemptOrChangingLocalWork() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        try {
            val dao = db.catalog()
            val remote = JobRow("remote", "https://example.org/a", "Сеть", "MP3", null, null, 1,
                retries = 1, retryAt = 3000)
            val local = remote.copy(id = "local", source = "media:file")
            val paused = remote.copy(id = "paused", stage = Stage.PAUSED)
            dao.enqueue(listOf(remote, local, paused))
            dao.waitForRoute(Stage.WAITING_NETWORK)
            dao.waitForRoute(Stage.WAITING_WIFI)
            assertEquals(remote.copy(stage = Stage.WAITING_WIFI), dao.job(remote.id))
            assertEquals(local, dao.job(local.id))
            assertEquals(paused, dao.job(paused.id))
            assertNull(dao.claimNext(TransferKind.REMOTE))
            assertEquals(1, dao.wakeWifi())
            assertEquals(remote, dao.job(remote.id))
        } finally {
            db.close()
        }
    }

    @Test
    fun schedulerClaimsOnlyItsOwnKindOfWork() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        try {
            val dao = db.catalog()
            val local = JobRow("local", "media:1", "Файл", "MP3", null, null, 1)
            val remote = local.copy(id = "remote", source = "https://media.example.org/file.mp4")
            dao.enqueue(listOf(local, remote))
            assertEquals(remote.id, dao.claimNext(TransferKind.REMOTE)?.id)
            assertNull(dao.claimNext(TransferKind.REMOTE))
            assertEquals(local.id, dao.claimNext(TransferKind.LOCAL)?.id)
            assertNull(dao.claimNext(TransferKind.ALL))
        } finally {
            db.close()
        }
    }

    @Test
    fun storageWaitPreservesJobAndAllowsNextEligibleTransfer() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        try {
            val dao = db.catalog()
            val first = JobRow("storage", "media:a", "А", "MP3", null, null, 1)
            val next = first.copy(id = "next", created = 2)
            dao.enqueue(listOf(first, next))
            assertEquals(1, dao.claim(first.id))
            assertEquals(1, dao.stage(first.id, 1, Stage.WAITING_STORAGE))
            assertEquals(next.id, dao.next()?.id)
            assertEquals(0, dao.job(first.id)?.retries)
            dao.restart(first.id, 1)
            assertEquals(first.id, dao.next()?.id)
        } finally {
            db.close()
        }
    }

    @Test
    fun duplicateConfirmationKeepsOneOrderedBatch() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        try {
            val dao = db.catalog()
            val first = JobRow("a", "media:a", "А", "MP3", null, null, 1, confirmationId = "batch")
            val batch = listOf(first, first.copy(id = "b", source = "media:b", ordinal = 1))
            val results = (1..4).map { async(Dispatchers.IO) { dao.enqueueConfirmed(batch) } }.awaitAll()
            assertEquals(1, results.count { it })
            assertEquals(listOf("a", "b"), dao.confirmed("batch").map { it.id })
            assertEquals("a", dao.next()?.id)
            assertTrue(runCatching {
                dao.enqueueConfirmed(listOf(first.copy(source = "media:c")))
            }.isFailure)
            assertEquals(2, dao.jobs().first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun activeReaderBlocksDeletionAndCrashBeforeIndexRemovalRestoresBytes() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val id = UUID.randomUUID().toString()
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        val isolated = File(ctx.cacheDir, id).apply { mkdirs() }
        val repo = MediaRepository(object : android.content.ContextWrapper(ctx) {
            override fun getFilesDir(): File = isolated
        }, db)
        val item = Media(id, "Файл", "$id.mp3", "audio/mpeg", 1000, 3, 0, 1)
        val bytes = byteArrayOf(7, 8, 9)
        try {
            val dao = db.catalog()
            dao.add(item)
            repo.file(item).writeBytes(bytes)
            repo.readMedia(id) {
                assertTrue(runCatching { repo.delete(item) }.isFailure)
                assertNotNull(dao.find(id))
                assertArrayEquals(bytes, repo.file(item).readBytes())
            }
            val pending = File(File(isolated, "pending-deletions").apply { mkdirs() }, id)
            assertTrue(repo.file(item).renameTo(pending))
            repo.recover()
            repo.recover()
            assertArrayEquals(bytes, repo.file(item).readBytes())
            assertFalse(pending.exists())
            repo.delete(item)
            assertNull(dao.find(id))
            assertFalse(repo.file(item).exists())
        } finally {
            isolated.deleteRecursively()
            db.close()
        }
        Unit
    }

    @Test
    fun changedDestinationCannotCompleteRecoveredPublication() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val app = ctx.applicationContext as FrameApp
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        val repo = MediaRepository(ctx, db)
        val id = UUID.randomUUID().toString()
        val media = Media(id, "Сверка", "$id.mp3", "audio/mpeg", 1000, 3, 0, 1)
        val destination = media.copy(fileName = "$id-destination.mp3")
        val bytes = byteArrayOf(1, 2, 3)
        try {
            val dao = db.catalog()
            dao.enqueue(listOf(JobRow(id, "media:fixture", media.title, "MP3", null, null, 1,
                stage = Stage.PUBLISHING, attempt = 1)))
            repo.file(media).writeBytes(bytes)
            repo.file(destination).writeBytes(byteArrayOf(1, 2, 4))
            dao.prepare(Publication(id, media, "result.mp3", "fixture", app.media.share(destination).toString(), true))
            repo.recover()
            assertEquals(Stage.FAILED, dao.job(id)?.stage)
            assertNull(dao.find(id))
            assertNotNull(dao.pending(id))
            assertArrayEquals(bytes, repo.file(media).readBytes())
            repo.file(destination).writeBytes(bytes)
            repo.recover()
            repo.recover()
            assertEquals(Stage.COMPLETE, dao.job(id)?.stage)
            assertEquals(1, dao.media().first().size)
            assertNull(dao.pending(id))
        } finally {
            repo.file(media).delete()
            repo.file(destination).delete()
            repo.staging(id).deleteRecursively()
            db.close()
        }
        Unit
    }

    @Test
    fun choosingManagedStorageRecoversVerifiedMediaFromAnUnavailableTree() = runBlocking {
        val test = InstrumentationRegistry.getInstrumentation()
        val ctx = test.targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        val repo = MediaRepository(ctx, db)
        val id = UUID.randomUUID().toString()
        val bytes = test.context.assets.open("tone.mp3").use { it.readBytes() }
        val item = Media(id, "Сохранение", "$id.mp3", "audio/mpeg", 2000, bytes.size.toLong(), 0, 1)
        val tree = "content://offline.example/tree/test"
        val job = JobRow(id, "media:input", item.title, "MP3", null, tree, 1, stage = Stage.FAILED, attempt = 2)
        try {
            val dao = db.catalog()
            dao.enqueue(listOf(job))
            repo.file(item).writeBytes(bytes)
            dao.prepare(Publication(id, item, "result.mp3", tree, creatingDocument = true))
            assertEquals(listOf(id), dao.relocatable().first())
            assertFalse(repo.keepInLibrary(id, 1))
            assertNull(dao.find(id))
            assertTrue(repo.keepInLibrary(id, 2))
            assertEquals(Stage.COMPLETE, dao.job(id)?.stage)
            assertArrayEquals(bytes, repo.file(requireNotNull(dao.find(id))).readBytes())
            assertNull(dao.pending(id))
            assertNull(dao.job(id)?.destination)
            assertFalse(repo.keepInLibrary(id, 2))
        } finally {
            repo.file(item).delete()
            repo.staging(id).deleteRecursively()
            db.close()
        }
        Unit
    }

    @Test
    fun recoveryOnlyUnlinksJournalOwnedFilesAndNeverFollowsStagingLinks() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        val isolated = File(ctx.cacheDir, "recover-" + UUID.randomUUID()).apply { mkdirs() }
        val repo = MediaRepository(object : android.content.ContextWrapper(ctx) {
            override fun getFilesDir(): File = isolated
        }, db)
        val id = UUID.randomUUID().toString()
        val trash = File(isolated, "pending-deletions").apply { mkdirs() }
        val owned = File(trash, id).apply { writeText("deleted") }
        val unknown = File(trash, "notes.txt").apply { writeText("keep") }
        val outside = File(isolated, "original").apply { mkdirs() }
        val source = File(outside, "song").apply { writeText("untouched") }
        val link = File(repo.staging(id), "foreign")
        try {
            db.catalog().prepareRemoval(PendingRemoval(id, "$id.mp3"))
            repo.recover()
            assertFalse(owned.exists())
            assertEquals("keep", unknown.readText())
            java.nio.file.Files.createSymbolicLink(link.toPath(), outside.toPath())
            repo.clearStaging(id)
            assertEquals("untouched", source.readText())
            assertFalse(link.exists())
            assertTrue(db.catalog().pendingRemovals().isEmpty())
        } finally {
            java.nio.file.Files.deleteIfExists(link.toPath())
            isolated.deleteRecursively()
            db.close()
        }
        Unit
    }

    @Test
    fun commitDecisionWinsOnlyAfterVerificationAndSurvivesInterrupt() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(ctx, FrameDb::class.java).build()
        try {
            val dao = db.catalog()
            val job = JobRow("saving", "media:fixture", "Файл", "MP3", null, null, 1,
                stage = Stage.PUBLISHING, attempt = 3)
            val other = job.copy(id = "cancelled")
            dao.enqueue(listOf(job, other))
            val media = Media(job.id, job.title, "file.mp3", "audio/mpeg", 2000, 4, 0, 1)
            dao.prepare(Publication(job.id, media, "result.mp3", null))
            assertEquals(0, dao.decidePublication(job.id, 2))
            assertEquals(1, dao.decidePublication(job.id, 3))
            assertEquals(0, dao.cancel(job.id, 3))
            assertEquals(0, dao.interruptAttempt(job.id, 3))
            assertEquals(1, dao.cancel(other.id, 3))
            assertEquals(0, dao.decidePublication(other.id, 3))
            assertEquals(Stage.CANCELLED, dao.job(other.id)?.stage)
            assertEquals(Stage.PUBLISHING, dao.job(job.id)?.stage)
        } finally {
            db.close()
        }
    }

    @Test
    fun recoverVerifiedFileAfterRenameAndPreserveSource() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as FrameApp
        val dao = app.db.catalog()
        val id = UUID.randomUUID().toString()
        val original = File(app.cacheDir, "owned.mp4")
        instrumentation.context.assets.open("owned.mp4").use { input ->
            original.outputStream().use { input.copyTo(it) }
        }
        val data =
            Media(id, "Тест сохранения", "$id.mp4", "video/mp4", 2000, original.length(), 180, 1)
        try {
            dao.prepare(Publication(id, data, "result.mp4", null))
            original.copyTo(app.media.file(data))
            app.media.recover()
            app.media.recover()
            assertEquals(1, dao.media().first().count { it.id == id })
            assertNull(dao.pending(id))
            dao.favorite(id)
            dao.position(id, 300, 3)
            dao.rename(id, "Фильм")
            val saved = requireNotNull(dao.find(id))
            assertEquals("Фильм", saved.title)
            assertEquals(300L, saved.position)
            assertTrue(saved.favorite)
            app.media.delete(saved)
            assertTrue(original.isFile)
            assertNull(dao.find(id))
        } finally {
            original.delete()
        }
    }
}
