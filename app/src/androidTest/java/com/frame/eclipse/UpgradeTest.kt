package com.frame.eclipse

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.frame.eclipse.data.Preferences
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** The device gate invokes these methods on opposite sides of an actual adb install -r. */
@RunWith(AndroidJUnit4::class)
class UpgradeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as FrameApp
    private val id = "ccddeeff-9876-4567-8901-123456789abc"
    private val title = "Проверка обновления"

    private fun version() = app.packageManager.getPackageInfo(app.packageName, 0).versionCode

    @Test
    fun preparePreviousInstall() = runBlocking {
        val expected = InstrumentationRegistry.getArguments().getString("expectedPreviousVersion")?.toInt() ?: 2
        assertEquals(expected, version())
        val temp = File(app.media.staging(id), "original.mp4")
        instrumentation.context.assets.open("owned.mp4").use { input ->
            temp.outputStream().use { input.copyTo(it) }
        }
        app.media.publish(id, title, temp)
        app.db.catalog().favorite(id)
        app.db.catalog().position(id, 750, 1234)
        app.prefs.set(Preferences.seek, 20)
    }

    @Test
    fun verifyUpdatedInstall() = runBlocking {
        val previous = InstrumentationRegistry.getArguments().getString("expectedPreviousVersion")?.toInt() ?: 2
        val updated = InstrumentationRegistry.getArguments().getString("expectedUpdatedVersion")?.toInt()
        assertTrue(version() > previous)
        if (updated != null) assertEquals(updated, version())
        app.startup.await()
        val item = requireNotNull(app.db.catalog().find(id))
        assertEquals(title, item.title)
        assertTrue(item.favorite)
        assertEquals(750L, item.position)
        assertEquals(1234L, item.played)
        assertEquals(20, app.prefs.values.first()[Preferences.seek])
        val expected = instrumentation.context.assets.open("owned.mp4").use { it.readBytes() }
        assertArrayEquals(expected, app.media.file(item).readBytes())
        app.media.delete(item)
        app.prefs.set(Preferences.seek, 10)
    }
}
