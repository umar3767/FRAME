package com.frame.eclipse.acquisition

import com.frame.eclipse.domain.Rules

internal data class StreamFormat(
    val id: String,
    val url: String,
    val extension: String,
    val height: Int,
    val videoCodec: String,
    val audioCodec: String,
    val bitrate: Double,
    val bytes: Long?,
) {
    val hasAudio
        get() = audioCodec.isNotBlank() && audioCodec != "none"

    private val aac
        get() = audioCodec.startsWith("mp4a") || audioCodec.startsWith("aac")

    private val avc
        get() = videoCodec.startsWith("avc") || videoCodec.startsWith("h264")

    companion object {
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
                    it.extension == "mp4" && it.videoCodec != "none" && it.height in 144..2160
                }
                .groupBy { it.height }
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
                    Choice(height, selected.id, bytes)
                }
                .sortedByDescending { it.height }
        }
    }
}
