package com.frame.eclipse

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EngineTest {
    @Test
    fun verifiedDirectSaveKeepsExactStagedBytesAndRejectsWrongQuality() = runBlocking {
        val inst = InstrumentationRegistry.getInstrumentation()
        val app = inst.targetContext.applicationContext as FrameApp
        val dir = app.media.staging(java.util.UUID.randomUUID().toString())
        try {
            for ((asset, audio) in listOf("owned.mp4" to false, "tone.mp3" to true)) {
                val bytes = inst.context.assets.open(asset).use { it.readBytes() }
                // Deliberately extensionless, as received by the transfer queue.
                val track = File(dir, "source-0").apply { writeBytes(bytes) }
                val output = File(dir, if (audio) "result.mp3" else "result.mp4")
                val height = if (audio) null else 180
                val result = app.engine.prepareStaged(listOf(track), output, audio, height, false)
                assertEquals(track, result.file)
                assertFalse(output.exists())
                app.engine.verifyPrepared(result, audio, height, null, false)
                assertArrayEquals(bytes, result.file.readBytes())
                if (!audio) assertTrue(runCatching {
                    app.engine.verifyPrepared(result, false, 720, null, false)
                }.isFailure)
            }
        } finally {
            dir.deleteRecursively()
        }
        Unit
    }

    @Test
    fun packagedRuntimeRemuxesVideoAndEncodesAudio() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as FrameApp
        val dir = File(app.cacheDir, "fixture").apply { mkdirs() }
        try {
            val input = File(dir, "owned.mp4")
            instrumentation.context.assets.open("owned.mp4").use { source ->
                input.outputStream().use { source.copyTo(it) }
            }
            assertEquals(BuildConfig.DOWNLOADER_VERSION, app.engine.downloaderVersion())
            android.util.Log.i("FrameEngineTest", app.engine.versions())
            for (audio in listOf(false, true)) {
                val out = File(dir, if (audio) "out.mp3" else "out.mp4")
                app.engine.convert(listOf(input), out, audio)
                app.engine.verify(out, audio, if (audio) null else 180, expectedDurationMs = 2000)
                assertTrue(
                    runCatching { app.engine.verify(out, audio, null, expectedDurationMs = 8000) }
                        .isFailure
                )
                val probe = app.engine.probe(out)
                android.util.Log.i("FrameEngineTest", probe.toString())
                assertEquals(2.0, probe.getJSONObject("format").getDouble("duration"), 0.2)
            }
            val broken = File(dir, "broken").apply { writeText("FRAME") }
            assertTrue(runCatching { app.engine.verify(broken, true, null) }.isFailure)
        } finally {
            dir.deleteRecursively()
        }
        Unit
    }
}
