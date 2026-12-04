package com.frame.eclipse.acquisition

import android.content.Context
import com.frame.eclipse.domain.Rules
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

class Engine(private val context: Context) {
    val http = HttpMedia()
    private val root get() = File(context.noBackupFilesDir, "youtubedl-android")
    private val bin get() = File(context.applicationInfo.nativeLibraryDir)
    @Synchronized private fun initialize() {
        YoutubeDL.init(context)
    }
    private suspend fun run(binary: String, args: List<String>, limit: Int, timeout: Long): String = withContext(Dispatchers.IO) {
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
        builder.redirectError(File("/dev/null"))
        val process = builder.start()
        process.outputStream.close()
        val output = ByteArrayOutputStream()
        try {
            withTimeout(timeout) {
                while (process.isAlive || process.inputStream.available() > 0) {
                    ensureActive()
                    val available = process.inputStream.available()
                    if (available > 0) {
                        check(output.size() < limit) { "Ответ источника слишком большой" }
                        val bytes = ByteArray(minOf(available, 8192, limit - output.size()))
                        val n = process.inputStream.read(bytes)
                        if (n > 0) output.write(bytes, 0, n)
                    } else delay(20)
                }
                val exit = process.waitFor()
                check(exit == 0) { "Источник или формат недоступен ($binary, код $exit)" }
            }
            output.toString("UTF-8").trim()
        } finally {
            if (process.isAlive) process.destroyForcibly()
            process.inputStream.close()
        }
    }
    private fun script() = File(root, "yt-dlp/yt-dlp").absolutePath
    suspend fun versions(): String = listOf(
        run("libpython.so", listOf("--version"), 2048, 10000),
        run("libpython.so", listOf(script(), "--version"), 2048, 15000),
        run("libqjs.so", listOf("--dump", "-e", "print(6 * 7)"), 16384, 10000).let { report ->
            check(report.lineSequence().any { it.trim() == "42" }) { "QuickJS не выполнил проверку" }
            report.lineSequence().firstOrNull { it.contains("QuickJS memory usage") } ?: "QuickJS · 6 × 7 = 42"
        },
        run("libffmpeg.so", listOf("-version"), 16384, 10000),
        run("libffprobe.so", listOf("-version"), 16384, 10000)
    ).joinToString("\n")
    private suspend fun metadata(url: String): JSONObject {
        require(Rules.url(url).host.lowercase() in Rules.youtubeHosts)
        val args = listOf(script(), "--ignore-config", "--no-cache-dir", "--no-js-runtimes",
            "--no-playlist", "--no-warnings", "--socket-timeout", "12", "--retries", "0",
            "--dump-single-json", "--", url)
        return JSONObject(run("libpython.so", args, 4 * 1024 * 1024, 55000))
    }
    suspend fun inspect(url: String): List<Source> = withContext(Dispatchers.IO) {
        val uri = Rules.url(url)
        if (uri.host.lowercase() !in Rules.youtubeHosts) return@withContext listOf(http.inspect(url))
        if (uri.path == "/playlist") {
            val data = JSONObject(run("libpython.so", listOf(script(), "--ignore-config", "--no-cache-dir",
                "--no-js-runtimes", "--flat-playlist", "--playlist-end", "101", "--dump-single-json", "--", url), 2*1024*1024, 55000))
            val entries = data.getJSONArray("entries")
            require(entries.length() in 1..100) { "Поддерживается до 100 элементов за раз" }
            return@withContext (0 until entries.length()).map {
                val row = entries.getJSONObject(it)
                val id = row.getString("id")
                require(id.matches(Regex("[A-Za-z0-9_-]{11}")))
                Source("https://www.youtube.com/watch?v=$id", row.optString("title", id), null, emptyList(), false)
            }.distinctBy { it.url }
        }
        listOf(parse(url, metadata(url)))
    }
    private fun formats(data: JSONObject): List<JSONObject> {
        val rows = data.getJSONArray("formats")
        return (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }.filter {
            !it.optBoolean("has_drm", false) && it.optString("protocol") == "https" && it.has("url")
        }
    }
    private fun parse(url: String, data: JSONObject): Source {
        val formats = formats(data)
        val audio = formats.any { it.optString("acodec", "none") != "none" }
        val choices = formats.filter { it.optInt("height") in 144..2160 && it.optString("ext") == "mp4" }
            .groupBy { it.getInt("height") }.map { (height, rows) ->
                val row = rows.lastOrNull { it.optString("acodec") != "none" } ?: rows.last()
                Choice(height, row.getString("format_id"), row.optLong("filesize", -1).takeIf { it > 0 && row.optString("acodec") != "none" })
            }.sortedByDescending { it.height }
        return Source(url, Rules.title(data.getString("title")), data.optLong("duration", -1).takeIf { it > 0 }?.times(1000),
            choices, audio, data.optString("thumbnail").takeIf { it.startsWith("https://") })
    }
    suspend fun streams(url: String, height: Int?): List<String> {
        if (Rules.url(url).host.lowercase() !in Rules.youtubeHosts) return listOf(url)
        val data = metadata(url)
        val rows = formats(data)
        val audio = rows.lastOrNull { it.optString("vcodec") == "none" && it.optString("acodec") != "none" }
        if (height == null) return listOf((audio ?: rows.last { it.optString("acodec") != "none" }).getString("url"))
        val choice = parse(url, data).choices.firstOrNull { it.height == height } ?: error("Выбранное качество больше недоступно")
        val video = rows.first { it.getString("format_id") == choice.format }
        return if (video.optString("acodec") != "none") listOf(video.getString("url"))
               else listOf(video.getString("url"), requireNotNull(audio) { "Нет доступной аудиодорожки" }.getString("url"))
    }
    suspend fun convert(inputs: List<File>, output: File, mp3: Boolean) {
        val args = mutableListOf("-nostdin", "-v", "error", "-y")
        for (file in inputs) args += listOf("-protocol_whitelist", "file,pipe", "-i", file.absolutePath)
        if (mp3) args += listOf("-map", "0:a:0", "-vn", "-c:a", "libmp3lame", "-q:a", "2", "-f", "mp3")
        else args += listOf("-map", "0:v:0", "-map", if (inputs.size > 1) "1:a:0" else "0:a:0", "-c:v", "copy",
            "-c:a", "aac", "-movflags", "+faststart", "-f", "mp4")
        run("libffmpeg.so", args + output.path, 16384, 4 * 60 * 60 * 1000L)
    }
    suspend fun probe(file: File): JSONObject = JSONObject(run("libffprobe.so", listOf("-protocol_whitelist", "file,pipe",
        "-v", "error", "-show_streams", "-show_format", "-of", "json", file.path), 512*1024, 30000))
    suspend fun verify(file: File, mp3: Boolean, height: Int?) {
        val result = probe(file)
        val format = result.getJSONObject("format")
        val tracks = result.getJSONArray("streams").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        require(format.optDouble("duration", 0.0) > 0 && file.length() > 0)
        require(if (mp3) format.getString("format_name") == "mp3" && tracks.any { it.optString("codec_name") == "mp3" }
                else "mp4" in format.getString("format_name").split(',') && tracks.any { it.optString("codec_type") == "audio" } &&
                     tracks.any { it.optString("codec_type") == "video" && (height == null || it.optInt("height") == height) }) { "Проверка результата не пройдена" }
        run("libffmpeg.so", listOf("-nostdin","-v","error","-xerror","-protocol_whitelist","file,pipe","-i",file.path,"-t","1","-f","null","-"), 4096, 20000)
    }
}
