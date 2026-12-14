package com.frame.eclipse.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.extractor.text.subrip.SubripParser
import androidx.media3.extractor.text.webvtt.WebvttParser
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** A player-local snapshot. A document provider cannot change the bytes after validation. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class VideoSubtitles private constructor(private val data: ByteArray, private val mime: String) {
    fun source(context: Context, video: MediaItem): MediaSource {
        val uri = Uri.parse("frame-subtitle:current")
        val config = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mime)
            .setLabel(if (mime == MimeTypes.TEXT_VTT) "WebVTT" else "SRT")
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        // DefaultDataSource handles the local video file. Its fallback accepts only our sidecar.
        val factory = DefaultDataSource.Factory(context) {
            ByteArrayDataSource { requested ->
                if (requested != uri) throw IOException("Unknown subtitle URI")
                data
            }
        }
        return DefaultMediaSourceFactory(factory).createMediaSource(
            video.buildUpon().setSubtitleConfigurations(listOf(config)).build()
        )
    }

    companion object {
        // Both Media3 subtitle parsers work on complete byte arrays. Bound memory even for
        // a provider with unknown length or one returning an unrelated binary document.
        private const val MAX_BYTES = 4 * 1024 * 1024

        suspend fun parse(input: InputStream): VideoSubtitles? {
            val context = currentCoroutineContext()
            val buffer = ByteArray(8192)
            val bytes = ByteArrayOutputStream()
            while (true) {
                context.ensureActive()
                val count = input.read(buffer)
                if (count == -1) break
                if (count <= 0 || bytes.size() + count > MAX_BYTES) return null
                bytes.write(buffer, 0, count)
            }
            if (bytes.size() == 0) return null
            val data = bytes.toByteArray()
            val header = String(data, 0, minOf(data.size, 16), Charsets.UTF_8).removePrefix("\uFEFF")
            val vtt = header.startsWith("WEBVTT")
            val parser: SubtitleParser = if (vtt) WebvttParser() else SubripParser()
            var valid = false
            var invalid = false
            try {
                parser.parse(data, SubtitleParser.OutputOptions.allCues()) { group ->
                    context.ensureActive()
                    if (group.cues.any { !it.text.isNullOrBlank() }) {
                        if (group.startTimeUs < 0 || group.endTimeUs <= group.startTimeUs) invalid = true
                        else valid = true
                    }
                }
            } catch (_: Exception) {
                context.ensureActive()
                return null
            }
            if (!valid || invalid) return null
            return VideoSubtitles(data, if (vtt) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP)
        }
    }
}
