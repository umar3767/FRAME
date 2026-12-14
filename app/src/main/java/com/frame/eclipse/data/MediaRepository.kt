package com.frame.eclipse.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.frame.eclipse.R
import com.frame.eclipse.domain.Rules
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.SimpleFileVisitor
import java.nio.file.FileVisitResult
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.io.File
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class PlayableAudio(val media: Media, val playback: androidx.media3.common.MediaItem)

internal class StorageFull : java.io.IOException()

class MediaRepository(private val context: Context, private val db: FrameDb) {
    private val root
        get() = directory(context.filesDir, "media")

    val stage
        get() = directory(context.filesDir, "staging")

    private val publicationLock = Mutex()
    private val dao = db.catalog()
    private val readers = mutableMapOf<String, Int>()
    private val writers = mutableSetOf<String>()
    private val deleting get() = directory(context.filesDir, "pending-deletions")

    internal suspend fun <T> readMedia(id: String, block: suspend () -> T): T {
        synchronized(readers) {
            check(id !in writers) { context.getString(R.string.file_busy) }
            readers[id] = (readers[id] ?: 0) + 1
        }
        try {
            return block()
        } finally {
            synchronized(readers) {
                val left = readers.getValue(id) - 1
                if (left == 0) readers.remove(id) else readers[id] = left
            }
        }
    }

    private suspend fun <T> writeMedia(id: String, block: suspend () -> T): T {
        synchronized(readers) {
            check(id !in readers && writers.add(id)) { context.getString(R.string.file_busy) }
        }
        try {
            return block()
        } finally {
            synchronized(readers) { writers.remove(id) }
        }
    }

    suspend fun rename(id: String, title: String) = writeMedia(id) { dao.rename(id, title) }


    private fun child(parent: File, name: String): File {
        require(name.isNotEmpty() && name !in listOf(".", "..") && File(name).name == name)
        return File(parent, name).also { check(!Files.isSymbolicLink(it.toPath())) }
    }

    private fun directory(parent: File, name: String) = child(parent, name).also {
        check(Files.isDirectory(it.toPath(), NOFOLLOW_LINKS) || it.mkdir() || Files.isDirectory(it.toPath(), NOFOLLOW_LINKS))
    }

    fun file(item: Media) = child(root, item.fileName)

    private fun availableFile(item: Media): File? = try {
        file(item).takeIf { it.isFile }
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    } catch (_: SecurityException) {
        null
    }

    fun available(item: Media): Boolean = availableFile(item) != null

    internal suspend fun prepareAudioQueue(ordered: List<Media>): List<PlayableAudio> = withContext(Dispatchers.IO) {
        ordered.mapNotNull { media ->
            ensureActive()
            if (media.video) return@mapNotNull null
            val file = availableFile(media) ?: return@mapNotNull null
            PlayableAudio(media, playbackItem(media, file))
        }
    }

    fun playbackItem(item: Media) = playbackItem(item, file(item))

    private fun playbackItem(item: Media, file: File): androidx.media3.common.MediaItem =
        androidx.media3.common.MediaItem.Builder()
            .setMediaId(item.id)
            .setUri(Uri.fromFile(file))
            .setMediaMetadata(androidx.media3.common.MediaMetadata.Builder().setTitle(item.title).build())
            .build()

    fun share(item: Media): Uri =
        FileProvider.getUriForFile(context, context.packageName + ".files", file(item))

    fun staging(id: String) = directory(stage, UUID.fromString(id).toString())

