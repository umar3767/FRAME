package com.frame.eclipse.acquisition

import com.frame.eclipse.domain.Rules
import com.frame.eclipse.data.TrackSelection

internal fun TrackSelection.resolve(rows: List<StreamFormat>): List<StreamFormat>? {
    val keys = listOfNotNull(videoKey, audioKey)
    if (keys.isEmpty()) return null
    return keys.map { key -> rows.singleOrNull { it.key == key } ?: return null }
}


internal data class StreamFormat(
    val id: String,
    val url: String,
    val extension: String,
    val height: Int,
    val videoCodec: String,
    val audioCodec: String,
    val bitrate: Double,
    val bytes: Long?,
    val width: Int? = null,
    val nominalHeight: Int? = null,
    val rotation: Int? = null,
) {
    // Length-prefix extractor identifiers, which need not be safe as URL or filename components.
    val key get() = listOf(id, extension, videoCodec, audioCodec, width, height, rotation)
        .joinToString("") { it.toString().let { value -> "${value.length}:$value" } }

    val tier get() = nominalHeight ?: height
    val hasAudio
        get() = audioCodec.isNotBlank() && audioCodec != "none"

    private val aac
        get() = audioCodec.startsWith("mp4a") || audioCodec.startsWith("aac")

    private val avc
        get() = videoCodec.startsWith("avc") || videoCodec.startsWith("h264")

    companion object {
        fun defaultTier(available: Set<Int>, preferred: Int): Int? =
            available.filter { it <= preferred }.maxOrNull()

        fun audio(formats: List<StreamFormat>, preferAac: Boolean): StreamFormat? =
            formats
                .filter { it.hasAudio }
                .maxWithOrNull(
                    compareBy<StreamFormat>(
                        { it.videoCodec == "none" },
                        { preferAac && it.aac },
                        { it.bitrate },
                    )
                )

        fun choices(formats: List<StreamFormat>): List<Choice> {
            val audio = audio(formats, preferAac = true)
            return formats
                .filter {
                    it.extension == "mp4" && it.videoCodec != "none" &&
                        (it.tier in 144..2160 || (it.width != null && it.width in 144..2160 && it.height > 2160))
                }
                .groupBy { it.tier }
                .map { (height, candidates) ->
                    val selected =
                        candidates.maxWith(
                            compareBy<StreamFormat>(
                                { it.avc },
                                { it.hasAudio && it.aac },
                                { it.hasAudio },
                                { it.bitrate },
                            )
                        )
                    val bytes =
                        if (selected.hasAudio || audio == null) selected.bytes
                        else Rules.totalBytes(listOf(selected.bytes, audio.bytes))
                    val selection = TrackSelection(selected.key, audio?.key?.takeUnless { selected.hasAudio },
                        selected.width, selected.height, selected.rotation)
                    val dimensions = selected.width?.takeIf { selected.nominalHeight == null &&
                        (it < selected.height || selected.rotation in listOf(90, 270)) }
                    val label = if (dimensions == null) "${height}p" else "${dimensions}×${selected.height}"
                    Choice(height, selected.id, bytes, selection, label)
                }
                .sortedByDescending { it.height }
        }
    }
}
