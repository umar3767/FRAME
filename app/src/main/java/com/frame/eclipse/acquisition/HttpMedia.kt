package com.frame.eclipse.acquisition

import android.media.MediaDataSource
import android.media.MediaMetadataRetriever
import com.frame.eclipse.R
import com.frame.eclipse.domain.Rules
import com.frame.eclipse.data.TrackSelection
import java.io.IOException
import okhttp3.*
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicReference

/** The UI may display only these application-owned messages, never source diagnostics. */
class SourceUnavailable(
    val resource: Int,
    context: android.content.Context,
    val retryAt: Long? = null,
    val httpStatus: Int? = null,
) : Exception(
    if (httpStatus == null) context.getString(resource)
    else context.getString(R.string.source_http_detail, context.getString(resource), httpStatus)
)

data class Choice(val height: Int, val format: String, val bytes: Long?,
    val selection: TrackSelection? = null, val label: String = "${height}p")

data class Source(
    val url: String,
    val title: String,
    val duration: Long?,
    val choices: List<Choice>,
    val audio: Boolean,
    val thumbnail: String? = null,
    val preview: ByteArray? = null,
    val audioSelection: TrackSelection? = null,
)

internal class RangeRejected : IOException()

class HttpMedia
internal constructor(
    internal val context: android.content.Context,
    private val calls: Call.Factory,
) {
    constructor(context: android.content.Context) : this(context, NetworkCalls(context.applicationContext as com.frame.eclipse.FrameApp))

    private data class PartialContent(val first: Long, val last: Long, val total: Long?) {
        val length: Long get() = last - first + 1
    }

    companion object {
        private fun partialContent(response: Response): PartialContent? {
            val match =
                Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+|\\*)")
                    .matchEntire(response.header("Content-Range").orEmpty()) ?: return null
            val first = match.groupValues[1].toLongOrNull() ?: return null
            val last = match.groupValues[2].toLongOrNull() ?: return null
            val rawTotal = match.groupValues[3]
            val total = if (rawTotal == "*") null else rawTotal.toLongOrNull() ?: return null
            if (last < first || last == Long.MAX_VALUE || (total != null && last >= total))
                return null
            return PartialContent(first, last, total)
        }

        /** For a validated 206 response use its range length, including chunked bodies. */
        internal fun responseBytes(response: Response): Long? =
            if (response.code == 206) partialContent(response)?.length
            else response.body?.contentLength()?.takeIf { it >= 0 }

        internal fun representationLength(response: Response): Long? =
            if (response.code == 206) partialContent(response)?.total else responseBytes(response)

        private fun validPartial(response: Response, range: String?): Boolean {
            val requested =
                Regex("bytes=([0-9]+)-([0-9]*)").matchEntire(range.orEmpty()) ?: return false
            val first = requested.groupValues[1].toLongOrNull() ?: return false
            val rawLast = requested.groupValues[2]
            val last = if (rawLast.isEmpty()) null else rawLast.toLongOrNull() ?: return false
            val actual = partialContent(response) ?: return false
            if (actual.first != first) return false
            if (last != null) {
                if (actual.last > last) return false
            } else {
                // An open-ended resume must contain the remainder of the resource.
                val total = actual.total ?: return false
                if (actual.last != total - 1) return false
            }
            val length = response.body?.contentLength() ?: return false
            return length < 0 || length == actual.length
        }

    }

    /** The block reads one response at a time, including redirect and metadata range requests. */
    internal suspend fun <T> cancellable(network: android.net.Network? = null, block: suspend (HttpMedia) -> T): T = coroutineScope {
        val owner = coroutineContext.job
        val active = AtomicReference<Call?>()
        val scoped = HttpMedia(context, object : Call.Factory {
            override fun newCall(request: Request): Call {
                val routed = if (network == null) request else request.newBuilder().tag(android.net.Network::class.java, network).build()
                val call = calls.newCall(routed)
                active.set(call)
                if (!owner.isActive) call.cancel()
                return call
            }
        })
        val watcher = launch(Dispatchers.IO, start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                if (!owner.isActive) active.get()?.cancel()
            }
        }
        try {
            block(scoped)
        } catch (e: IOException) {
            owner.ensureActive()
            throw e
        } finally {
            if (!owner.isActive) active.get()?.cancel()
            watcher.cancel()
        }
    }

    fun open(url: String, range: String? = null, validator: String? = null): Response {
        var uri = Rules.url(url)
        repeat(5) {
            val req =
                Request.Builder().url(uri.toASCIIString()).header("Accept-Encoding", "identity")
            if (range != null) req.header("Range", range)
            if (validator != null) req.header("If-Range", validator)
            val resp = calls.newCall(req.build()).execute()
            if (resp.code !in listOf(301, 302, 303, 307, 308)) {
                if (!resp.isSuccessful) {
                    val code = resp.code
                    val retryAt = Rules.retryAfter(resp.header("Retry-After"), System.currentTimeMillis())
                    resp.close()
                    if (code == 416 && validator != null) throw RangeRejected()
                    if (code == 503 && retryAt != null)
                        throw SourceUnavailable(R.string.retry_later, context, retryAt)
                    when (code) {
                        401,
                        403,
                        451 -> throw SourceUnavailable(R.string.source_restricted, context, httpStatus = code)
                        429 -> throw SourceUnavailable(R.string.source_rate_limited, context, retryAt)
                        404,
                        410 -> throw SourceUnavailable(R.string.source_missing, context)
                        408,
                        in 500..599 ->
                            throw IOException(context.getString(R.string.http_error, code))
                        else -> throw SourceUnavailable(R.string.formats_failed, context)
                    }
                }
                if (resp.code == 206 && !validPartial(resp, range)) {
                    resp.close()
                    if (validator != null) throw RangeRejected()
                    throw IOException(context.getString(R.string.incomplete_file))
                }
                return resp
            }
            val location =
                resp.use { it.header("Location") }
                    ?: error(context.getString(R.string.missing_redirect))
            uri = Rules.url(uri.resolve(location).toString())
        }
        error(context.getString(R.string.redirects_exceeded))
    }

    fun inspect(url: String): Source {
        val initial =
            open(url, "bytes=0-0").use {
                val total =
                    if (it.code == 206)
                        it.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                    else it.body?.contentLength()?.takeIf { n -> n > 0 }
                total ?: -1
            }
        val deadline = android.os.SystemClock.elapsedRealtime() + 45_000
        val source =
            object : MediaDataSource() {
                private var remaining = 8L * 1024 * 1024
                private var blockStart = -1L
                private var block = ByteArray(0)

                override fun getSize() = initial

                override fun close() {
                    block = ByteArray(0)
                }

                @Synchronized
                override fun readAt(
                    position: Long,
                    buffer: ByteArray,
                    offset: Int,
                    size: Int,
                ): Int {
                    if (initial >= 0 && position >= initial) return -1
                    if (size == 0) return 0
                    if (
                        position < blockStart ||
                            position >= blockStart + block.size ||
                            blockStart < 0
                    ) {
                        check(
                            remaining > 0 && android.os.SystemClock.elapsedRealtime() < deadline
                        ) {
                            context.getString(R.string.metadata_limit)
                        }
                        val count =
                            minOf(
                                    256 * 1024L,
                                    remaining,
                                    if (initial >= 0) initial - position else Long.MAX_VALUE,
                                )
                                .toInt()
                        open(url, "bytes=$position-${position+count-1}").use { response ->
                            val stream = requireNotNull(response.body).byteStream()
                            if (response.code == 206) {
                                require(
                                    response
                                        .header("Content-Range")
                                        ?.startsWith("bytes $position-") == true
                                )
                            } else {
                                // Some public file servers ignore Range. Bound forward scanning and
                                // all reads.
                                check(position + count <= remaining) {
                                    context.getString(R.string.range_unsupported)
                                }
                                var skipped = 0L
                                while (skipped < position) {
                                    val n = stream.skip(position - skipped)
                                    if (n <= 0) return -1
                                    skipped += n
                                }
                                remaining -= skipped
                            }
                            val data = ByteArray(count)
                            var read = 0
                            while (read < count) {
                                val n = stream.read(data, read, count - read)
                                if (n < 0) break
                                read += n
                            }
                            blockStart = position
                            block = if (read == count) data else data.copyOf(read)
                            remaining -= maxOf(1, read)
                        }
                    }
                    val start = (position - blockStart).toInt()
                    val copied = minOf(size, block.size - start)
                    if (copied <= 0) return -1
                    block.copyInto(buffer, offset, start, start + copied)
                    return copied
                }
            }
        val reader = MediaMetadataRetriever()
        try {
            reader.setDataSource(source)
            fun value(key: Int) = reader.extractMetadata(key)
            val height = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val width = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val rotation = value(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull()
            val audio = value(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            require(height != null || audio) { context.getString(R.string.no_formats) }
            val title =
                value(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?: Rules.url(url).path.substringAfterLast('/').ifBlank { "FRAME" }
            val choices =
                if (height != null && (height in 144..2160 || (height > 2160 && width != null && width in 144..2160))) {
                    val label = if (width != null && (width < height || rotation in listOf(90, 270)))
                        "${width}×${height}" else "${height}p"
                    listOf(Choice(height, "direct", initial.takeIf { it > 0 },
                        TrackSelection("direct", null, width, height, rotation), label))
                }
                else emptyList()
            val preview =
                if (height != null && android.os.Build.VERSION.SDK_INT >= 27)
                    runCatching {
                            val width =
                                value(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                                    ?.toIntOrNull()
                                    ?.coerceAtLeast(1) ?: 320
                            reader
                                .getScaledFrameAtTime(
                                    0,
                                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                                    240,
                                    (240L * height / width).toInt().coerceIn(1, 480),
                                )
                                ?.let { bitmap ->
                                    try {
                                        java.io.ByteArrayOutputStream().use { output ->
                                            bitmap.compress(
                                                android.graphics.Bitmap.CompressFormat.JPEG,
                                                78,
                                                output,
                                            )
                                            output.toByteArray()
                                        }
                                    } finally {
                                        bitmap.recycle()
                                    }
                                }
                        }
                        .getOrNull()
                else null
            return Source(
                url,
                Rules.title(title),
                value(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(),
                choices,
                audio,
                preview = preview,
            )
        } finally {
            reader.release()
            source.close()
        }
    }
}
