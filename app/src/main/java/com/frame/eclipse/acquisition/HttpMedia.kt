package com.frame.eclipse.acquisition

import android.media.MediaDataSource
import android.media.MediaMetadataRetriever
import com.frame.eclipse.domain.Rules
import okhttp3.*
import java.io.IOException
import java.net.InetAddress
import java.util.concurrent.TimeUnit

data class Choice(val height: Int, val format: String, val bytes: Long?)
data class Source(val url: String, val title: String, val duration: Long?, val choices: List<Choice>,
                  val audio: Boolean, val thumbnail: String? = null)

class HttpMedia {
    private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .dns(object : Dns { override fun lookup(hostname: String) = InetAddress.getAllByName(hostname).toList().also { addresses ->
            if (addresses.isEmpty() || addresses.any { !Rules.publicAddress(it) }) throw IOException("Адрес недоступен")
        } }).connectTimeout(12, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()

    fun open(url: String, range: String? = null, validator: String? = null): Response {
        var uri = Rules.url(url)
        repeat(5) {
            val req = Request.Builder().url(uri.toASCIIString()).header("Accept-Encoding", "identity")
            if (range != null) req.header("Range", range)
            if (validator != null) req.header("If-Range",validator)
            val resp = client.newCall(req.build()).execute()
            if (resp.code !in listOf(301,302,303,307,308)) {
                if (!resp.isSuccessful) {
                    val code = resp.code
                    resp.close()
                    if (code in listOf(401,403,404,410,451)) error("Источник ограничил доступ к файлу")
                    throw IOException("Ошибка сети · HTTP $code")
                }
                return resp
            }
            val location = resp.use { it.header("Location") } ?: error("Источник не указал адрес")
            uri = Rules.url(uri.resolve(location).toString())
        }
        error("Слишком много перенаправлений")
    }

    fun inspect(url: String): Source {
        val initial = open(url, "bytes=0-0").use {
            val total = if (it.code == 206) it.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                        else it.body?.contentLength()?.takeIf { n -> n > 0 }
            total ?: -1
        }
        val deadline = android.os.SystemClock.elapsedRealtime() + 45_000
        val source = object : MediaDataSource() {
            var budget = 8L * 1024 * 1024
            override fun getSize() = initial
            override fun close() {}
            override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                if (initial >= 0 && position >= initial) return -1
                if (size == 0) return 0
                if (budget <= 0 || android.os.SystemClock.elapsedRealtime() > deadline) throw IOException("Не удалось прочитать метаданные")
                val count = minOf(size, 128 * 1024, budget.toInt())
                return open(url, "bytes=$position-${position + count - 1}").use {
                    if (position != 0L && (it.code != 206 || it.header("Content-Range")?.startsWith("bytes $position-") != true))
                        throw IOException("Сервер не поддерживает чтение метаданных по диапазону")
                    val stream = requireNotNull(it.body).byteStream()
                    val n = stream.read(buffer, offset, count)
                    budget -= maxOf(1,n)
                    n
                }
            }
        }
        val reader = MediaMetadataRetriever()
        try {
            reader.setDataSource(source)
            fun value(key: Int) = reader.extractMetadata(key)
            val height = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val audio = value(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            require(height != null || audio) { "Нет доступных форматов" }
            val title = value(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: Rules.url(url).path.substringAfterLast('/').ifBlank { "FRAME" }
            val choices = if (height != null && height in 144..2160) listOf(Choice(height, "direct", initial.takeIf { it > 0 })) else emptyList()
            return Source(url, Rules.title(title), value(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(), choices, audio)
        } finally { reader.release(); source.close() }
    }
}
