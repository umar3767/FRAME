package com.frame.eclipse.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import java.io.File
import java.io.IOException
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CacheClearReport(val removedBytes: Long, val failedEntries: Int)

class CoverStore(context: Context) {
    private val directory = File(context.cacheDir, "art")
    private val lock = Any()
    private var generation = 0L
    // Bound the number of locks while coalescing decodes of the same cache entry.
    private val decoders = Array(64) { Mutex() }
    private val cacheName = Regex("(?:source-)?[a-zA-Z0-9_-]{1,128}\\.jpg|cover-[0-9]+\\.part")

    private fun entries(): List<File> {
        if (!Files.isDirectory(directory.toPath(), NOFOLLOW_LINKS)) return emptyList()
        return (directory.listFiles() ?: throw IOException("Cannot list cover cache")).filter {
            cacheName.matches(it.name) && Files.isRegularFile(it.toPath(), NOFOLLOW_LINKS)
        }
    }
    private val memory =
        object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
            override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
        }

    fun cached(id: String): Bitmap? = memory.get(id)

    internal fun trimMemory(background: Boolean) {
        if (background) memory.evictAll() else memory.trimToSize(memory.size() / 2)
    }

    fun diskBytes(): Long = synchronized(lock) { entries().sumOf(File::length) }

    // Keep the existing API for callers that require an all-or-error result.
    fun clear() {
        check(clearWithReport().failedEntries == 0) { "Cover cache was only partly cleared" }
    }

    fun clearWithReport(): CacheClearReport = synchronized(lock) {
        memory.evictAll()
        generation++
        var removed = 0L
        var failed = 0
        for (entry in entries()) {
            try {
                // Recheck ownership without following links; report only successfully
                // unlinked cache bytes, not a promise about filesystem free space.
                val attributes = Files.readAttributes(entry.toPath(), BasicFileAttributes::class.java, NOFOLLOW_LINKS)
                if (attributes.isRegularFile && Files.deleteIfExists(entry.toPath())) {
                    val size = attributes.size().coerceAtLeast(0L)
                    removed += minOf(size, Long.MAX_VALUE - removed)
                }
            } catch (_: NoSuchFileException) {
                // An already absent entry contributes no removed bytes.
            } catch (_: IOException) {
                failed++
            } catch (_: SecurityException) {
                failed++
            }
        }
        CacheClearReport(removed, failed)
    }

    private fun read(item: Media, file: File): Bitmap? {
        val reader = MediaMetadataRetriever()
        try {
            reader.setDataSource(file.path)
            if (item.video) {
                if (Build.VERSION.SDK_INT < 27)
                    return ThumbnailUtils.createVideoThumbnail(
                        file.path,
                        MediaStore.Video.Thumbnails.MINI_KIND,
                    )
                val width =
                    reader
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull()
                        ?.coerceAtLeast(1) ?: 480
                val height = (480L * item.height / width).coerceIn(1L, 720L).toInt()
                return reader.getScaledFrameAtTime(
                    0,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    480,
                    height,
                )
            }
            val data = reader.embeddedPicture ?: return null
            return decode(data)
        } finally {
            reader.release()
        }
    }

    private fun decode(data: ByteArray): Bitmap? {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, size)
        if (size.outWidth <= 0 || size.outHeight <= 0) return null
        val options =
            BitmapFactory.Options().apply {
                inSampleSize =
                    Integer.highestOneBit(
                        (maxOf(size.outWidth, size.outHeight) / 480).coerceAtLeast(1)
                    )
            }
        return BitmapFactory.decodeByteArray(data, 0, data.size, options)
    }

    suspend fun get(item: Media, file: File): Bitmap? = image(item.id) { read(item, file) }

    suspend fun source(url: String, bytes: suspend () -> ByteArray? = { null }): Bitmap? {
        val key = "source-" + java.util.UUID.nameUUIDFromBytes(SourceLinks.descriptor(url).toByteArray(Charsets.UTF_8))
        return image(key) { bytes()?.let(::decode) }
    }

    private suspend fun image(key: String, load: suspend () -> Bitmap?): Bitmap? {
        memory.get(key)?.let { return it }
        return decoders[key.hashCode() and (decoders.size - 1)].withLock { loadImage(key, load) }
    }

    private suspend fun loadImage(key: String, load: suspend () -> Bitmap?): Bitmap? =
        withContext(Dispatchers.IO) {
            memory.get(key)?.let {
                return@withContext it
            }
            require(cacheName.matches("$key.jpg"))
            val started = synchronized(lock) { generation }
            val image = File(directory, key + ".jpg")
            val saved = if (Files.isDirectory(directory.toPath(), NOFOLLOW_LINKS) &&
                Files.isRegularFile(image.toPath(), NOFOLLOW_LINKS)) {
                BitmapFactory.decodeFile(image.path)
            } else null
            if (saved != null) {
                synchronized(lock) {
                    if (started != generation) return@withContext null
                    image.setLastModified(System.currentTimeMillis())
                    memory.put(key, saved)
                }
                return@withContext saved
            }
            val cover =
                try {
                    load()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: RuntimeException) {
                    null
                } ?: return@withContext null
            currentCoroutineContext().ensureActive()
            synchronized(lock) {
                if (started != generation) return@withContext null
                memory.put(key, cover)
                if (Files.isDirectory(directory.toPath(), NOFOLLOW_LINKS) || directory.mkdir()) {
                    runCatching {
                        val temp = File.createTempFile("cover-", ".part", directory)
                        try {
                            temp.outputStream().use {
                                check(cover.compress(Bitmap.CompressFormat.JPEG, 82, it))
                            }
                            check(temp.renameTo(image))
                        } finally {
                            temp.delete()
                        }
                        var size = diskBytes()
                        for (entry in
                            entries().sortedBy(File::lastModified)) {
                            if (size <= 24 * 1024 * 1024) break
                            val bytes = entry.length()
                            if (entry.delete()) size -= bytes
                        }
                    }
                }
            }
            cover
        }
}
