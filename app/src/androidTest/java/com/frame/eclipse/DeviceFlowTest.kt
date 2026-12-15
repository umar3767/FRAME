package com.frame.eclipse

import android.Manifest
import android.graphics.Bitmap
import android.view.ViewGroup
import android.view.MotionEvent
import androidx.activity.compose.setContent
import androidx.core.view.descendants
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import com.frame.eclipse.acquisition.Choice
import com.frame.eclipse.acquisition.Source
import com.frame.eclipse.data.*
import com.frame.eclipse.ui.Eclipse
import com.frame.eclipse.ui.FormatSheet
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceFlowTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as FrameApp
    private val device = UiDevice.getInstance(instrumentation)

    private var previousIdle = 0L

    @org.junit.Before
    fun observeTransientControls() {
        val config = Configurator.getInstance()
        previousIdle = config.waitForIdleTimeout
        config.waitForIdleTimeout = 200L
        // Normalize only the starting state of the disposable test device.
        // Explicit screen-off/background assertions inside tests are unchanged.
        device.wakeUp()
        device.executeShellCommand("wm dismiss-keyguard")
        val power = app.getSystemService(android.os.PowerManager::class.java)
        val keyguard = app.getSystemService(android.app.KeyguardManager::class.java)
        runBlocking {
            withTimeout(10000) {
                while (!power.isInteractive || keyguard.isKeyguardLocked) delay(100)
            }
        }
    }

    @org.junit.After
    fun restoreUiTimeout() {
        Configurator.getInstance().waitForIdleTimeout = previousIdle
    }

    private fun find(selector: BySelector, exactPlayerDescription: String? = null): UiObject2 {
        if (exactPlayerDescription == null) {
            device.wait(Until.findObject(selector), 12000)?.let { return it }
        } else {
            // The rotation test logged the exact Play description in a fresh
            // accessibility enumeration after Until.findObject had timed out.
            // Poll the real, visible, enabled node from the current app window;
            // never substitute a coordinate tap or accept a different label.
            val deadline = android.os.SystemClock.elapsedRealtime() + 12000
            val allDescriptions =
                By.pkg(app.packageName).desc(java.util.regex.Pattern.compile(".+"))
            while (android.os.SystemClock.elapsedRealtime() < deadline) {
                try {
                    val direct = device.findObject(selector)
                    if (direct != null && direct.contentDescription == exactPlayerDescription &&
                        direct.isEnabled && !direct.visibleBounds.isEmpty
                    ) return direct
                    val matches = device.findObjects(allDescriptions).filter {
                        it.contentDescription == exactPlayerDescription &&
                            it.isEnabled && !it.visibleBounds.isEmpty
                    }
                    if (matches.size == 1) {
                        android.util.Log.i("FrameLifecycle", "Resolved exact player control from fresh accessibility enumeration: $exactPlayerDescription")
                        return matches.single()
                    }
                } catch (_: StaleObjectException) {
                    // An accessibility node may become obsolete during a Compose update.
                    // Re-query without restarting the original bounded deadline.
                }
                android.os.SystemClock.sleep(100)
            }
        }
        // Evidence is restricted to this instrumented test environment and fixture media.
        val descriptions = runCatching {
            device.findObjects(By.desc(java.util.regex.Pattern.compile(".+")))
                .mapNotNull { it.contentDescription }.distinct().joinToString().take(1500)
        }.getOrDefault("Accessibility diagnostics unavailable")
        val state = runCatching {
            val power = app.getSystemService(android.os.PowerManager::class.java)
            val keyguard = app.getSystemService(android.app.KeyguardManager::class.java)
            val active = instrumentation.uiAutomation.rootInActiveWindow
            val focus = device.executeShellCommand("dumpsys window")
                .lineSequence()
                .filter { it.contains("mCurrentFocus") || it.contains("mFocusedApp") }
                .joinToString(" ").take(600)
            "interactive=${power.isInteractive}, locked=${keyguard.isKeyguardLocked}, " +
                "foreground=${device.currentPackageName}, root=${active?.packageName}, " +
                "rootClass=${active?.className}, children=${active?.childCount}, $focus"
        }.getOrDefault("Window diagnostics unavailable")
        runCatching { capture("missing-control-${System.nanoTime()}") }
        android.util.Log.i("FrameLifecycle", "Visible control labels: $descriptions; $state")
        error("Control unavailable: $selector; visible controls: $descriptions; $state")
    }

    private fun press(label: String) = find(By.desc(label)).click()

    private fun playerControl(description: String): UiObject2 =
        find(By.pkg(app.packageName).desc(description), description)

    private fun scrollToAction(description: String) {
        val selector = By.desc(description)
        // First let asynchronous MediaSession/Compose navigation expose the actual control.
        device.wait(Until.findObject(selector), 2500)?.let {
            it.click()
            return
        }
        // A scroll container is optional when the entire screen fits in the viewport.
        // Wait for it instead of querying a stale tree during the player transition.
        if (device.wait(Until.hasObject(By.scrollable(true)), 5000) == true &&
            !device.hasObject(selector)
        ) {
            try {
                UiScrollable(UiSelector().scrollable(true))
                    .scrollIntoView(UiSelector().description(description))
            } catch (_: UiObjectNotFoundException) {
                // Layout may have changed after the lookup; still require the real action below.
            }
        }
        press(description)
    }

    private fun label(text: String) = find(By.textContains(text))

    private fun capture(name: String) {
        device.waitForIdle()
        val dir = File(app.getExternalFilesDir(null), "qa").apply { mkdirs() }
        val shot = instrumentation.uiAutomation.takeScreenshot()
        File(dir, "$name.png").outputStream().use {
            check(shot.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        shot.recycle()
        device.executeShellCommand("mkdir -p /sdcard/Download/frame-qa")
        device.executeShellCommand("cp ${dir.path}/$name.png /sdcard/Download/frame-qa/$name.png")
    }

    private suspend fun importFixture(asset: String, title: String): Media {
        val id = UUID.randomUUID().toString()
        val tmp = File(app.media.staging(id), "source")
        instrumentation.context.assets.open(asset).use { input ->
            tmp.outputStream().use { input.copyTo(it) }
        }
        return app.media.publish(id, title, tmp)
    }

    @Test
    fun savedThemeAppliesBeforeFirstDrawAndSurvivesRecreation(): Unit = runBlocking {
        val theme = Preferences.theme
        val previous = app.prefs.values.first()[theme] ?: "system"
        val night = android.content.res.Configuration.UI_MODE_NIGHT_YES
        val mask = android.content.res.Configuration.UI_MODE_NIGHT_MASK
        val chooseLight = (app.resources.configuration.uiMode and mask) == night
        val chosen = if (chooseLight) "light" else "dark"
        val firstDraw = CompletableDeferred<Boolean>()
        val observer = object : android.app.Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: android.app.Activity, state: android.os.Bundle?) {
                if (activity !is MainActivity) return
                val window = activity.window
                val view = window.decorView
                view.viewTreeObserver.addOnDrawListener(object : android.view.ViewTreeObserver.OnDrawListener {
                    override fun onDraw() {
                        val bars = androidx.core.view.WindowCompat.getInsetsController(window, view)
                        firstDraw.complete(bars.isAppearanceLightStatusBars)
                        view.post { if (view.viewTreeObserver.isAlive) view.viewTreeObserver.removeOnDrawListener(this) }
                    }
                })
            }
            override fun onActivityStarted(activity: android.app.Activity) = Unit
            override fun onActivityResumed(activity: android.app.Activity) = Unit
            override fun onActivityPaused(activity: android.app.Activity) = Unit
            override fun onActivityStopped(activity: android.app.Activity) = Unit
            override fun onActivitySaveInstanceState(activity: android.app.Activity, state: android.os.Bundle) = Unit
            override fun onActivityDestroyed(activity: android.app.Activity) = Unit
        }
        try {
            app.prefs.set(theme, chosen)
            withTimeout(5000) { app.settings.first { it?.get(theme) == chosen } }
            app.registerActivityLifecycleCallbacks(observer)
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                assertEquals(chooseLight, withTimeout(10000) { firstDraw.await() })
                find(By.desc(app.getString(R.string.settings)))
                scenario.recreate()
                find(By.desc(app.getString(R.string.settings)))
                scenario.onActivity { activity ->
                    val bars = androidx.core.view.WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                    assertEquals(chooseLight, bars.isAppearanceLightStatusBars)
                }
                capture("saved-theme-home")
                scenario.onActivity { activity ->
                    activity.setContent { Eclipse(!chooseLight) { com.frame.eclipse.ui.LaunchBrand() } }
                }
                label("FRAME")
                capture("launch-brand")
            }
        } finally {
            app.unregisterActivityLifecycleCallbacks(observer)
            app.prefs.set(theme, previous)
            withTimeout(5000) { app.settings.first { it?.get(theme) == previous } }
        }
    }

    @Test
    fun cacheClearRequiresConfirmationAndPreservesMedia(): Unit = runBlocking {
        val audio = importFixture("tone.mp3", "Проверка очистки кеша")
        val mediaFile = app.media.file(audio)
        val originalBytes = mediaFile.readBytes()
        val art = File(app.cacheDir, "art").apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        val cached = File(art, "$id.jpg").apply { writeText("owned cache") }
        val foreign = File(art, "$id.txt").apply { writeText("keep") }
        val notices = java.util.concurrent.CopyOnWriteArrayList<String>()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            scenario.onActivity { activity ->
                activity.setContent {
                    Eclipse(true) {
                        com.frame.eclipse.ui.PreferencesScreen(app, listOf(audio), {}, { notices.add(it) })
                    }
                }
            }
            find(By.text(app.getString(R.string.sand_storage))).click()
            val clear = app.getString(R.string.clear_cache)
            val confirm = app.getString(R.string.confirm_clear_cache)
            val clearSelector = By.text(clear)
            if (device.wait(Until.findObject(clearSelector), 2000) == null) {
                UiScrollable(UiSelector().scrollable(true)).scrollIntoView(UiSelector().text(clear))
            }
            find(clearSelector).click()
            find(By.text(confirm))
            assertTrue(cached.exists())
            assertTrue(notices.isEmpty())
            capture("settings-cache-confirm")
            find(By.text(app.getString(R.string.cancel))).click()
            assertTrue(device.wait(Until.gone(By.text(confirm)), 12000))
            assertTrue(cached.exists())
            assertTrue(notices.isEmpty())
            find(clearSelector).click()
            find(By.text(confirm)).click()
            withTimeout(12000) {
                while (notices.isEmpty()) delay(100)
            }
            assertTrue(notices.single().startsWith(app.getString(R.string.cache_removed_bytes, "").trim()))
            assertFalse(cached.exists())
            assertEquals("keep", foreign.readText())
            assertArrayEquals(originalBytes, mediaFile.readBytes())
            assertTrue(app.media.available(audio))
        } finally {
            scenario.close()
            cached.delete()
            foreign.delete()
            app.media.delete(audio)
        }
    }

    @Test
    fun emptyHomePreservesInputAndOnlySubmitsAnExplicitValidLink() {
        val submissions = java.util.concurrent.CopyOnWriteArrayList<String>()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            scenario.onActivity { activity ->
                activity.setContent {
                    val input = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
                    Eclipse(true) {
                        com.frame.eclipse.ui.Home(emptyList(), input.value, { input.value = it },
                            { submissions.add(it) }, {}, {}, {}, {})
                    }
                }
            }
            val input = find(By.clazz("android.widget.EditText"))
            assertFalse(device.hasObject(By.text("Продолжить просмотр")))
            assertFalse(device.hasObject(By.text("Недавние")))
            input.text = "ошибка"
            label("Скачать").click()
            label("Введите одну полную ссылку HTTPS")
            assertEquals("ошибка", input.text)
            assertTrue(submissions.isEmpty())
            val url = "https://fixture.invalid/owned.mp4"
            input.text = url
            device.waitForIdle()
            assertTrue(submissions.isEmpty())
            label("Скачать").click()
            instrumentation.waitForIdleSync()
            assertEquals(listOf(url), submissions.toList())
            press("Очистить ссылку")
            assertTrue(find(By.clazz("android.widget.EditText")).text.isNullOrEmpty() ||
                device.hasObject(By.text(app.getString(R.string.paste_link))))
        } finally { scenario.close() }
    }

    @Test
    fun formatSheetUsesActualFixtureTracksAndSubmitsOnce(): Unit = runBlocking {
        val media = importFixture("owned.mp4", "Проверка формата")
        val records = java.util.concurrent.CopyOnWriteArrayList<Pair<String, Int?>>()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            val stream = app.engine.probe(app.media.file(media)).getJSONArray("streams")
            val tracks = (0 until stream.length()).map { stream.getJSONObject(it) }
            val height = tracks.single { it.getString("codec_type") == "video" }.getInt("height")
            val source =
                Source(
                    "https://fixture.invalid/owned.mp4",
                    media.title,
                    media.duration,
                    listOf(Choice(height, "owned", media.bytes)),
                    tracks.any { it.getString("codec_type") == "audio" },
                )
            scenario.onActivity { activity ->
                activity.setContent {
                    Eclipse(true) {
                        FormatSheet(app, source.url, {}, resolve = { listOf(source) }) {
                            chosen,
                            selected ->
                            records.add(chosen.single().title to selected)
                        }
                    }
                }
            }
            label(media.title)
            find(By.text("${height}p"))
            capture("format-mp4-fixture")
            find(By.text("Аудио (MP3)")).click()
            label("размер после обработки")
            assertFalse(device.hasObject(By.text("${height}p")))
            capture("format-mp3-fixture")
            val submit = find(By.desc("Подтвердить загрузку"))
            val center = submit.visibleCenter
            submit.click()
            instrumentation.waitForIdleSync()
            // Tap the same target again, including when a disabled control consumes the gesture.
            device.click(center.x, center.y)
            instrumentation.waitForIdleSync()
            assertEquals(listOf(media.title to null), records.toList())
        } finally {
            scenario.close()
            app.media.delete(media)
        }
    }

    @Test
    fun homeRechecksUnavailableAndRestoredContinuationWithoutDeletingHistory(): Unit = runBlocking {
        val dao = app.db.catalog()
        val older = importFixture("visual.mp4", "Доступная запись истории")
        val latest = importFixture("visual.mp4", "Временно недоступная запись")
        dao.position(older.id, 1000, 100)
        dao.position(latest.id, 1500, 200)
        val olderSaved = requireNotNull(dao.find(older.id))
        val latestSaved = requireNotNull(dao.find(latest.id))
        val latestFile = app.media.file(latest)
        val displaced = File(latestFile.parentFile, latestFile.name + ".qa-" + UUID.randomUUID())
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            scenario.onActivity { activity ->
                activity.setContent { Eclipse(false) {
                    com.frame.eclipse.ui.Home(listOf(latestSaved, olderSaved), "", {}, {},
                        {}, {}, {}, {})
                } }
            }
            label(app.getString(R.string.continue_watching))
            label(latest.title)
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            assertTrue(latestFile.renameTo(displaced))
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            assertTrue(device.wait(Until.gone(By.text(latest.title)), 12000))
            label(app.getString(R.string.continue_watching))
            label(older.title)
            assertEquals(latestSaved, dao.find(latest.id))
            assertEquals(olderSaved, dao.find(older.id))
            capture("home-missing-continuation")
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            assertTrue(displaced.renameTo(latestFile))
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            label(latest.title)
            assertEquals(latestSaved, dao.find(latest.id))
        } finally {
            if (displaced.exists()) check(displaced.renameTo(latestFile))
            try { scenario.close() } finally {
                app.media.delete(latest)
                app.media.delete(older)
            }
        }
    }

    @Test
    fun completedDownloadsOpenTheMediaAndRecheckMissingFilesOnResume(): Unit = runBlocking {
        val item = importFixture("visual.mp4", "Проверка завершённой загрузки")
        val dao = app.db.catalog()
        val job = JobRow(item.id, "media:source", item.title, "MP4", 180, null, 1, stage = Stage.COMPLETE)
        val played = java.util.concurrent.CopyOnWriteArrayList<String>()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            scenario.onActivity { activity ->
                activity.setContent { Eclipse(false) {
                    com.frame.eclipse.ui.Downloads(null, {}, listOf(job), listOf(item), emptyList(), {}, {},
                        { played.add(it) }, {}, {}, {})
                } }
            }
            label(app.getString(R.string.finished)).click()
            label("MP4 ·")
            label(item.title).click()
            instrumentation.waitForIdleSync()
            assertEquals(listOf(item.id), played.toList())
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            assertTrue(app.media.file(item).delete())
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            label(app.getString(R.string.file_deleted))
            assertEquals(item, dao.find(item.id))
            assertEquals(listOf(item.id), played.toList())
        } finally {
            scenario.close()
            app.media.delete(item)
        }
    }

    @Test
    fun notificationCancelOpensConfirmationAndIgnoresStaleAttempts(): Unit = runBlocking {
        app.startup.await()
        val dao = app.db.catalog()
        val id = UUID.randomUUID().toString()
        val job = JobRow(id, "media:missing", "Отмена из уведомления", "MP3", null, null,
            System.currentTimeMillis(), stage = Stage.FAILED, attempt = 2)
        val queue = com.frame.eclipse.acquisition.TransferQueue(app, TransferKind.ALL, {}, {})
        val manager = app.getSystemService(android.app.NotificationManager::class.java)
        val tag = "frame-test-$id"
        val notificationId = 901
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        manager.createNotificationChannel(android.app.NotificationChannel(
            "transfers", app.getString(R.string.downloads), android.app.NotificationManager.IMPORTANCE_LOW))
        // ActivityScenario's tracker stayed STARTED after the actual Activity
        // reported RESUMED in CI fbb1bb4. Own this one fixture Activity directly
        // and verify its identity, AndroidX lifecycle and real accessible UI.
        // CLEAR_TASK applies only to this isolated instrumented preview launch.
        val activity = instrumentation.startActivitySync(
            android.content.Intent(app, MainActivity::class.java).addFlags(
                android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
            )
        ) as MainActivity
        var originalTask = -1
        instrumentation.runOnMainSync { originalTask = activity.taskId }
        var failure: Throwable? = null
        try {
            dao.enqueue(listOf(job))
            val actionLabel = app.getString(R.string.cancel_transfer)
            fun action(row: JobRow) = queue.notification(row.title, row).actions.single {
                it.title.toString() == actionLabel
            }.actionIntent
            assertNotEquals(action(job.copy(attempt = 1)), action(job))

            // Publish the actual production-built notification in the disposable
            // emulator. System UI, rather than a synthetic PendingIntent.send(),
            // must dispatch each action. A unique text identifies this fixture.
            fun tapNotification(row: JobRow, phase: String) {
                val message = "FRAME ${id.take(8)} $phase"
                manager.notify(tag, notificationId, queue.notification(message, row))
                assertTrue("Notification shade did not open", device.openNotification())
                // The failure XML from 1dd7057 shows that the actual
                // expandableNotificationRow is eight nodes above the text.
                // Stop at the nearest row, never at the group summary or a
                // neighboring completion notification.
                // A child of an auto-group may be only a one-line preview.
                // Its own row has no expander until the enclosing group is
                // opened. The failure XML from 1a0828c shows this exact layout:
                // child row -> notification_children_container -> group row.
                fun fixtureRows(): List<UiObject2> {
                    val rows = mutableListOf<UiObject2>()
                    var current = device.findObject(By.text(message))
                    repeat(24) {
                        val node = current ?: return rows
                        val res = node.resourceName.orEmpty()
                        if (res.endsWith("/notification_stack_scroller")) return rows
                        if (res.endsWith("/expandableNotificationRow")) rows.add(node)
                        current = node.parent
                    }
                    return rows
                }
                fun collapsedExpander(row: UiObject2): UiObject2? =
                    row.findObjects(By.res("android", "expand_button")).singleOrNull {
                        it.contentDescription == "Expand" && it.isEnabled &&
                            it.isClickable && !it.visibleBounds.isEmpty
                    }
                fun groupExpander(group: UiObject2): UiObject2? {
                    // The group header is a sibling of the fixture child,
                    // not part of it. Do not click an expander belonging to
                    // another child or any other notification group.
                    val header = group.findObjects(By.res("android", "notification_header"))
                        .firstOrNull { candidate ->
                            var parent = candidate.parent
                            while (parent != null) {
                                if (parent.resourceName.orEmpty().endsWith("/expandableNotificationRow")) break
                                parent = parent.parent
                            }
                            parent == group
                        }
                    return header?.let(::collapsedExpander)
                }
                val actionText = java.util.regex.Pattern.compile(
                    java.util.regex.Pattern.quote(actionLabel),
                    java.util.regex.Pattern.CASE_INSENSITIVE or java.util.regex.Pattern.UNICODE_CASE
                )
                fun visibleAction(card: UiObject2): UiObject2? =
                    card.findObjects(By.text(actionText)).singleOrNull {
                        it.isEnabled && !it.visibleBounds.isEmpty
                    }
                assertNotNull("Fixture notification missing: $phase",
                    device.wait(Until.findObject(By.text(message)), 12000))
                var button: UiObject2? = null
                val deadline = android.os.SystemClock.elapsedRealtime() + 10000
                var lastExpansion = 0L
                var expansionAttempts = 0
                while (button == null && android.os.SystemClock.elapsedRealtime() < deadline) {
                    try {
                        val rows = fixtureRows()
                        val card = rows.firstOrNull()
                        if (card != null) {
                            button = visibleAction(card)
                            if (button != null) break
                            val now = android.os.SystemClock.elapsedRealtime()
                            // Expand the enclosing group first, then the child.
                            // Only an explicitly collapsed header can be tapped.
                            val expand = rows.drop(1).asReversed()
                                .firstNotNullOfOrNull(::groupExpander) ?: collapsedExpander(card)
                            if (expand != null && expansionAttempts < 4 && now - lastExpansion >= 1000) {
                                lastExpansion = now
                                expansionAttempts++
                                expand.click()
                            } else if (expand == null && now - lastExpansion >= 1000 &&
                                card.visibleBounds.bottom >= device.displayHeight * 3 / 4 &&
                                expansionAttempts < 4) {
                                // A revealed child can still be clipped below
                                // the viewport; scroll its own row and re-query.
                                lastExpansion = now
                                expansionAttempts++
                                card.swipe(Direction.UP, 0.6f)
                            }
                        }
                    } catch (_: StaleObjectException) {
                        // Group re-layout replaces nodes; reacquire by text.
                    }
                    if (button == null) android.os.SystemClock.sleep(150)
                }
                if (button == null) {
                    // Preserve the actual node tree for diagnosis instead of
                    // tapping an unverified coordinate or another notification.
                    runCatching {
                        val hierarchy = File(app.getExternalFilesDir(null), "notification-shade-$phase.xml")
                        device.dumpWindowHierarchy(hierarchy)
                        device.executeShellCommand("cp ${hierarchy.path} /sdcard/Download/frame-qa/${hierarchy.name}")
                    }
                }
                checkNotNull(button) { "Accessible cancel action missing: $phase ($actionLabel)" }.click()
            }
            suspend fun awaitDelivery(attempt: Int, phase: String) {
                var last = "no activity observation"
                val resumed = withTimeoutOrNull(10000) {
                    var complete = false
                    while (!complete) {
                        instrumentation.runOnMainSync {
                            val actual = activity.intent.data?.lastPathSegment
                            val lifecycle = activity.lifecycle.currentState
                            last = "attempt=$actual, lifecycle=$lifecycle, task=${activity.taskId}, focus=${activity.hasWindowFocus()}, finishing=${activity.isFinishing}"
                            complete = activity.taskId == originalTask &&
                                actual == attempt.toString() &&
                                activity.intent.action == MainActivity.CONFIRM_CANCEL &&
                                lifecycle == androidx.lifecycle.Lifecycle.State.RESUMED &&
                                !activity.isFinishing
                        }
                        if (!complete) delay(50)
                    }
                    true
                } == true
                assertTrue("$phase: attempt $attempt did not reach original RESUMED Activity within 10s; $last; foreground=${device.currentPackageName}", resumed)
                android.util.Log.i("FrameLifecycle", "$phase: $last")
            }
            tapNotification(job, "first")
            awaitDelivery(2, "first current action")
            label(app.getString(R.string.keep_download)).click()
            assertTrue(device.wait(Until.gone(By.text(app.getString(R.string.keep_download))), 8000))
            assertEquals(Stage.FAILED, dao.job(id)?.stage)
            tapNotification(job.copy(attempt = 1), "stale")
            awaitDelivery(1, "stale action")
            assertTrue("FRAME did not return to foreground",
                device.wait(Until.hasObject(By.pkg(app.packageName).depth(0)), 10000))
            assertFalse("Stale attempt opened confirmation",
                device.wait(Until.hasObject(By.text(app.getString(R.string.confirm_cancel_transfer))), 1500))
            assertEquals(Stage.FAILED, dao.job(id)?.stage)
            tapNotification(job, "second")
            awaitDelivery(2, "second current action")
            label(app.getString(R.string.confirm_cancel_transfer)).click()
            withTimeout(10000) { dao.jobs().first { rows -> rows.any { it.id == id && it.stage == Stage.CANCELLED } } }
        } catch (error: Throwable) {
            failure = error
            runCatching { capture("notification-cancel-failure") }.exceptionOrNull()?.let(error::addSuppressed)
            throw error
        } finally {
            var cleanupFailure: Throwable? = null
            suspend fun clean(block: suspend () -> Unit) {
                try { block() } catch (error: Throwable) {
                    val prior = cleanupFailure
                    if (prior == null) cleanupFailure = error else prior.addSuppressed(error)
                }
            }
            withContext(NonCancellable) {
                clean { manager.cancel(tag, notificationId) }
                clean { queue.close() }
                clean {
                    instrumentation.runOnMainSync { if (!activity.isFinishing) activity.finish() }
                    withTimeout(10000) {
                        var destroyed = false
                        while (!destroyed) {
                            instrumentation.runOnMainSync {
                                destroyed = activity.lifecycle.currentState == androidx.lifecycle.Lifecycle.State.DESTROYED
                            }
                            if (!destroyed) delay(50)
                        }
                    }
                }
                clean { app.db.openHelper.writableDatabase.execSQL("DELETE FROM jobs WHERE id=?", arrayOf(id)) }
            }
            cleanupFailure?.let { error ->
                val prior = failure
                if (prior != null) prior.addSuppressed(error) else throw error
            }
        }
    }

    @Test
    fun transferCancellationRequiresCurrentAttemptAndCancelledRowsOnlyAppearInHistory() {
        val job = JobRow("job", "media:source", "Проверка отмены", "MP3", null, null, 1)
        val current = androidx.compose.runtime.mutableStateOf(job)
        val cancelled = java.util.concurrent.CopyOnWriteArrayList<Int>()
        val removed = java.util.concurrent.CopyOnWriteArrayList<String>()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            scenario.onActivity { activity ->
                activity.setContent { Eclipse(false) {
                    com.frame.eclipse.ui.Downloads(null, {}, listOf(current.value), emptyList(), emptyList(), {},
                        { removed.add(it.id); current.value = it.copy(historyHidden = true) }, {},
                        { cancelled.add(it.attempt); current.value = it.copy(stage = Stage.CANCELLED) }, {}, {})
                } }
            }
            fun requestCancel() {
                press(app.getString(R.string.transfer_details))
                label(app.getString(R.string.cancel_download)).click()
                label(app.getString(R.string.keep_download))
            }
            requestCancel()
            label(app.getString(R.string.keep_download)).click()
            assertTrue(cancelled.isEmpty())
            label(app.getString(R.string.cancel_download)).click()
            scenario.onActivity { current.value = job.copy(attempt = 1) }
            assertTrue(device.wait(Until.gone(By.text(app.getString(R.string.keep_download))), 8000))
            assertTrue(cancelled.isEmpty())
            requestCancel()
            label(app.getString(R.string.confirm_cancel_transfer)).click()
            label(app.getString(R.string.no_active))
            assertEquals(listOf(1), cancelled.toList())
            label(app.getString(R.string.finished)).click()
            label(app.getString(R.string.no_finished))
            press(app.getString(R.string.download_menu))
            label(app.getString(R.string.download_history)).click()
            label(app.getString(R.string.cancelled))
            label(job.title).click()
            label(app.getString(R.string.remove_history_record)).click()
            label(app.getString(R.string.keep_history_record))
            find(By.text(app.getString(R.string.confirm_remove_record))).click()
            label(app.getString(R.string.no_download_history))
            assertEquals(listOf(job.id), removed.toList())
        } finally { scenario.close() }
    }

    @Test
    fun playlistDeduplicatesSelectionAndShowsPartialSizeBeforeConfirming(): Unit = runBlocking {
        val playlist = "https://fixture.invalid/list"
        val first = Source("https://fixture.invalid/one", "Первый ролик", 9000L,
            listOf(Choice(720, "one", 2_000_000)), false)
        val second = Source("https://fixture.invalid/two", "Второй ролик", 8000L,
            listOf(Choice(720, "two", null)), false)
        val requests = java.util.concurrent.CopyOnWriteArrayList<String>()
        val confirmations = java.util.concurrent.CopyOnWriteArrayList<Pair<List<String>, Int?>>()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            scenario.onActivity { activity ->
                activity.setContent { Eclipse(false) {
                    FormatSheet(app, playlist, {}, resolve = { link ->
                        requests.add(link)
                        when (link) {
                            playlist -> listOf(first, first, second)
                            first.url -> listOf(first)
                            second.url -> listOf(second)
                            else -> error("Unexpected fixture link")
                        }
                    }) { items, tier -> confirmations.add(items.map { it.url } to tier) }
                } }
            }
            label(first.title).click()
            label(second.title).click()
            label(app.getString(R.string.select_format)).click()
            label("файлов без оценки: 1")
            assertFalse(device.hasObject(By.text(app.getString(R.string.audio_mp3))))
            assertTrue(confirmations.isEmpty())
            find(By.desc(app.getString(R.string.confirm_download))).click()
            instrumentation.waitForIdleSync()
            assertEquals(listOf(playlist, first.url, second.url), requests.toList())
            assertEquals(listOf(listOf(first.url, second.url) to 720), confirmations.toList())
        } finally { scenario.close() }
    }

    @Test
    fun qualityRowsDoNotOverlapAndFooterConfirmsTheSelectedTier(): Unit = runBlocking {
        val choices = listOf(1080, 720, 480, 360, 240, 144).map { Choice(it, "test-$it", null) }
        val source = Source("https://fixture.invalid/grid.mp4", "Варианты качества", 9000L, choices, true)
        val selected = java.util.concurrent.CopyOnWriteArrayList<Int?>()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            scenario.onActivity { activity ->
                activity.setContent {
                    Eclipse(false) {
                        FormatSheet(app, source.url, {}, resolve = { listOf(source) }) { _, height -> selected.add(height) }
                    }
                }
            }
            val upper = label("1080p")
            val lower = label("144p")
            assertTrue("Quality rows overlap", lower.visibleBounds.top >= upper.visibleBounds.bottom)
            val footer = find(By.desc("Подтвердить загрузку"))
            assertTrue("Quality overlaps fixed action", lower.visibleBounds.bottom <= footer.visibleBounds.top)
            lower.click()
            footer.click()
            instrumentation.waitForIdleSync()
            assertEquals(listOf(144), selected.toList())
        } finally { scenario.close() }
    }

    @Test
    fun duplicateValidShareKeepsOnePreviewAndBackLeavesQueueUntouched(): Unit = runBlocking {
        val url = "https://frame-fixture.invalid/owned.mp4"
        val dao = app.db.catalog()
        val before = dao.jobs().first().map { it.id }
        fun send(delivery: Int) = android.content.Intent(app, MainActivity::class.java)
            .setAction(android.content.Intent.ACTION_SEND).setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_TEXT, url).putExtra("delivery", delivery)
        val scenario = ActivityScenario.launch<MainActivity>(send(1))
        try {
            val panel = By.desc(app.getString(R.string.close_panel))
            find(panel)
            suspend fun repeatShare(delivery: Int) {
                scenario.onActivity { it.startActivity(send(delivery)) }
                withTimeout(10000) {
                    while (true) {
                        var seen = false
                        scenario.onActivity { seen = it.intent.getIntExtra("delivery", 0) == delivery }
                        if (seen) break
                        delay(50)
                    }
                }
                instrumentation.waitForIdleSync()
                device.waitForIdle()
            }
            repeatShare(2)
            assertFalse(device.hasObject(By.text(app.getString(R.string.replace_link))))
            find(panel)
            assertTrue(device.pressBack())
            assertTrue("One Back must close the only preview", device.wait(Until.gone(panel), 10000))
            assertEquals(url, find(By.clazz("android.widget.EditText")).text)
            repeatShare(3)
            find(panel)
            scenario.recreate()
            find(panel)
            assertTrue(device.pressBack())
            assertTrue(device.wait(Until.gone(panel), 10000))
            assertEquals(before, dao.jobs().first().map { it.id })
        } finally { scenario.close() }
    }

    @Test
    fun failedDownloadRetriesThroughActiveTabAndOpensVerifiedResult(): Unit = runBlocking {
        app.startup.await()
        val dao = app.db.catalog()
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        val source = importFixture("owned.mp4", "Источник повтора")
        val id = UUID.randomUUID().toString()
        val title = "Повтор загрузки " + id.take(6)
        val failed = JobRow(id, "media:" + source.id, title, "MP3", null, null,
            System.currentTimeMillis(), stage = Stage.FAILED, attempt = 1)
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val connection = withContext(Dispatchers.Main) {
            androidx.media3.session.MediaController.Builder(app, androidx.media3.session.SessionToken(
                app, android.content.ComponentName(app, com.frame.eclipse.playback.AudioService::class.java)
            )).buildAsync()
        }
        try {
            val controller = connection.get(10, java.util.concurrent.TimeUnit.SECONDS)
            dao.enqueue(listOf(failed))
            press(app.getString(R.string.downloads))
            label(title)
            label(app.getString(R.string.failed))
            press(app.getString(R.string.restart))
            withTimeout(60000) {
                dao.jobs().first { rows -> rows.any { it.id == id && it.stage == Stage.COMPLETE } }
            }
            val item = requireNotNull(dao.find(id))
            assertTrue(app.media.file(item).length() > 0)
            assertEquals("audio/mpeg", item.mime)
            assertEquals(2, dao.job(id)?.attempt)
            label(app.getString(R.string.finished)).click()
            label(item.title).click()
            find(By.desc(app.getString(R.string.collapse_player)))
            label(item.title)
            assertEquals(id, withContext(Dispatchers.Main) { controller.currentMediaItem?.mediaId })
            assertTrue(app.media.file(source).isFile)
        } finally {
            withContext(Dispatchers.Main) {
                if (connection.isDone && !connection.isCancelled) connection.get().let { c ->
                    if (c.currentMediaItem?.mediaId == id) { c.stop(); c.clearMediaItems() }
                }
                androidx.media3.session.MediaController.releaseFuture(connection)
            }
            scenario.close()
            dao.find(id)?.let { app.media.delete(it) }
            app.media.delete(source)
            app.db.openHelper.writableDatabase.execSQL("DELETE FROM jobs WHERE id=?", arrayOf(id))
        }
    }

    @Test
    fun coldAndWarmShareRetainEditableInput() {
        fun send(value: String) =
            android.content
                .Intent(app, MainActivity::class.java)
                .setAction(android.content.Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(android.content.Intent.EXTRA_TEXT, value)
        val initial = "неверная ссылка"
        val incoming = "две ссылки через пробел"
        val scenario = ActivityScenario.launch<MainActivity>(send(initial))
        try {
            label("Введите одну полную ссылку HTTPS")
            assertEquals(initial, find(By.clazz("android.widget.EditText")).text)
            fun offerReplacement() {
                scenario.onActivity { it.startActivity(send(incoming)) }
                label("Заменить текущую ссылку?")
            }
            offerReplacement()
            find(By.text("Отмена")).click()
            assertEquals(initial, find(By.clazz("android.widget.EditText")).text)
            offerReplacement()
            find(By.text("Заменить")).click()
            label("Введите одну полную ссылку HTTPS")
            assertEquals(incoming, find(By.clazz("android.widget.EditText")).text)
            scenario.recreate()
            assertEquals(incoming, find(By.clazz("android.widget.EditText")).text)
            assertFalse(device.hasObject(By.text("Заменить текущую ссылку?")))
        } finally {
            scenario.close()
        }
    }

    @Test
    fun measureTwentyTabTransitions() = runBlocking {
        val fixture = importFixture("visual.mp4", "Проверка переходов")
        app.db.catalog().position(fixture.id, 3500, System.currentTimeMillis())
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val dir = "/sdcard/Download/frame-qa"
        try {
            press("Медиатека")
            find(By.desc("Поиск"))
            device.executeShellCommand("mkdir -p $dir")
            repeat(10) { index ->
                device.executeShellCommand("dumpsys gfxinfo ${app.packageName} reset")
                press("Загрузки")
                label("Активные")
                device.waitForIdle()
                press("Медиатека")
                find(By.desc("Поиск"))
                device.waitForIdle()
                val stats =
                    device.executeShellCommand("dumpsys gfxinfo ${app.packageName} framestats")
                assertTrue("Missing HWUI frame samples", stats.contains("FrameCompleted"))
                val file = File(app.getExternalFilesDir(null), "frames-$index.txt")
                file.writeText(stats)
                device.executeShellCommand("cp ${file.path} $dir/${file.name}")
            }
            // The recording is a separate replay so encoders cannot skew the frame samples.
            val recording =
                instrumentation.uiAutomation.executeShellCommand(
                    "screenrecord --size 384x832 --bit-rate 1500000 --time-limit 8 $dir/navigation.mp4"
                )
            android.os.ParcelFileDescriptor.AutoCloseInputStream(recording).use { output ->
                repeat(2) {
                    press("Главная")
                    label("Продолжить просмотр")
                    press("Загрузки")
                    label("Активные")
                    press("Медиатека")
                    find(By.desc("Поиск"))
                }
                output.readBytes()
            }
            val fileSize =
                device.executeShellCommand("stat -c %s $dir/navigation.mp4").trim().toLong()
            assertTrue("Empty transition recording", fileSize > 1024)
        } finally {
            scenario.close()
            app.media.delete(fixture)
        }
    }

    @Test
    fun miniPositionTracksPausedSeekAndResumesWithoutPlaying(): Unit = runBlocking {
        val audio = importFixture("tone.mp3", "Позиция мини-плеера")
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val player = withContext(Dispatchers.Main) {
            androidx.media3.exoplayer.ExoPlayer.Builder(app).build().apply {
                setMediaItem(app.media.playbackItem(audio))
                prepare()
            }
        }
        val observed = java.util.concurrent.atomic.AtomicReference<androidx.compose.runtime.State<Long>>()
        try {
            scenario.onActivity { activity ->
                activity.setContent { Eclipse(true) {
                    val position = com.frame.eclipse.ui.rememberMiniPosition(player, audio.id)
                    androidx.compose.runtime.SideEffect { observed.set(position) }
                    com.frame.eclipse.ui.MiniAudio(audio, false, position, false,
                        {}, {}, {}, {}, {})
                } }
            }
            withTimeout(10000) {
                while (observed.get() == null ||
                    withContext(Dispatchers.Main) { player.playbackState != Player.STATE_READY }) delay(50)
            }
            suspend fun expectPosition(target: Long) {
                withTimeout(10000) {
                    while (withContext(Dispatchers.Main) {
                        kotlin.math.abs(observed.get().value - target) > 100
                    }) delay(50)
                }
                assertFalse(withContext(Dispatchers.Main) { player.playWhenReady })
            }
            withContext(Dispatchers.Main) { player.seekTo(1500) }
            expectPosition(1500)
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            withContext(Dispatchers.Main) { player.seekTo(3500) }
            delay(500)
            assertTrue(kotlin.math.abs(withContext(Dispatchers.Main) { observed.get().value } - 1500L) <= 100L)
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            expectPosition(3500)
            capture("mini-paused-seek")
        } finally {
            try { scenario.close() } finally {
                withContext(Dispatchers.Main) { player.release() }
                app.media.delete(audio)
            }
        }
    }

    @Test
    fun systemAudioPlayDuringVideoKeepsOnePlayerAndPreservesQueue(): Unit = runBlocking {
        val audio = importFixture("tone.mp3", "Очередь во время видео")
        val video = importFixture("visual.mp4", "Видео поверх аудио")
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val connection = withContext(Dispatchers.Main) {
            androidx.media3.session.MediaController.Builder(app, androidx.media3.session.SessionToken(
                app, android.content.ComponentName(app, com.frame.eclipse.playback.AudioService::class.java)
            )).buildAsync()
        }
        try {
            val controller = connection.get(10, java.util.concurrent.TimeUnit.SECONDS)
            press("Медиатека")
            label(audio.title).click()
            find(By.desc("Свернуть плеер"))
            withTimeout(10000) {
                while (!withContext(Dispatchers.Main) { controller.isPlaying && controller.currentPosition > 300 }) delay(50)
            }
            scrollToAction("Свернуть плеер")
            label(video.title).click()
            find(By.desc("Блокировать"))
            lateinit var foreground: Player
            scenario.onActivity {
                foreground = requireNotNull((it.window.decorView as ViewGroup).descendants.filterIsInstance<PlayerView>().first().player)
            }
            withTimeout(10000) {
                while (!withContext(Dispatchers.Main) { foreground.isPlaying && !controller.playWhenReady }) delay(50)
            }
            withContext(Dispatchers.Main) {
                assertEquals(audio.id, controller.currentMediaItem?.mediaId)
            }
            val barrier = withContext(Dispatchers.Main) {
                controller.play()
                controller.sendCustomCommand(androidx.media3.session.SessionCommand(
                    com.frame.eclipse.playback.AudioService.SLEEP, android.os.Bundle.EMPTY), android.os.Bundle.EMPTY)
            }
            assertEquals(androidx.media3.session.SessionResult.RESULT_SUCCESS,
                barrier.get(5, java.util.concurrent.TimeUnit.SECONDS).resultCode)
            withTimeout(3000) {
                while (withContext(Dispatchers.Main) { controller.playWhenReady }) delay(50)
            }
            repeat(5) {
                delay(100)
                withContext(Dispatchers.Main) {
                    assertTrue(foreground.isPlaying)
                    assertFalse(controller.isPlaying)
                    assertEquals(audio.id, controller.currentMediaItem?.mediaId)
                }
            }
            device.pressBack()
            label(video.title)
            assertFalse(device.hasObject(By.desc("Открыть аудиоплеер")))
            assertFalse(withContext(Dispatchers.Main) { controller.playWhenReady })
        } finally {
            withContext(Dispatchers.Main) { androidx.media3.session.MediaController.releaseFuture(connection) }
            scenario.close()
            app.media.delete(audio)
            app.media.delete(video)
        }
    }

    @Test
    fun videoPausesAndRequiresExplicitResume(): Unit = runBlocking {
        val dao = app.db.catalog()
        val video = importFixture("visual.mp4", "Цвет и движение")
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            press("Медиатека")
            label("Цвет и движение").click()
            find(By.desc("Блокировать")).click()
            find(By.desc("Разблокировать")).click()
            capture("video")
            lateinit var player: Player
            var task = -1
            scenario.onActivity { activity ->
                val root = activity.window.decorView as ViewGroup
                player =
                    requireNotNull(root.descendants.filterIsInstance<PlayerView>().first().player)
                task = activity.taskId
            }
            suspend fun waitForPlayback() =
                withTimeout(12000) {
                    while (!withContext(Dispatchers.Main) { player.isPlaying }) delay(50)
                }
            suspend fun checkPaused(reason: String): Long {
                // playWhenReady reports intent; the playback clock can finish settling
                // asynchronously. Require BOTH stopped flags and an exact stable
                // position for 250ms, all within the original one-second deadline.
                // Do not allow a position tolerance or restart the timeout on drift.
                val position = withTimeoutOrNull(1000) {
                    var last: Long? = null
                    var stableSince = 0L
                    var settled: Long? = null
                    while (settled == null) {
                        val (wants, playing, current) = withContext(Dispatchers.Main) {
                            Triple(player.playWhenReady, player.isPlaying, player.currentPosition)
                        }
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (wants || playing) {
                            last = null
                            stableSince = now
                        } else if (last != current) {
                            last = current
                            stableSince = now
                        } else if (now - stableSince >= 250) {
                            settled = current
                        }
                        if (settled == null) delay(25)
                    }
                    settled
                } ?: error("$reason: video did not become fully paused with a stable position within 1 second")
                // Check continuously rather than just at the end: a brief unintended
                // resume is a regression even if the player subsequently pauses.
                repeat(15) {
                    delay(100)
                    withContext(Dispatchers.Main) {
                        assertFalse("$reason: playback intent resumed", player.playWhenReady)
                        assertFalse("$reason: video is still playing", player.isPlaying)
                        assertEquals("$reason: position advanced while paused", position, player.currentPosition)
                    }
                }
                android.util.Log.i("FrameLifecycle", "$reason: video paused at ${position}ms")
                return position
            }
            waitForPlayback()
            device.sleep()
            // Input injection can return before Android actually changes its display state.
            // Require the real state transition, then keep the original one-second pause target.
            val power = app.getSystemService(android.os.PowerManager::class.java)
            withTimeout(5000) { while (power.isInteractive) delay(25) }
            val afterLock = checkPaused("screen off")
            device.wakeUp()
            device.executeShellCommand("wm dismiss-keyguard")
            val keyguard = app.getSystemService(android.app.KeyguardManager::class.java)
            withTimeout(5000) {
                while (!power.isInteractive || keyguard.isKeyguardLocked) delay(25)
            }
            playerControl("Воспроизвести")
            assertEquals(afterLock, checkPaused("after unlock"))
            playerControl("Воспроизвести").click()
            waitForPlayback()
            withTimeout(10000) {
                while (
                    withContext(Dispatchers.Main) { player.currentPosition } < afterLock + 1000
                ) delay(100)
            }
            assertTrue("Home input failed", device.pressHome())
            withTimeout(5000) { while (device.currentPackageName == app.packageName) delay(25) }
            val stopped = checkPaused("background")
            withTimeout(5000) {
                while (
                    kotlin.math.abs(requireNotNull(dao.find(video.id)).position - stopped) > 200
                ) delay(100)
            }
            val manager = app.getSystemService(android.app.ActivityManager::class.java)
            manager.appTasks.first { it.taskInfo.id == task }.moveToFront()
            playerControl("Воспроизвести")
            assertEquals(stopped, checkPaused("after returning to app"))
            // An activity can lose resumed state without receiving a screen-off broadcast.
            playerControl("Воспроизвести").click()
            waitForPlayback()
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
            val afterPause = checkPaused("activity onPause")
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            assertEquals(afterPause, checkPaused("activity onResume"))
        } catch (error: Throwable) {
            runCatching { capture("video-failure") }
            throw error
        } finally {
            device.wakeUp()
            device.executeShellCommand("wm dismiss-keyguard")
            scenario.close()
            app.media.delete(video)
        }
    }

    @Test
    fun pausedVideoRestoresSpeedOnReleaseCancelAndBackground(): Unit = runBlocking {
        val video = importFixture("visual.mp4", "Проверка отмены удержания")
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            press(app.getString(R.string.library))
            label(video.title).click()
            playerControl(app.getString(R.string.pause_playback)).click()
            playerControl(app.getString(R.string.play))
            lateinit var player: Player
            scenario.onActivity {
                val root = it.window.decorView as ViewGroup
                player = requireNotNull(root.descendants.filterIsInstance<PlayerView>().single().player)
                player.setPlaybackSpeed(1.25f)
            }
            withTimeout(10000) {
                while (!withContext(Dispatchers.Main) { player.playbackState == Player.STATE_READY }) delay(50)
            }
            val initial = withContext(Dispatchers.Main) { player.currentPosition }
            var downAt = 0L
            fun touch(action: Int, x: Float = .8f) {
                scenario.onActivity {
                    val root = it.window.decorView
                    val now = android.os.SystemClock.uptimeMillis()
                    if (action == MotionEvent.ACTION_DOWN) downAt = now
                    val event = MotionEvent.obtain(downAt, now, action, root.width * x, root.height * .42f, 0)
                    event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                    try {
                        it.dispatchTouchEvent(event)
                    } finally {
                        event.recycle()
                    }
                }
            }
            suspend fun expectSpeed(expected: Float) {
                withTimeout(3000) {
                    while (withContext(Dispatchers.Main) {
                        assertFalse(player.playWhenReady)
                        assertEquals(initial, player.currentPosition)
                        player.playbackParameters.speed != expected
                    }) delay(20)
                }
            }
            for (action in listOf(MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL)) {
                touch(MotionEvent.ACTION_DOWN)
                expectSpeed(2f)
                touch(action)
                expectSpeed(1.25f)
            }
            touch(MotionEvent.ACTION_DOWN, .2f)
            touch(MotionEvent.ACTION_MOVE, .75f)
            delay(500)
            capture("video-scrub")
            touch(MotionEvent.ACTION_CANCEL, .75f)
            expectSpeed(1.25f)
            touch(MotionEvent.ACTION_DOWN)
            expectSpeed(2f)
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
            expectSpeed(1.25f)
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            playerControl(app.getString(R.string.play))
            expectSpeed(1.25f)
        } finally {
            scenario.close()
            app.media.delete(video)
        }
    }

    @Test
    fun videoMenuPreservesPausedPositionAndAppliesZoomAndSpeed(): Unit = runBlocking {
        val item = importFixture("visual.mp4", "Параметры пробного ролика")
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            press(app.getString(R.string.library))
            label(item.title).click()
            playerControl(app.getString(R.string.pause_playback)).click()
            val play = playerControl(app.getString(R.string.play))
            val target = 60 * app.resources.displayMetrics.density
            assertTrue(play.visibleBounds.width() >= target && play.visibleBounds.height() >= target)
            fun view(activity: MainActivity) =
                (activity.window.decorView as ViewGroup).descendants.filterIsInstance<PlayerView>().single()
            var pausedAt = 0L
            scenario.onActivity { pausedAt = requireNotNull(view(it).player).currentPosition }
            fun choose(section: Int, option: String) {
                press(app.getString(R.string.video_options))
                label(app.getString(section)).click()
                find(By.text(option)).click()
                playerControl(app.getString(R.string.play))
            }
            choose(R.string.speed, "1.25×")
            choose(R.string.video_scale, "1.5×")
            scenario.onActivity {
                val output = view(it)
                val player = requireNotNull(output.player)
                assertEquals(1.5f, output.scaleX, .001f)
                assertEquals(output.scaleX, output.scaleY, .001f)
                assertEquals(1.25f, player.playbackParameters.speed, .001f)
                assertFalse(player.playWhenReady)
                assertEquals(pausedAt, player.currentPosition)
            }
            press(app.getString(R.string.zoom_reset))
            press(app.getString(R.string.video_options))
            label(app.getString(R.string.video_info)).click()
            label(item.mime)
            capture("video-details")
            device.pressBack()
            label(app.getString(R.string.video_scale))
            device.pressBack()
            playerControl(app.getString(R.string.play))
            scenario.onActivity { assertEquals(1f, view(it).scaleX, .001f) }
        } finally {
            scenario.close()
            app.media.delete(item)
        }
    }

    @Test
    fun videoSurvivesLandscapeAndRestoresPortrait(): Unit = runBlocking {
        val video = importFixture("visual.mp4", "Проверка поворота")
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            press("Медиатека")
            label(video.title).click()
            playerControl("Пауза").click()
            fun assertVideoPaused() {
                scenario.onActivity { activity ->
                    val root = activity.window.decorView as ViewGroup
                    val player = requireNotNull(root.descendants.filterIsInstance<PlayerView>().first().player)
                    assertFalse("Video playback intent remains active", player.playWhenReady)
                    assertFalse("Video is still playing", player.isPlaying)
                }
            }
            playerControl("Воспроизвести")
            assertVideoPaused()
            device.setOrientationLeft()
            withTimeout(10000) { while (device.displayWidth <= device.displayHeight) delay(100) }
            label(video.title)
            playerControl("Воспроизвести")
            assertVideoPaused()
            capture("video-landscape")
            device.setOrientationNatural()
            withTimeout(10000) { while (device.displayWidth >= device.displayHeight) delay(100) }
            label(video.title)
            assertVideoPaused()
            capture("video-portrait")
        } finally {
            device.setOrientationNatural()
            device.unfreezeRotation()
            scenario.close()
            app.media.delete(video)
        }
    }

    @Test
    fun approvedBrandReliefDecodesAtOriginalDimensions() {
        val encoded = app.resources.openRawResource(R.raw.sand_brand_relief)
            .bufferedReader().use { it.readText() }
        val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
        val bitmap = requireNotNull(android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        try {
            assertEquals(393, bitmap.width)
            assertEquals(230, bitmap.height)
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun homeAndLibraryAtFourWidthsWithLargeText(): Unit = runBlocking {
        val fixedWidthPx = 860
        val changeRaster = device.displayWidth != fixedWidthPx
        val previousSize =
            device
                .executeShellCommand("wm size")
                .lineSequence()
                .firstOrNull { it.startsWith("Override size: ") }
                ?.substringAfter(": ")
                ?.trim() ?: "reset"
        val previousDensity =
            device
                .executeShellCommand("wm density")
                .lineSequence()
                .firstOrNull { it.startsWith("Override density: ") }
                ?.substringAfter(": ")
                ?.trim() ?: "reset"
        val previousScale = device.executeShellCommand("settings get system font_scale").trim()
        val video = importFixture("visual.mp4", "Цвет и движение")
        app.db.catalog().position(video.id, 2500, System.currentTimeMillis())
        var scenario: ActivityScenario<MainActivity>? = null
        try {
            // Keep SurfaceFlinger buffers at one size throughout the live scenarios.
            if (changeRaster) device.executeShellCommand("wm size 860x1864")
            device.executeShellCommand("settings put system font_scale 1.3")
            scenario = ActivityScenario.launch(MainActivity::class.java)
            for (theme in listOf("light", "dark")) {
                app.prefs.set(Preferences.theme, theme)
                for (width in listOf(320, 360, 393, 430)) {
                    val densityDpi = (fixedWidthPx * 160 + width / 2) / width
                    device.executeShellCommand("wm density $densityDpi")
                    withTimeout(12000) {
                        while (
                            device.displayWidth != fixedWidthPx ||
                                app.resources.configuration.screenWidthDp != width ||
                                app.resources.configuration.fontScale != 1.3f
                        ) delay(100)
                    }
                    label("Продолжить просмотр")
                    capture("home-${width}dp-font130-$theme")
                    press("Медиатека")
                    label(video.title)
                    capture("library-${width}dp-font130-$theme")
                    press("Главная")
                }
            }
        } finally {
            scenario?.close()
            if (changeRaster) device.executeShellCommand("wm size $previousSize")
            device.executeShellCommand("wm density $previousDensity")
            if (previousScale == "null")
                device.executeShellCommand("settings delete system font_scale")
            else device.executeShellCommand("settings put system font_scale $previousScale")
            app.prefs.set(Preferences.theme, "system")
            app.media.delete(video)
        }
    }

    @Test
    fun libraryPlaybackAndScreens(): Unit = runBlocking {
        val dao = app.db.catalog()
        val video = importFixture("visual.mp4", "Цвет и движение")
        val audio = importFixture("tone.mp3", "Контрольный тон")
        dao.position(video.id, 2500, System.currentTimeMillis())
        if (android.os.Build.VERSION.SDK_INT >= 33)
            instrumentation.uiAutomation.grantRuntimePermission(
                app.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            label("Продолжить просмотр")
            capture("home")
            press("Медиатека")
            label("Цвет и движение")
            capture("library")
            press("Поиск")
            val search = find(By.clazz("android.widget.EditText"))
            search.text = "XYZ123"
            label("Ничего не найдено")
            press("Поиск")
            label("Контрольный тон").click()
            // The audio player's top action establishes that navigation actually completed.
            find(By.desc("Свернуть плеер"))
            scrollToAction("Действия с файлом")
            scrollToAction("Таймер сна")
            label("Выключить").click()
            // Selection must return to the parent menu before the next input.
            // Assert both real navigation states; do not replace the Back action with a retry.
            find(By.desc("Таймер сна"))
            assertTrue("Back from audio menu was not delivered", device.pressBack())
            assertTrue("Audio menu did not close", device.wait(Until.gone(By.desc("Закрыть панель")), 12000))
            find(By.desc("Свернуть плеер"))
            capture("audio")
            scrollToAction("Свернуть плеер")
            val mini = find(By.desc("Открыть аудиоплеер"))
            capture("mini")
            device.findObject(By.desc("Пауза"))?.click()
            find(By.desc("Воспроизвести"))
            val bounds = mini.visibleBounds
            val downward = (86 * app.resources.displayMetrics.density).toInt()
            assertTrue(device.swipe(bounds.centerX(), bounds.centerY(), bounds.centerX(),
                minOf(device.displayHeight - 2, bounds.centerY() + downward), 20))
            assertTrue("Swipe down must hide only the capsule",
                device.wait(Until.gone(By.desc("Открыть аудиоплеер")), 12000))
            press("Медиатека")
            press(app.getString(R.string.library_options))
            label("Текущая композиция").click()
            find(By.desc("Свернуть плеер"))
            find(By.desc("Воспроизвести"))
            label("Контрольный тон")
            scrollToAction("Свернуть плеер")
            find(By.desc("Открыть аудиоплеер")).longClick()
            val closeControl = find(By.desc("Закрыть аудио"))
            assertTrue("Close action must be independently clickable", closeControl.isClickable)
            closeControl.click()
            assertTrue("Mini-player did not close", device.wait(Until.gone(By.desc("Закрыть аудио")), 12000))
            assertTrue(device.wait(Until.gone(By.desc("Открыть аудиоплеер")), 12000))
            assertNotNull("Closing the player deleted media", dao.find(audio.id))
            press("Главная")
            press("Настройки")
            label("Внешний вид").click()
            label("Светлая").click()
            device.pressBack()
            device.pressBack()
            assertTrue("Audio must be the most recently played item",
                requireNotNull(dao.find(audio.id)).played > requireNotNull(dao.find(video.id)).played)
            label("Продолжить прослушивание")
            label("Контрольный тон")
            capture("home-light")
            press("Загрузки")
            label("Активные")
            capture("downloads")
            press("Главная")
            press("Настройки")
            capture("settings")
            device.pressBack()
        } catch (error: Throwable) {
            runCatching { capture("failure") }
            throw error
        } finally {
            device.wakeUp()
            device.executeShellCommand("wm dismiss-keyguard")
            scenario.close()
            app.prefs.set(Preferences.theme, "system")
            app.media.delete(video)
            app.media.delete(audio)
        }
    }
}
