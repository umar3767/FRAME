package com.frame.eclipse.acquisition

import android.content.Context
import com.frame.eclipse.R
import com.frame.eclipse.domain.Rules
import com.yausername.youtubedl_android.YoutubeDL
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import com.frame.eclipse.FrameApp
import com.frame.eclipse.data.Preferences
import com.frame.eclipse.data.TrackSelection
import org.json.JSONObject

class Engine(private val context: Context) {
    val http = HttpMedia(context)
    private data class SourceDetails(val items: List<Source>, val formats: List<StreamFormat> = emptyList())
    private val metadataCache = ResolutionCache<SourceDetails>(
        CoroutineScope(SupervisorJob() + Dispatchers.IO), android.os.SystemClock::elapsedRealtime)

    private val root
        get() = File(context.noBackupFilesDir, "youtubedl-android")

    private val bin
        get() = File(context.applicationInfo.nativeLibraryDir)

    private var ready = false

    @Synchronized
    private fun initialize() {
        if (ready) return
        YoutubeDL.init(context)
        val installed = File(script())
        fun digest(file: File): String {
            val hash = java.security.MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(65536)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    hash.update(buffer, 0, n)
                }
            }
            return hash.digest().joinToString("") { "%02x".format(it) }
        }
        val expected = com.frame.eclipse.BuildConfig.DOWNLOADER_SHA256
        if (!installed.exists() || digest(installed) != expected) {
            val next = File.createTempFile("frame-runtime-", ".part", installed.parentFile)
            try {
                context.resources
                    .openRawResource(com.frame.eclipse.R.raw.ytdlp)
                    .use { data -> next.outputStream().use { data.copyTo(it) } }
                check(digest(next) == expected && next.renameTo(installed))
            } finally {
                next.delete()
            }
        }
        ready = true
    }

    private suspend fun run(binary: String, args: List<String>, limit: Int, timeout: Long): String =
        withContext(Dispatchers.IO) {
            if (binary == "libpython.so") initialize()
            val command = listOf(File(bin, binary).absolutePath) + args
            val builder = ProcessBuilder(command).directory(context.cacheDir)
            val python = File(root, "packages/python/usr")
            builder.environment().apply {
                put("LD_LIBRARY_PATH", python.path + "/lib")
                put("PYTHONHOME", python.path)
                put("PYTHONDONTWRITEBYTECODE", "1")
                put("SSL_CERT_FILE", File(python, "etc/tls/cert.pem").path)
                put("TMPDIR", context.cacheDir.path)
            }
            // The command's output can contain signed source URLs. Never put it in diagnostics.
            val extracting = binary == "libpython.so" && "--dump-single-json" in args
            val prefs = (context.applicationContext as FrameApp).prefs
            if (extracting && prefs.values.first()[Preferences.wifi] == true)
                throw SourceUnavailable(R.string.extractor_wifi_policy, context)
            if (!extracting) builder.redirectError(File("/dev/null"))
            val process = builder.start()
            val policy = if (extracting) launch {
                prefs.values.first { it[Preferences.wifi] == true }
                process.destroyForcibly()
                throw SourceUnavailable(R.string.extractor_wifi_policy, context)
            } else null
            process.outputStream.close()
            val diagnostics =
                if (extracting)
                    async {
                        process.errorStream.use { input ->
                            val tail = StringBuilder()
                            val block = ByteArray(2048)
                            while (true) {
                                val size = input.read(block)
                                if (size < 0) break
                                tail.append(String(block, 0, size, Charsets.UTF_8))
                                if (tail.length > 8192) tail.delete(0, tail.length - 8192)
                            }
                            tail.toString().lowercase()
                        }
                    }
                else null
            val output = ByteArrayOutputStream()
            try {
                withTimeout(timeout) {
                    while (process.isAlive || process.inputStream.available() > 0) {
                        ensureActive()
                        val available = process.inputStream.available()
                        if (available > 0) {
                            check(output.size() < limit) {
                                context.getString(R.string.response_large)
                            }
                            val bytes = ByteArray(minOf(available, 8192, limit - output.size()))
                            val n = process.inputStream.read(bytes)
                            if (n > 0) output.write(bytes, 0, n)
                        } else delay(20)
                    }
                    val exit = process.waitFor()
                    if (exit != 0 && diagnostics != null) {
                        val reason = diagnostics.await()
                        val resource = extractorFailureResource(reason)
                        // Log only the stable application error classification, never extractor output.
                        android.util.Log.i("FrameSourceStatus", context.resources.getResourceEntryName(resource))
                        throw SourceUnavailable(resource, context)
                    }
                    check(exit == 0) { context.getString(R.string.engine_exit, binary, exit) }
                }
                output.toString("UTF-8").trim()
            } finally {
                policy?.cancel()
                if (process.isAlive) process.destroyForcibly()
                process.inputStream.close()
            }
        }

    private fun script() = File(root, "yt-dlp/yt-dlp").absolutePath

    suspend fun downloaderVersion(): String =
        run("libpython.so", listOf(script(), "--version"), 2048, 15000)

    suspend fun latestDownloaderVersion(): String =
        withContext(Dispatchers.IO) {
            http.cancellable { adapter -> adapter.open("https://api.github.com/repos/yt-dlp/yt-dlp/releases/latest").use { response
                ->
                val source = requireNotNull(response.body).source()
                require(!source.request(512 * 1024L + 1))
                JSONObject(source.readUtf8()).getString("tag_name").also {
                    require(it.matches(Regex("[0-9.]+")))
                }
            } }
        }

    suspend fun versions(): String =
        listOf(
                run("libpython.so", listOf("--version"), 2048, 10000),
                run("libpython.so", listOf(script(), "--version"), 2048, 15000),
                run("libqjs.so", listOf("--dump", "-e", "print(6 * 7)"), 16384, 10000).let { report
                    ->
                    check(report.lineSequence().any { it.trim() == "42" }) {
                        context.getString(R.string.js_failed)
                    }
                    report.lineSequence().firstOrNull { it.contains("QuickJS memory usage") }
                        ?: "QuickJS · 6 × 7 = 42"
                },
                run("libffmpeg.so", listOf("-version"), 16384, 10000),
                run("libffprobe.so", listOf("-version"), 16384, 10000),
            )
            .joinToString("\n")

    private suspend fun metadata(input: String): SourceDetails {
        val url = Rules.sourceUrl(input)
        val uri = Rules.url(url)
        val adapter = when {
            uri.host.lowercase() !in Rules.youtubeHosts -> "direct"
            uri.path == "/playlist" -> "playlist"
            else -> "video"
        }
        val key = "$adapter-v1/${com.frame.eclipse.BuildConfig.DOWNLOADER_SHA256}/$url"
        return metadataCache.get(key) {
            when (adapter) {
                "direct" -> {
                    // Coalesce concurrent probes. A new consumer must revalidate arbitrary HTTP origins.
                    val source = http.cancellable { it.inspect(url) }
                    Resolution(SourceDetails(listOf(source)), 0, 0)
                }
                "playlist" -> extractPlaylist(url)
                else -> extractVideo(url)
            }
        }
    }

    private suspend fun extractVideo(url: String): Resolution<SourceDetails> {
        val args =
            listOf(
                script(),
                "--ignore-config",
                "--no-plugin-dirs",
                "--no-remote-components",
                "--no-cache-dir",
                "--no-js-runtimes",
                "--no-playlist",
                "--no-warnings",
                "--socket-timeout",
                "12",
                "--retries",
                "0",
                "--dump-single-json",
                "--",
                url,
            )
        val raw = run("libpython.so", args, 4 * 1024 * 1024, 55000)
        val data = JSONObject(raw)
        val rows = formats(data)
        val source = parse(url, data, rows)
        val urls = rows.asSequence().map { it.url } + listOfNotNull(source.thumbnail).asSequence()
        return Resolution(SourceDetails(listOf(source), rows), raw.toByteArray(Charsets.UTF_8).size,
            metadataLifetime(urls, System.currentTimeMillis()))
    }

    suspend fun inspect(input: String): List<Source> = metadata(input).items

    private suspend fun extractPlaylist(url: String): Resolution<SourceDetails> {
        val args = listOf(
            script(), "--ignore-config", "--no-plugin-dirs", "--no-remote-components",
            "--no-cache-dir", "--no-js-runtimes", "--flat-playlist", "--playlist-end", "101",
            "--dump-single-json", "--", url,
        )
        val raw = run("libpython.so", args, 2 * 1024 * 1024, 55000)
        val entries = JSONObject(raw).getJSONArray("entries")
        require(entries.length() in 1..100) { context.getString(R.string.playlist_limit) }
        val items = (0 until entries.length()).map {
            val row = entries.getJSONObject(it)
            val id = row.getString("id")
            require(id.matches(Regex("[A-Za-z0-9_-]{11}")))
            Source("https://www.youtube.com/watch?v=$id", Rules.title(row.optString("title", id)),
                null, emptyList(), false)
        }.distinctBy { it.url }
        return Resolution(SourceDetails(items), raw.toByteArray(Charsets.UTF_8).size, 600_000)
    }

    private fun formats(data: JSONObject): List<StreamFormat> {
        val rows = data.getJSONArray("formats")
        return (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val link = row.optString("url")
            if (
                row.optBoolean("has_drm") ||
                    row.optString("protocol") != "https" ||
                    !link.startsWith("https://")
            )
                return@mapNotNull null
            StreamFormat(
                row.getString("format_id"),
                link,
                row.optString("ext"),
                row.optInt("height"),
                row.optString("vcodec", "none"),
                row.optString("acodec", "none"),
                row.optDouble("tbr", 0.0),
                row.optLong("filesize", row.optLong("filesize_approx", -1)).takeIf { it > 0 },
                row.optInt("width").takeIf { it > 0 },
                Regex("""(?:^|\s)(\d{3,4})p(?:\d+)?(?:$|\s)""").find(row.optString("format_note"))
                    ?.groupValues?.get(1)?.toIntOrNull(),
                row.optInt("rotation", -1).takeIf { it in setOf(0, 90, 180, 270) },
            )
        }
    }

    private fun parse(url: String, data: JSONObject, rows: List<StreamFormat>): Source {
        return Source(
            url,
            Rules.title(data.getString("title")),
            data
                .optDouble("duration", -1.0)
                .takeIf { it.isFinite() && it > 0 }
                ?.let { (it * 1000).toLong() },
            StreamFormat.choices(rows),
            rows.any { it.hasAudio },
            data.optString("thumbnail").takeIf { it.startsWith("https://") },
            audioSelection = StreamFormat.audio(rows, preferAac = false)?.let { TrackSelection(audioKey = it.key) },
        )
    }

    suspend fun streams(url: String, height: Int?, silentVideo: Boolean = false): List<String> =
        transferTracks(url, height, silentVideo).map { it.url }

    internal suspend fun transferTracks(url: String, height: Int?, silentVideo: Boolean,
        selection: TrackSelection? = null): List<TransferTrack> {
        fun StreamFormat.track() = TransferTrack(this.url, key)
        if (Rules.url(url).host.lowercase() !in Rules.youtubeHosts) return listOf(TransferTrack(url, "direct"))
        val rows = metadata(url).formats
        if (selection != null)
            return selection.resolve(rows)?.map { it.track() }
                ?: throw SourceUnavailable(R.string.format_changed, context)
        val audio = StreamFormat.audio(rows, preferAac = height != null)
        if (height == null)
            return listOf(requireNotNull(audio) { context.getString(R.string.no_audio_track) }.track())
        val choice =
            StreamFormat.choices(rows).firstOrNull { it.height == height }
                ?: throw SourceUnavailable(R.string.format_changed, context)
        val video = rows.first { it.id == choice.format }
        if (video.hasAudio || (silentVideo && audio == null)) return listOf(video.track())
        return listOf(
            video.track(),
            requireNotNull(audio) { context.getString(R.string.no_audio_track) }.track(),
        )
    }

    internal data class PreparedMedia(val file: File, val inspection: JSONObject? = null)

    /** Only job-owned inputs may become the publication source. Local library inputs use convert. */
    internal suspend fun prepareStaged(inputs: List<File>, output: File, mp3: Boolean,
        height: Int?, silentVideo: Boolean): PreparedMedia {
        require(inputs.isNotEmpty() && inputs.all {
            it.parentFile == output.parentFile && java.nio.file.Files.isRegularFile(
                it.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)
        })
        val inspection = if (inputs.size == 1) probe(inputs.single()) else null
        if (inspection != null && matchesDirectOutput(inspection, mp3, height, silentVideo))
            return PreparedMedia(inputs.single(), inspection)
        render(inputs, output, mp3, silentVideo, inspection)
        return PreparedMedia(output)
    }

    private fun matchesDirectOutput(info: JSONObject, mp3: Boolean, height: Int?, silentVideo: Boolean): Boolean {
        val format = info.getJSONObject("format")
        val streams = info.getJSONArray("streams")
        val tracks = (0 until streams.length()).map { streams.getJSONObject(it) }
        val audio = tracks.filter { it.optString("codec_type") == "audio" }
        if (mp3) return format.optString("format_name") == "mp3" &&
            audio.singleOrNull()?.optString("codec_name") == "mp3" && tracks.all {
                it.optString("codec_type") == "audio" ||
                    it.optJSONObject("disposition")?.optInt("attached_pic") == 1
            }
        // libavformat shares a demuxer across MOV, MP4, M4A and 3GP. Check the actual brand too.
        val brand = format.optJSONObject("tags")?.optString("major_brand")
        if (brand !in setOf("isom", "iso2", "iso4", "iso5", "iso6", "mp41", "mp42", "avc1"))
            return false
        val video = tracks.singleOrNull { it.optString("codec_type") == "video" } ?: return false
        return "mp4" in format.optString("format_name").split(',') &&
            tracks.size == audio.size + 1 && video.optString("codec_name") == "h264" &&
            (height == null || video.optInt("height") == height) &&
            (audio.singleOrNull()?.optString("codec_name") == "aac" || (silentVideo && audio.isEmpty()))
    }

    suspend fun convert(
        inputs: List<File>,
        output: File,
        mp3: Boolean,
        silentVideo: Boolean = false,
    ) {
        render(inputs, output, mp3, silentVideo, null)
    }

    private suspend fun render(inputs: List<File>, output: File, mp3: Boolean,
        silentVideo: Boolean, inspection: JSONObject?) {
        val args = mutableListOf("-nostdin", "-v", "error", "-y")
        for (file in inputs) args +=
            listOf("-protocol_whitelist", "file,pipe", "-i", file.absolutePath)
        if (mp3)
            args += listOf("-map", "0:a:0", "-vn", "-c:a", "libmp3lame", "-q:a", "2", "-f", "mp3")
        else {
            val tracks = (inspection ?: probe(inputs.last())).getJSONArray("streams")
            val audioTrack =
                (0 until tracks.length())
                    .map { tracks.getJSONObject(it) }
                    .firstOrNull { it.optString("codec_type") == "audio" }
            args +=
                listOf(
                    "-map",
                    "0:v:0",
                    "-map",
                    if (inputs.size > 1) "1:a:0" else if (silentVideo) "0:a:0?" else "0:a:0",
                    "-c:v",
                    "copy",
                    "-c:a",
                    if (audioTrack?.optString("codec_name") == "aac") "copy" else "aac",
                    "-movflags",
                    "+faststart",
                    "-f",
                    "mp4",
                )
        }
        run("libffmpeg.so", args + output.path, 16384, 4 * 60 * 60 * 1000L)
    }

    suspend fun probe(file: File): JSONObject =
        JSONObject(
            run(
                "libffprobe.so",
                listOf(
                    "-protocol_whitelist",
                    "file,pipe",
                    "-v",
                    "error",
                    "-show_streams",
                    "-show_format",
                    "-of",
                    "json",
                    file.path,
                ),
                512 * 1024,
                30000,
            )
        )

    private fun displayRotation(stream: JSONObject): Int {
        val sideData = stream.optJSONArray("side_data_list")
        val matrix = (0 until (sideData?.length() ?: 0)).mapNotNull { i ->
            sideData?.optJSONObject(i)?.takeIf { it.has("rotation") }
        }.firstOrNull()
        // ffprobe reports display-matrix rotation counter-clockwise; Android reports clockwise.
        val clockwise = matrix?.let { -it.optInt("rotation") } ?: stream.optJSONObject("tags")?.optInt("rotate") ?: 0
        return Math.floorMod(clockwise, 360)
    }

    suspend fun verify(
        file: File,
        mp3: Boolean,
        height: Int?,
        expectedDurationMs: Long? = null,
        silentVideo: Boolean = false,
    ) {
        verifyPrepared(PreparedMedia(file), mp3, height, expectedDurationMs, silentVideo)
    }

    internal suspend fun verifyPrepared(media: PreparedMedia, mp3: Boolean, height: Int?,
        expectedDurationMs: Long?, silentVideo: Boolean, selection: TrackSelection? = null) {
        val file = media.file
        val result = media.inspection ?: probe(file)
        val format = result.getJSONObject("format")
        val tracks =
            result.getJSONArray("streams").let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }
            }
        val durationMs = format.optDouble("duration", 0.0) * 1000
        require(durationMs.isFinite() && durationMs > 0 && file.length() > 0)
        if (expectedDurationMs != null && expectedDurationMs > 0) {
            require(
                kotlin.math.abs(durationMs - expectedDurationMs) <=
                    maxOf(1000.0, expectedDurationMs * .02)
            ) {
                context.getString(R.string.verify_failed)
            }
        }
        require(
            if (mp3)
                format.getString("format_name") == "mp3" &&
                    tracks.any { it.optString("codec_name") == "mp3" }
            else
                "mp4" in format.getString("format_name").split(',') &&
                    (silentVideo || tracks.any { it.optString("codec_type") == "audio" }) &&
                    tracks.any {
                        it.optString("codec_type") == "video" &&
                            (height == null || it.optInt("height") == height) &&
                            (selection?.codedWidth == null || it.optInt("width") == selection.codedWidth) &&
                            (selection?.rotation == null || displayRotation(it) == selection.rotation)
                    }
        ) {
            context.getString(R.string.verify_failed)
        }
        run(
            "libffmpeg.so",
            listOf(
                "-nostdin",
                "-v",
                "error",
                "-xerror",
                "-protocol_whitelist",
                "file,pipe",
                "-i",
                file.path,
                "-t",
                "1",
                "-f",
                "null",
                "-",
            ),
            4096,
            20000,
        )
    }
}

/** Classify extractor failures without exposing signed URLs or triggering access-control retries. */
internal fun extractorFailureResource(diagnostic: String): Int {
    val reason = diagnostic.lowercase(java.util.Locale.ROOT)
    return when {
        "http error 429" in reason || "too many requests" in reason -> R.string.source_rate_limited
        listOf("sign in", "private video", "members-only", "http error 401",
            "http error 403", "http error 451", "not available in your country",
            "age-restricted", "login required").any { it in reason } -> R.string.source_restricted
        listOf("video unavailable", "has been removed", "http error 404",
            "http error 410").any { it in reason } -> R.string.source_missing
        "timed out" in reason || "timeout" in reason -> R.string.timeout
        "format" in reason && "not available" in reason -> R.string.no_formats
        else -> R.string.formats_failed
    }
}