    internal fun clearStaging(id: String) {
        val work = File(stage, UUID.fromString(id).toString()).toPath()
        if (!Files.exists(work, NOFOLLOW_LINKS)) return
        Files.walkFileTree(work, object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                Files.delete(file)
                return FileVisitResult.CONTINUE
            }
            override fun postVisitDirectory(dir: Path, error: java.io.IOException?): FileVisitResult {
                if (error != null) throw error
                Files.delete(dir)
                return FileVisitResult.CONTINUE
            }
        })
    }

    suspend fun stream(
        input: InputStream,
        file: File,
        expected: Long?,
        append: Boolean = false,
        report: suspend (Long) -> Unit = {},
    ) {
        if (expected != null && !Rules.roomFor(file.parentFile!!.usableSpace, expected, 1))
            throw StorageFull()
        java.io.FileOutputStream(file, append).buffered().use { dest ->
            val block = ByteArray(64 * 1024)
            var total = 0L
            var nextCheck = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val size = input.read(block)
                if (size < 0) break
                if (total >= nextCheck) {
                    if (!Rules.roomFor(file.parentFile!!.usableSpace, block.size.toLong(), 1))
                        throw StorageFull()
                    nextCheck = total + 1024 * 1024
                }
                dest.write(block, 0, size)
                total += size
                report(total)
            }
            check(total > 0 && (expected == null || expected == total)) {
                context.getString(R.string.incomplete_file)
            }
        }
    }

    suspend fun import(uri: Uri): Media =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            var title = "FRAME"
            var bytes: Long? = null
            resolver
                .query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null,
                )
                ?.use {
                    if (it.moveToFirst()) {
                        title = it.getString(0) ?: title
                        if (!it.isNull(1)) bytes = it.getLong(1).takeIf { n -> n >= 0 }
                    }
                }
            val id = UUID.randomUUID().toString()
            val temp = File(staging(id), "import")
            try {
                requireNotNull(resolver.openInputStream(uri)).use { stream(it, temp, bytes) }
                publish(id, title, temp)
            } finally {
                withContext(NonCancellable) {
                    if (dao.pending(id) == null) clearStaging(id)
                }
            }
        }

    suspend fun publish(
        id: String,
        title: String,
        temp: File,
        source: String? = null,
        destination: String? = null,
    ): Media = publish(id, title, temp, source, destination, attempt = null)

    internal suspend fun publish(
        id: String,
        title: String,
        temp: File,
        source: String? = null,
        destination: String? = null,
        attempt: Int?,
    ): Media =
        withContext(Dispatchers.IO) {
            publicationLock.withLock {
                dao.find(id)?.let {
                    return@withContext it
                }
                dao.pending(id)?.let {
                    return@withContext finish(it)
                }
            }
            val reader = MediaMetadataRetriever()
            val info =
                try {
                    reader.setDataSource(temp.path)
                    val duration =
                        reader
                            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                            ?.toLongOrNull() ?: 0
                    val mime =
                        reader
                            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                            .orEmpty()
                    val video =
                        reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) ==
                            "yes"
                    val audio =
                        reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) ==
                            "yes"
                    check(duration > 0 && (video || audio) && temp.length() > 0) {
                        context.getString(R.string.invalid_media)
                    }
                    val ext =
                        when {
                            mime == "audio/mpeg" -> "mp3"
                            mime.endsWith("/mp4") -> if (video) "mp4" else "m4a"
                            else ->
                                android.webkit.MimeTypeMap.getSingleton()
                                    .getExtensionFromMimeType(mime) ?: "media"
                        }
                    Media(
                        id,
                        Rules.title(title),
                        "$id.$ext",
                        if (!video && mime == "video/mp4") "audio/mp4" else mime,
                        duration,
                        temp.length(),
                        reader
                            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                            ?.toIntOrNull() ?: 0,
                        System.currentTimeMillis(),
                        sourceId = source,
                    )
                } finally {
                    reader.release()
                }
            val entry = Publication(id, info, temp.name, destination)
            publicationLock.withLock {
                dao.find(id)?.let {
                    return@withContext it
                }
                dao.pending(id)?.let {
                    return@withContext finish(it)
                }
                db.withTransaction {
                    if (attempt != null && dao.stage(id, attempt, Stage.PUBLISHING) != 1)
                        throw CancellationException()
                    dao.prepare(entry)
                }
                finish(entry)
            }
        }

    suspend fun keepInLibrary(id: String, attempt: Int): Boolean = withContext(Dispatchers.IO) {
        publicationLock.withLock {
            val entry = db.withTransaction {
                if (dao.chooseManagedDestination(id, attempt) != 1) return@withTransaction null
                val managed = requireNotNull(dao.pending(id)).copy(
                    tree = null, document = null, copied = false, creatingDocument = false)
                dao.update(managed)
                managed
            } ?: return@withLock false
            try {
                finish(entry)
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                dao.stage(id, attempt, Stage.FAILED, context.getString(R.string.save_failed))
                throw e
            }
            true
        }
    }

    suspend fun resumePublication(id: String): Boolean =
        withContext(Dispatchers.IO) {
            publicationLock.withLock {
                val entry = dao.pending(id) ?: return@withLock false
                replay(entry)
                true
            }
        }

    private suspend fun replay(entry: Publication) {
        val id = entry.jobId
        val owner = dao.job(id)
        if (owner != null && dao.reclaimPublication(id) == 0) {
            if (dao.job(id)?.stage == Stage.CANCELLED) discard(entry)
            return
        }
        finish(entry)
    }

    // Called after cancellation, serialized with both active publication and recovery.
    suspend fun cleanCancelled(id: String) = withContext(Dispatchers.IO) {
        publicationLock.withLock {
            if (dao.job(id)?.stage != Stage.CANCELLED) return@withLock
            val entry = dao.pending(id)
            if (entry != null) discard(entry) else clearStaging(id)
            dao.forgetTracks(id)
        }
    }

    private suspend fun discard(entry: Publication) {
        check(dao.find(entry.jobId) == null)
        entry.document?.let {
            val document = Uri.parse(it)
            try {
                check(DocumentsContract.deleteDocument(context.contentResolver, document))
            } catch (_: java.io.FileNotFoundException) {
                // A previous cleanup already removed this journal-owned document.
            }
        }
        val unpublished = file(entry.media)
        check(!unpublished.exists() || unpublished.delete())
        clearStaging(entry.jobId)
        dao.indexed(entry.jobId)
    }

    suspend fun recover() =
        withContext(Dispatchers.IO) {
            val removals = dao.pendingRemovals().associateBy { it.id }
            for (record in removals.values) {
                writeMedia(record.id) {
                    if (Files.isSymbolicLink(File(deleting, record.id).toPath())) return@writeMedia
                    val pending = child(deleting, record.id)
                    val item = dao.find(record.id)
                    if (item == null) {
                        if (pending.exists() && !pending.delete()) return@writeMedia
                    } else if (pending.exists()) {
                        if (item.fileName != record.fileName || file(item).exists() ||
                            !pending.renameTo(file(item))) return@writeMedia
                    }
                    dao.finishRemoval(record.id)
                }
            }
            // v5 could stop after a rename with no journal row. Restore only a matching catalog item.
            for (pending in deleting.listFiles().orEmpty()) {
                if (pending.name in removals || !Files.isRegularFile(pending.toPath(), NOFOLLOW_LINKS)) continue
                writeMedia(pending.name) {
                    val item = dao.find(pending.name) ?: return@writeMedia
                    if (!file(item).exists() && pending.length() == item.bytes) pending.renameTo(file(item))
                }
            }
            publicationLock.withLock {
                for (entry in dao.pending()) {
                    try {
                        replay(entry)
                    } catch (e: Exception) {
                        currentCoroutineContext().ensureActive()
                        if (dao.job(entry.jobId)?.stage == Stage.CANCELLED) continue
                        dao.job(entry.jobId)?.let {
                            dao.stage(
                                it.id,
                                it.attempt,
                                Stage.FAILED,
                                context.getString(R.string.check_destination),
                            )
                        }
                    }
                }
            }
        }

    // Before indexing, each rename/copy can be replayed from this row after process death.
    private suspend fun finish(entry: Publication): Media {
        val item = entry.media
        val target = file(item)
        val staged = child(staging(entry.jobId), entry.stagedName)
        if (!target.exists())
            check(staged.renameTo(target)) { context.getString(R.string.save_failed) }
        check(target.length() == item.bytes) { context.getString(R.string.size_failed) }
        var saved = entry
        if (entry.tree != null && !entry.copied) {
            val tree = Uri.parse(entry.tree)
            val parent =
                DocumentsContract.buildDocumentUriUsingTree(
                    tree,
                    DocumentsContract.getTreeDocumentId(tree),
                )
            val name =
                Rules.title(item.title).substringBeforeLast('.', Rules.title(item.title)) +
                    "." +
                    item.fileName.substringAfterLast('.')
            val document = entry.document?.let(Uri::parse) ?: withContext(NonCancellable) {
                check(!entry.creatingDocument) { context.getString(R.string.uncertain_document) }
                dao.update(entry.copy(creatingDocument = true))
                val uri = requireNotNull(
                    DocumentsContract.createDocument(context.contentResolver, parent, item.mime, name)
                ) { context.getString(R.string.folder_inaccessible) }
                saved = entry.copy(document = uri.toString())
                dao.update(saved)
                uri
            }
            val output = requireNotNull(context.contentResolver.openOutputStream(document, "wt"))
            output.use { out ->
                target.inputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        copied += n
                    }
                    check(copied == item.bytes) { context.getString(R.string.size_failed) }
                }
            }
        }
        saved.document?.let { document ->
            val input = requireNotNull(context.contentResolver.openInputStream(Uri.parse(document)))
            val actual = input.use { digest(it, item.bytes) }
            val expected = target.inputStream().use { digest(it, item.bytes) }
            check(actual.contentEquals(expected)) { context.getString(R.string.size_failed) }
            if (!saved.copied) {
                saved = saved.copy(copied = true)
                dao.update(saved)
            }
        }
        val published = item.copy(exportedUri = saved.document)
        withContext(NonCancellable) {
            db.withTransaction {
                val owner = dao.job(item.id)
                if (owner != null && !owner.commitDecided) {
                    if (dao.decidePublication(item.id, owner.attempt) != 1)
                        throw CancellationException()
                }
            }
            db.withTransaction {
                dao.job(item.id)?.let { job ->
                    check(dao.complete(item.id) == 1)
                    dao.addCompletion(CompletionEvent("${job.id}/${job.attempt}", published.title,
                        System.currentTimeMillis()))
                }
                if (dao.find(item.id) == null) dao.add(published)
                dao.forgetTracks(item.id)
                dao.indexed(item.id)
            }
        }
        return published
    }

    private suspend fun digest(input: InputStream, size: Long): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        val block = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = input.read(block)
            if (n < 0) break
            total += n
            check(total <= size) { context.getString(R.string.size_failed) }
            digest.update(block, 0, n)
        }
        check(total == size) { context.getString(R.string.size_failed) }
        return digest.digest()
    }

    suspend fun delete(item: Media, beforeRemove: suspend () -> Unit = {}) =
        withContext(Dispatchers.IO) {
            writeMedia(item.id) {
                beforeRemove()
                val original = file(item)
                val pending = child(deleting, item.id)
                check(!pending.exists()) { context.getString(R.string.delete_failed) }
                withContext(NonCancellable) {
                    dao.prepareRemoval(PendingRemoval(item.id, item.fileName))
                    try {
                        if (original.exists()) check(original.renameTo(pending)) {
                            context.getString(R.string.delete_failed)
                        }
                        dao.remove(item.id)
                    } catch (e: Exception) {
                        if (!pending.exists() || (!original.exists() && pending.renameTo(original)))
                            dao.finishRemoval(item.id)
                        throw e
                    }
                    if (!pending.exists() || pending.delete()) dao.finishRemoval(item.id)
                }
            }
            Unit
        }

    suspend fun export(item: Media, uri: Uri) = readMedia(item.id) {
        withContext(Dispatchers.IO) {
            val original = file(item)
            check(original.isFile && original.length() == item.bytes) {
                context.getString(R.string.file_unavailable)
            }
            val resolver = context.contentResolver
            val empty = resolver.openInputStream(uri)?.use { it.read() < 0 } ?: false
            require(empty) { context.getString(R.string.export_empty) }
            requireNotNull(resolver.openOutputStream(uri, "wt")).use { out ->
                original.inputStream().use { check(it.copyTo(out) == item.bytes) }
            }
        }
    }
}
