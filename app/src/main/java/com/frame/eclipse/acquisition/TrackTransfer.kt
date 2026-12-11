package com.frame.eclipse.acquisition

import android.os.SystemClock
import com.frame.eclipse.data.*
import com.frame.eclipse.domain.Rules
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import kotlinx.coroutines.*
import okhttp3.Response
import java.util.Base64
import com.frame.eclipse.R

internal data class TransferTrack(val url: String, val format: String)

private fun fingerprint(value: String) =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

private fun strongValidator(value: String?) = value?.takeIf {
    it.length in 2..512 && it.first() == '"' && it.last() == '"' &&
        it.substring(1, it.lastIndex).all { c -> c.code == 0x21 || c.code in 0x23..0x7e || c.code in 0x80..0xff }
}

internal class TrackTransfer(private val dao: Catalog, private val row: JobRow) {
    suspend fun fetch(http: HttpMedia, track: TransferTrack, ordinal: Int, directory: File,
        progress: suspend (position: Long, total: Long?, received: Long) -> Unit): File {
        val file = File(directory, "source-$ordinal")
        val identity = fingerprint(listOf(row.source, row.kind, row.quality, row.silentVideo,
            track.format, track.url).joinToString("\u0000"))
        val saved = dao.track(row.id, ordinal)?.takeIf {
            it.representation == identity && it.offset in 1..it.total &&
                Files.isRegularFile(file.toPath(), NOFOLLOW_LINKS) && file.length() >= it.offset
        }
        // A complete previous track can be revalidated by fetching its final byte.
        val offset = saved?.let { minOf(it.offset, it.total - 1) } ?: 0
        val ranged = if (saved != null && offset > 0) try {
            http.open(track.url, "bytes=$offset-", saved.validator)
        } catch (_: RangeRejected) { null } else null
        val append = ranged != null && saved != null && ranged.code == 206 &&
            ranged.header("ETag") == saved.validator && HttpMedia.representationLength(ranged) == saved.total &&
            fingerprint(ranged.request.url.toString()) == saved.endpointHash
        val response = when {
            ranged == null -> http.open(track.url)
            append || ranged.code == 200 -> ranged
            else -> { ranged.close(); http.open(track.url) }
        }
        response.use {
            copy(http, it, file, identity, ordinal, if (append) saved else null, if (append) offset else 0, progress)
        }
        return file
    }

    private suspend fun copy(http: HttpMedia, response: Response, file: File, identity: String, ordinal: Int,
        previous: TrackCheckpoint?, start: Long, progress: suspend (Long, Long?, Long) -> Unit) {
        if (!response.header("Content-Encoding", "identity").equals("identity", true))
            throw IOException("Unexpected content encoding")
        val expected = HttpMedia.representationLength(response)
        val etag = strongValidator(response.header("ETag"))
        val advertised = contentHash(response, "Repr-Digest") ?: if (start == 0L)
            contentHash(response, "Content-Digest") ?: contentHash(response, "Digest") else null
        val expectedHash = advertised ?: previous?.sha256
        val partialHash = if (response.code == 206) contentHash(response, "Content-Digest") else null
        val segment = partialHash?.let { MessageDigest.getInstance("SHA-256") }
        val checkpoint = if ((partialHash == null || expectedHash != null) && etag != null && expected != null && expected > 0 &&
            (response.code == 206 || response.header("Accept-Ranges").equals("bytes", true)))
            TrackCheckpoint(row.id, ordinal, identity, fingerprint(response.request.url.toString()), etag, expected, start, expectedHash)
        else null
        val directory = requireNotNull(file.parentFile)
        if (expected != null && !Rules.roomFor(directory.usableSpace, expected - start, 2)) throw StorageFull()
        // Invalidate the previous identity before replacing any bytes.
        if (start == 0L) dao.forgetTrack(row.id, ordinal)
        dao.canResume(row.id, row.attempt, checkpoint != null)
        FileChannel.open(file.toPath(), WRITE, CREATE, NOFOLLOW_LINKS).use { output ->
            output.truncate(start)
            output.position(start)
            val buffer = ByteArray(64 * 1024)
            var position = start
            var synced = start
            var lastSync = SystemClock.elapsedRealtime()
            var spaceCheckAt = start
            suspend fun save() {
                if (checkpoint != null && position > synced) {
                    output.force(true)
                    if (dao.saveTrack(checkpoint.copy(offset = position), row.attempt)) synced = position
                    lastSync = SystemClock.elapsedRealtime()
                }
            }
            try {
                requireNotNull(response.body).byteStream().use { input ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        if (expected != null && n > expected - position) throw IOException("Excess track bytes")
                        if (position >= spaceCheckAt) {
                            if (!Rules.roomFor(directory.usableSpace, n.toLong(), 1)) throw StorageFull()
                            spaceCheckAt = position + 1024 * 1024
                        }
                        segment?.update(buffer, 0, n)
                        val block = ByteBuffer.wrap(buffer, 0, n)
                        while (block.hasRemaining()) output.write(block)
                        position = Math.addExact(position, n.toLong())
                        if (checkpoint != null && (position - synced >= 4 * 1024 * 1024 ||
                                SystemClock.elapsedRealtime() - lastSync >= 2_000)) save()
                        progress(position, expected, position - start)
                    }
                }
                if (position <= 0 || (expected != null && position != expected))
                    throw IOException("Incomplete track")
            } finally {
                withContext(NonCancellable) { save() }
            }
        }
        if ((segment != null && Base64.getEncoder().encodeToString(segment.digest()) != partialHash) ||
            (expectedHash != null && hashFile(file) != expectedHash)) {
            dao.forgetTrack(row.id, ordinal)
            throw SourceUnavailable(R.string.track_integrity_failed, http.context)
        }
    }

    private fun contentHash(response: Response, header: String): String? {
        val hashes = response.headers.values(header).flatMap { it.split(',') }
            .map { it.trim() }.filter { it.substringBefore('=').equals("sha-256", true) }
        if (hashes.isEmpty()) return null
        val values = hashes.map { field ->
            val value = field.substringAfter('=', "").trim()
            val raw = if (header == "Digest") value else {
                if (!value.startsWith(':') || !value.endsWith(':') || value.length < 2)
                    throw IOException("Malformed SHA-256 field")
                value.substring(1, value.lastIndex)
            }
            val bytes = try { Base64.getDecoder().decode(raw) }
                catch (e: IllegalArgumentException) { throw IOException("Malformed SHA-256", e) }
            if (bytes.size != 32) throw IOException("Invalid SHA-256 length")
            Base64.getEncoder().encodeToString(bytes)
        }
        return values.distinct().singleOrNull() ?: throw IOException("Conflicting SHA-256 fields")
    }

    private suspend fun hashFile(file: File): String {
        val hash = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val size = input.read(buffer)
                if (size < 0) break
                hash.update(buffer, 0, size)
            }
        }
        return Base64.getEncoder().encodeToString(hash.digest())
    }
}
