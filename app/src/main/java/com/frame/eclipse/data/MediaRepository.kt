package com.frame.eclipse.data

import android.content.Context
import android.net.Uri
import android.media.MediaMetadataRetriever
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.frame.eclipse.domain.Rules
import kotlinx.coroutines.*
import java.io.File
import java.io.InputStream
import java.util.UUID

class MediaRepository(private val context: Context, private val db: FrameDb) {
    private val root get() = File(context.filesDir, "media").apply { mkdirs() }
    val stage get() = File(context.filesDir, "staging").apply { mkdirs() }
    private val dao = db.catalog()
    fun file(item: Media) = File(root, item.fileName)
    fun share(item: Media): Uri = FileProvider.getUriForFile(context, context.packageName + ".files", file(item))
    fun staging(id: String) = File(stage, UUID.fromString(id).toString()).apply { mkdirs() }
    suspend fun stream(input: InputStream, file: File, expected: Long?, report: suspend (Long) -> Unit = {}) {
        require(expected == null || Rules.roomFor(file.parentFile!!.usableSpace, expected, 1)) { "Недостаточно памяти" }
        file.outputStream().buffered().use { dest ->
            val block = ByteArray(64 * 1024)
            var total = 0L
            var nextCheck = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val size = input.read(block)
                if (size < 0) break
                if (total >= nextCheck) {
                    check(Rules.roomFor(file.parentFile!!.usableSpace, block.size.toLong(), 1)) { "Недостаточно памяти" }
                    nextCheck = total + 1024 * 1024
                }
                dest.write(block, 0, size)
                total += size
                report(total)
            }
            check(total > 0 && (expected == null || expected == total)) { "Неполный файл" }
        }
    }
    suspend fun import(uri: Uri): Media = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var title = "FRAME"
        var bytes: Long? = null
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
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
        } finally { temp.parentFile?.deleteRecursively() }
    }
    suspend fun publish(id: String, title: String, temp: File, source: String? = null, exportedUri: String? = null): Media = withContext(Dispatchers.IO) {
        dao.find(id)?.let { return@withContext it }
        val reader = MediaMetadataRetriever()
        val info = try {
            reader.setDataSource(temp.path)
            val duration = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
            val mime = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
            val video = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            val audio = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            check(duration > 0 && (video || audio) && temp.length() > 0) { "Файл повреждён или формат не поддерживается" }
            val ext = when { mime == "audio/mpeg" -> "mp3"; mime.endsWith("/mp4") -> if (video) "mp4" else "m4a"; else -> android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "media" }
            Media(id, Rules.title(title), "$id.$ext", if (!video && mime == "video/mp4") "audio/mp4" else mime,
                duration, temp.length(), reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0,
                System.currentTimeMillis(), sourceId = source, exportedUri = exportedUri)
        } finally { reader.release() }
        val target = file(info)
        check(temp.renameTo(target)) { "Не удалось сохранить файл" }
        try {
            db.withTransaction { dao.add(info) }
        } catch (failure: Exception) {
            target.renameTo(temp)
            throw failure
        }
        info
    }
    suspend fun delete(item: Media) = withContext(Dispatchers.IO) {
        val original = file(item)
        if (original.exists()) check(original.delete()) { "Не удалось удалить файл" }
        dao.remove(item.id)
    }
    suspend fun export(item: Media, uri: Uri) = withContext(Dispatchers.IO) {
        val dest = requireNotNull(context.contentResolver.openOutputStream(uri, "wt"))
        try { dest.use { out -> file(item).inputStream().use { it.copyTo(out) } } }
        catch (e: Exception) { runCatching { context.contentResolver.delete(uri, null, null) }; throw e }
    }
}
