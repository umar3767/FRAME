package com.frame.eclipse

import android.Manifest
import android.content.ComponentName
import android.os.Build
import android.os.SystemClock
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.frame.eclipse.playback.AudioService
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaybackLifecycleTest {
    @Test
    fun screenOffAudioRemainsPlayableForFiveMinutes() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as FrameApp
        val device = UiDevice.getInstance(instrumentation)
        val id = UUID.randomUUID().toString()
        val temp = File(app.media.staging(id), "tone")
        instrumentation.context.assets.open("tone.mp3").use { input ->
            temp.outputStream().use { input.copyTo(it) }
        }
        val track = app.media.publish(id, "Проверка фонового аудио", temp)
        if (Build.VERSION.SDK_INT >= 33)
            instrumentation.uiAutomation.grantRuntimePermission(
                app.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val future =
            withContext(Dispatchers.Main) {
                MediaController.Builder(
                        app,
                        SessionToken(app, ComponentName(app, AudioService::class.java)),
                    )
                    .buildAsync()
            }
        val controller = future.get(10, TimeUnit.SECONDS)
        val alreadyOffline =
            device.executeShellCommand("settings get global airplane_mode_on").trim() == "1"
        try {
            device.executeShellCommand("cmd connectivity airplane-mode enable")
            assertEquals(
                "1",
                device.executeShellCommand("settings get global airplane_mode_on").trim(),
            )
            withContext(Dispatchers.Main) {
                controller.setMediaItem(app.media.playbackItem(track))
                controller.prepare()
                controller.play()
            }
            withTimeout(10000) {
                while (
                    !withContext(Dispatchers.Main) {
                        controller.isPlaying && controller.currentPosition > 300
                    }
                ) delay(100)
            }
            device.pressHome()
            val start = withContext(Dispatchers.Main) { controller.currentPosition }
            device.sleep()
            SystemClock.sleep(301000)
            assertFalse(device.isScreenOn)
            val end =
                withContext(Dispatchers.Main) {
                    assertTrue(controller.isPlaying)
                    controller.currentPosition
                }
            assertTrue("elapsed audio: " + (end - start), end - start in 294000L..310000L)
            assertTrue(requireNotNull(app.db.catalog().find(id)).position > 290000)
            android.util.Log.i("FrameLifecycle", "locked audio advanced ${end-start} ms")
            val sessionManager =
                app.getSystemService(android.media.session.MediaSessionManager::class.java)
            instrumentation.uiAutomation.adoptShellPermissionIdentity(
                Manifest.permission.MEDIA_CONTENT_CONTROL
            )
            try {
                val systemController =
                    sessionManager.getActiveSessions(null).single {
                        it.packageName == app.packageName
                    }
                assertEquals(
                    android.media.session.PlaybackState.STATE_PLAYING,
                    systemController.playbackState?.state,
                )
                systemController.transportControls.pause()
                withTimeout(5000) {
                    while (withContext(Dispatchers.Main) { controller.isPlaying }) delay(100)
                }
                fun dispatchKey(code: Int) {
                    for (action in
                        listOf(
                            android.view.KeyEvent.ACTION_DOWN,
                            android.view.KeyEvent.ACTION_UP,
                        )) {
                        assertTrue(
                            systemController.dispatchMediaButtonEvent(
                                android.view.KeyEvent(action, code)
                            )
                        )
                    }
                }
                dispatchKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY)
                withTimeout(5000) {
                    while (!withContext(Dispatchers.Main) { controller.isPlaying }) delay(100)
                }
                dispatchKey(android.view.KeyEvent.KEYCODE_MEDIA_PAUSE)
            } finally {
                instrumentation.uiAutomation.dropShellPermissionIdentity()
            }
            withTimeout(5000) {
                while (withContext(Dispatchers.Main) { controller.isPlaying }) delay(100)
            }
        } finally {
            if (!alreadyOffline)
                device.executeShellCommand("cmd connectivity airplane-mode disable")
            device.wakeUp()
            device.executeShellCommand("wm dismiss-keyguard")
            withContext(Dispatchers.Main) {
                controller.stop()
                controller.clearMediaItems()
                MediaController.releaseFuture(future)
            }
            scenario.close()
            app.media.delete(track)
        }
    }
}
