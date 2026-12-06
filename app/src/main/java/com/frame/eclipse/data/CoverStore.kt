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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CoverStore(context: Context) {
    private val directory = File(context.cacheDir, "art")
    private val lock = Any()
    private val memory =
        object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
            override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
        }

    fun cached(id: String): Bitmap? = memory.get(id)

    fun diskBytes(): Long = directory.listFiles()?.sumOf(File::length) ?: 0

    fun clear() =
        synchronized(lock) {
            memory.evictAll()
            directory.deleteRecursively()
            Unit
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

    suspend fun source(url: String, bytes: () -> ByteArray? = { null }): Bitmap? {
        val key = "source-" + java.util.UUID.nameUUIDFromBytes(url.toByteArray(Charsets.UTF_8))
        return image(key) { bytes()?.let(::decode) }
    }

    private suspend fun image(key: String, load: () -> Bitmap?): Bitmap? =
        withContext(Dispatchers.IO) {
            memory.get(key)?.let {
                return@withContext it
            }
            val image = File(directory, key + ".jpg")
            val saved = if (image.isFile) BitmapFactory.decodeFile(image.path) else null
            if (saved != null) {
                image.setLastModified(System.currentTimeMillis())
                memory.put(key, saved)
                return@withContext saved
            }
            val cover =
                try {
                    load()
                } catch (_: RuntimeException) {
                    null
                } ?: return@withContext null
            synchronized(lock) {
                memory.put(key, cover)
                if (directory.isDirectory || directory.mkdirs()) {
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
                            directory.listFiles().orEmpty().sortedBy(File::lastModified)) {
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
