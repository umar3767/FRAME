package com.frame.eclipse

import android.Manifest
import android.content.*
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.frame.eclipse.acquisition.CompletionDispatcher
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.*
import androidx.media3.session.*
import com.frame.eclipse.acquisition.TransferService
import com.frame.eclipse.data.*
import com.frame.eclipse.domain.Rules
import com.frame.eclipse.playback.AudioService
import com.frame.eclipse.ui.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

class MainActivity : ComponentActivity() {
    companion object { internal const val CONFIRM_CANCEL = "com.frame.eclipse.CONFIRM_CANCEL" }
    private var cancelRequest by mutableStateOf<Pair<String, Int>?>(null)
    private var finishedRequest by mutableStateOf<String?>(null)
    private var shared by mutableStateOf<Pair<String, String>?>(null)

    // Video is foreground-only. Call the active player before delegating lifecycle events.
    // Audio is owned by MediaSessionService and deliberately unaffected.
    internal var pauseVideoPlayback: (() -> Unit)? = null

    override fun onPause() {
        pauseVideoPlayback?.invoke()
        super.onPause()
    }

    override fun onStop() {
        pauseVideoPlayback?.invoke()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) accept(intent)
        else savedInstanceState.getString("cancelJob")?.let { cancelRequest = it to savedInstanceState.getInt("cancelAttempt") }
        val freshActivity = savedInstanceState == null
        val settings = (application as FrameApp).settings
        splash.setKeepOnScreenCondition { settings.value == null }
        setContent {
            val prefs by settings.collectAsStateWithLifecycle()
            prefs?.let { Frame(it, freshActivity) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        cancelRequest?.let { (id, attempt) ->
            outState.putString("cancelJob", id)
            outState.putInt("cancelAttempt", attempt)
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as FrameApp
        lifecycleScope.launch {
            app.startup.await()
            if (app.db.catalog().needsScheduler() && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
                TransferService.start(this@MainActivity)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        accept(intent)
    }

    private fun accept(intent: Intent?) {
        if (intent?.action == CONFIRM_CANCEL) {
            cancelRequest = com.frame.eclipse.acquisition.transferTarget(intent)
            return
        }
        if (intent?.action == CompletionDispatcher.OPEN_COMPLETED) {
            finishedRequest = UUID.randomUUID().toString()
            return
        }
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain")
            shared =
                UUID.randomUUID().toString() to
                    runCatching {
                            intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.take(4097)?.toString()
                        }
                        .getOrNull()
                        .orEmpty()
    }

    private val sourceSaver = Saver<MutableState<String?>, String>(
        save = { state -> state.value?.takeUnless { SourceLinks.descriptor(it).startsWith("link:") } },
        restore = { mutableStateOf(it) },
    )

    @Composable
    private fun Frame(prefs: androidx.datastore.preferences.core.Preferences, freshActivity: Boolean) {
        val app = application as FrameApp
        val dao = app.db.catalog()
        val catalog = remember { dao.media() }
        val queue = remember { dao.jobs() }
        val catalogItems by catalog.collectAsStateWithLifecycle(initialValue = null)
        val items = catalogItems.orEmpty()
        val observedJobs by queue.collectAsStateWithLifecycle(initialValue = null)
        val jobs = observedJobs.orEmpty()
        val recovery by remember { dao.relocatable() }.collectAsStateWithLifecycle(emptyList())
        var relocate by remember { mutableStateOf<JobRow?>(null) }
        val dark =
            when (prefs[Preferences.theme]) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var route by rememberSaveable { mutableStateOf("") }
        var url by rememberSaveable(stateSaver = Saver<String, String>(
            save = { text -> text.takeUnless { SourceLinks.descriptor(it).startsWith("link:") } }, restore = { it }
        )) { mutableStateOf("") }
        var review by rememberSaveable(saver = sourceSaver) { mutableStateOf<String?>(null) }
        var confirmation by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
        var reviewAudio by rememberSaveable { mutableStateOf<Boolean?>(null) }
        var replacement by rememberSaveable(saver = sourceSaver) { mutableStateOf<String?>(null) }
        var explicitVideo by remember { mutableStateOf(false) }
        var videoId by rememberSaveable { mutableStateOf<String?>(null) }
        var menuId by rememberSaveable { mutableStateOf<String?>(null) }
        var renameId by rememberSaveable { mutableStateOf<String?>(null) }
        var newTitle by rememberSaveable { mutableStateOf("") }
        var deleted by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
        var sourceJob by remember { mutableStateOf<JobRow?>(null) }
        var exportId by rememberSaveable { mutableStateOf<String?>(null) }
        var controller by remember { mutableStateOf<MediaController?>(null) }
        var audioId by remember { mutableStateOf<String?>(null) }
        var miniHidden by rememberSaveable { mutableStateOf(false) }
        var audioHasNext by remember { mutableStateOf(false) }
        var audioWantsPlayback by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val snack = remember { SnackbarHostState() }
        fun notify(s: String) {
            scope.launch {
                snack.currentSnackbarData?.dismiss()
                snack.showSnackbar(s)
            }
        }
        fun work(f: suspend () -> Unit) {
            scope.launch {
                try {
                    f()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    notify(getString(R.string.action_failed))
                }
            }
        }
        fun inspect(text: String, preferredAudio: Boolean? = null) {
            val normalized = runCatching { Rules.sourceUrl(text) }.getOrNull()
            if (normalized == null) {
                notify(getString(R.string.single_https))
                return
            }
            confirmation = UUID.randomUUID().toString()
            reviewAudio = preferredAudio
            review = normalized
        }
        fun receive(text: String) {
            url = text
            tab = 0
            route = ""
            videoId = null
            inspect(text)
        }
        LaunchedEffect(finishedRequest) {
            if (finishedRequest != null) { tab = 2; route = ""; review = null }
        }
        LaunchedEffect(shared) {
            shared?.let { (_, s) ->
                shared = null
                val incoming = runCatching { Rules.sourceUrl(s) }.getOrNull()
                if (review != null && incoming == review) return@let
                if ((url.isNotBlank() && url != s) || review != null) replacement = s
                else receive(s)
            }
        }
        DisposableEffect(Unit) {
            val token =
                SessionToken(
                    this@MainActivity,
                    ComponentName(this@MainActivity, AudioService::class.java),
                )
            val future = MediaController.Builder(this@MainActivity, token).buildAsync()
            var alive = true
            val listener =
                object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) {
                        audioId = player.currentMediaItem?.mediaId
                        audioWantsPlayback = player.playWhenReady
                        audioHasNext = player.hasNextMediaItem()
                    }

                    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                        if (playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST &&
                            app.playbackOwner.audioAllowed) miniHidden = false
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        notify(getString(R.string.audio_failed))
                    }
                }
            future.addListener(
                {
                    if (alive)
                        runCatching { future.get() }
                            .onSuccess { c ->
                                controller = c
                                c.addListener(listener)
                                audioId = c.currentMediaItem?.mediaId
                                audioWantsPlayback = c.playWhenReady
                                audioHasNext = c.hasNextMediaItem()
                            }
                            .onFailure { notify(getString(R.string.audio_disconnected)) }
                },
                ContextCompat.getMainExecutor(this@MainActivity),
            )
            onDispose {
                alive = false
                controller?.removeListener(listener)
                MediaController.releaseFuture(future)
            }
        }
        val permission =
            rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        fun notifications() {
            if (
                Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                        android.content.pm.PackageManager.PERMISSION_GRANTED
            )
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val import =
            rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
                uris ->
                work {
                    var failed = 0
                    for (uri in uris) {
                        try {
                            app.media.import(uri)
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            failed++
                        }
                    }
                    if (uris.isNotEmpty())
                        notify(
                            getString(R.string.added_count) +
                                (uris.size - failed) +
                                (if (failed > 0) getString(R.string.error_count) + failed else "")
                        )
                }
            }
        val export =
            rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                result ->
                val uri = result.data?.data
                val item = items.find { it.id == exportId }
                if (result.resultCode == RESULT_OK && uri != null && item != null)
                    work {
                        app.media.export(item, uri)
                        notify(getString(R.string.exported))
                    }
            }
        fun enqueue(rows: List<JobRow>) {
            work {
                val safe = rows.map(app.sourceLinks::prepare)
                try {
                    if (safe.first().confirmationId == null) dao.enqueue(safe)
                    else dao.enqueueConfirmed(safe)
                } catch (e: Exception) {
                    rows.forEach { app.sourceLinks.forget(it.id) }
                    throw e
                }
                TransferService.start(this@MainActivity)
                route = ""
                tab = 2
                notifications()
            }
        }
        val audio = items.find { it.id == audioId }
        val video = items.find { it.id == videoId }
        val holder = rememberSaveableStateHolder()
        val returnRoute = rememberSaveable { mutableStateOf("") }
        fun openCurrentAudio() {
            returnRoute.value = route
            miniHidden = false
            route = "audio"
        }
        val reopenAudio = if (miniHidden && audio != null) ::openCurrentAudio else null
        fun close() {
            if (route == "audio" || route == "video") {
                route = returnRoute.value
                videoId = null
            } else route = ""
        }
        var pendingPlayback by remember { mutableStateOf<Job?>(null) }
        // MediaSession connection is asynchronous. A tap during startup must not be lost.
        fun launchPlayer(item: Media, list: List<Media> = items) {
            pendingPlayback?.cancel()
            val requestedRoute = route
            val requestedTab = tab
            pendingPlayback = scope.launch {
                val c = controller ?: run {
                    notify(getString(R.string.audio_connecting))
                    withTimeoutOrNull(12_000L) { snapshotFlow { controller }.filterNotNull().first() }
                }
                if (c == null) {
                    notify(getString(R.string.audio_disconnected))
                    return@launch
                }
                val reuse = !item.video && c.currentMediaItem?.mediaId == item.id
                val ordered = if (item.video || reuse) emptyList()
                    else if (list.any { it.id == item.id }) list else listOf(item)
                val queue = if (ordered.isEmpty()) emptyList() else app.media.prepareAudioQueue(ordered)
                val index = queue.indexOfFirst { it.media.id == item.id }
                val available = if (item.video || reuse) withContext(Dispatchers.IO) { app.media.available(item) }
                    else index >= 0
                if (route != requestedRoute || tab != requestedTab || c !== controller ||
                    !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@launch
                if (!available || catalogItems.orEmpty().none { it.id == item.id }) {
                    notify(getString(R.string.reimport))
                    return@launch
                }
                snack.currentSnackbarData?.dismiss()
                returnRoute.value = route
                if (item.video) {
                    c.pause()
                    miniHidden = true
                    explicitVideo = true
                    videoId = item.id
                    route = "video"
                    return@launch
                }
                // A controller command may have selected another item while the disk check was pending.
                if (reuse && c.currentMediaItem?.mediaId != item.id) {
                    launchPlayer(item, list)
                    return@launch
                }
                app.playbackOwner.chooseAudio()
                if (!reuse) {
                    c.setMediaItems(queue.map { it.playback }, index,
                        Rules.resume(item.position, item.duration, item.playbackComplete))
                    c.prepare()
                } else if (item.playbackComplete && !c.isPlaying) c.seekTo(0L)
                miniHidden = false
                c.play()
                audioId = item.id
                route = "audio"
                notifications()
                if (!reuse && queue.size < ordered.count { !it.video }) notify(getString(R.string.queue_skipped_missing))
            }
        }
        LaunchedEffect(route, tab) {
            pendingPlayback?.cancel()
        }
        BackHandler(route.isNotEmpty() || tab != 0) { if (route.isNotEmpty()) close() else tab = 0 }
        Eclipse(if (route == "video") true else dark) {
            val view = LocalView.current
            val hapticsEnabled by rememberUpdatedState(prefs[Preferences.haptics] != false)
            LaunchedEffect(app, view) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    app.completions.notices.collect { text ->
                        if (hapticsEnabled) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                        notify(text)
                    }
                }
            }
            SideEffect {
                val bars = androidx.core.view.WindowCompat.getInsetsController(window, view)
                bars.isAppearanceLightStatusBars = !dark && route != "video"
                bars.isAppearanceLightNavigationBars = !dark && route != "video"
            }
            Surface(
                Modifier.fillMaxSize(),
                color = colors.background,
                contentColor = colors.onSurface,
            ) {
                Box(
                    Modifier.fillMaxSize()
                        .background(colors.background)
                        .then(if (route == "video") Modifier else Modifier.safeDrawingPadding())
                ) {
                    PlayerTransition(route == "audio") { expanded ->
                        val displayRoute = if (expanded) "audio" else if (route == "audio") returnRoute.value else route
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f)) {
                                when (displayRoute) {
                                    "settings" -> PreferencesScreen(app, items, { close() }, ::notify)
                                    "history" -> holder.SaveableStateProvider("history") {
                                        Library(
                                            items,
                                            true,
                                            ::launchPlayer,
                                            { menuId = it.id },
                                            { import.launch(arrayOf("video/*", "audio/*")) },
                                            {},
                                            { deleted = ArrayList(it.map { m -> m.id }) },
                                            currentAudio = reopenAudio,
                                        )
                                    }
                                    "video" ->
                                        if (video != null)
                                            VideoScreen(
                                                video,
                                                prefs[Preferences.seek] ?: 10,
                                                prefs[Preferences.hold] ?: 2f,
                                                { close() },
                                                explicitVideo,
                                            )
                                        else Notice(getString(R.string.library_loading))
                                    "audio" ->
                                        if (audio != null && controller != null)
                                            AudioScreen(
                                                audio,
                                                controller!!,
                                                { close() },
                                                { work { dao.favorite(audio.id) } },
                                                ::notify,
                                                seekStep = prefs[Preferences.seek] ?: 10,
                                                share = {
                                                    val uri = app.media.share(audio)
                                                    startActivity(Intent.createChooser(
                                                        Intent(Intent.ACTION_SEND).setType(audio.mime)
                                                            .putExtra(Intent.EXTRA_STREAM, uri)
                                                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                            .apply { clipData = ClipData.newRawUri("FRAME", uri) },
                                                        null))
                                                },
                                            )
                                        else Notice(getString(R.string.no_audio))
                                    else ->
                                        EclipseTabTransition(tab) { page ->
                                            holder.SaveableStateProvider(page) {
                                                when (page) {
                                                    0 ->
                                                        Home(
                                                            items,
                                                            url,
                                                            { url = it },
                                                            { inspect(it) },
                                                            { route = "settings" },
                                                            { tab = 1 },
                                                            { launchPlayer(it) },
                                                            { menuId = it.id },
                                                        )
                                                    1 ->
                                                        Library(
                                                            items,
                                                            false,
                                                            ::launchPlayer,
                                                            { menuId = it.id },
                                                            {
                                                                import.launch(
                                                                    arrayOf("video/*", "audio/*")
                                                                )
                                                            },
                                                            { route = "history" },
                                                            {
                                                                deleted =
                                                                    ArrayList(it.map { m -> m.id })
                                                            },
                                                            currentAudio = reopenAudio,
                                                        )
                                                    else ->
                                                        Downloads(
                                                            openFinished = finishedRequest,
                                                            consumeRequest = { finishedRequest = null },
                                                            jobs,
                                                            items,
                                                            recovery,
                                                            { relocate = it },
                                                            { job -> work { dao.hideDownloadHistory(job.id, job.attempt) } },
                                                            { id ->
                                                                items
                                                                    .find { it.id == id }
                                                                    ?.let { launchPlayer(it) }
                                                                    ?: notify(
                                                                        getString(R.string.file_deleted)
                                                                    )
                                                            },
                                                            { job ->
                                                                TransferService.start(
                                                                    this@MainActivity,
                                                                    cancel = job,
                                                                )
                                                            },
                                                            { job ->
                                                                TransferService.start(
                                                                    this@MainActivity,
                                                                    pause = job,
                                                                )
                                                            },
                                                            { job ->
                                                                work {
                                                                    if (app.sourceLinks.resolve(job) == null && dao.pending(job.id) == null)
                                                                        sourceJob = job
                                                                    else if (dao.restart(job.id, job.attempt) == 1)
                                                                        TransferService.start(this@MainActivity)
                                                                    else if (job.retryAt > System.currentTimeMillis())
                                                                        notify(getString(R.string.retry_later))
                                                                }
                                                            },
                                                        )
                                                }
                                            }
                                        }
                                }
                            }
                            if (displayRoute !in listOf("audio", "video")) {
                                if (audio != null && !miniHidden && displayRoute in listOf("", "history", "settings")) {
                                    val miniPosition by produceState(0L, audio.id, controller, audioWantsPlayback) {
                                        do {
                                            value = controller?.currentPosition ?: 0
                                            if (audioWantsPlayback) delay(250)
                                        } while (audioWantsPlayback)
                                    }
                                    MiniAudio(audio, audioWantsPlayback, miniPosition, audioHasNext,
                                        expand = ::openCurrentAudio, hide = { miniHidden = true },
                                        toggle = { controller?.let { if (it.playWhenReady) it.pause() else it.play() } },
                                        next = { controller?.takeIf { it.hasNextMediaItem() }?.seekToNextMediaItem() },
                                        stop = { controller?.stop(); controller?.clearMediaItems(); audioId = null })
                                }
                                if (displayRoute.isEmpty() || displayRoute == "history") {
                                    PlatinumNavigation(if (displayRoute == "history") 1 else tab) { index ->
                                        route = ""
                                        tab = index
                                    }
                                }
                            }
                        }
                    }
                    if (freshActivity && route.isEmpty() && tab == 0 && review == null) {
                        val reducedMotion = rememberReducedMotion()
                        AnimatedVisibility(
                            visible = catalogItems == null,
                            enter = EnterTransition.None,
                            exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(FrameMotion.Controls)),
                        ) { LaunchBrand() }
                    }
                    SnackbarHost(
                        snack,
                        Modifier.align(Alignment.TopCenter).padding(horizontal = contentGutter, vertical = 8.dp),
                    )
                }
                cancelRequest?.let { target ->
                    val job = jobs.firstOrNull { it.id == target.first && it.attempt == target.second &&
                        !it.commitDecided && it.stage != Stage.COMPLETE && it.stage != Stage.CANCELLED }
                    if (job != null) TransferConfirmation(job.title, removing = false,
                        dismiss = { cancelRequest = null }, confirm = {
                            cancelRequest = null
                            TransferService.start(this@MainActivity, cancel = job)
                        })
                    else if (observedJobs != null) LaunchedEffect(target) { cancelRequest = null }
                }
                review?.let { link ->
                    key(link) {
                        FormatSheet(app, link, { review = null }, preferredAudio = reviewAudio,
                            preferredHeight = prefs[Preferences.preferredHeight] ?: 1080) { sources, height ->
                            val dest = prefs[Preferences.destination]?.ifBlank { null }
                            review = null
                            enqueue(
                                sources.mapIndexed { ordinal, s ->
                                    JobRow(
                                        UUID.nameUUIDFromBytes("$confirmation/$ordinal".toByteArray()).toString(),
                                        s.url,
                                        s.title,
                                        if (height == null) "MP3" else "MP4",
                                        height,
                                        dest,
                                        System.currentTimeMillis(),
                                        confirmationId = confirmation,
                                        ordinal = ordinal,
                                        expectedDurationMs = s.duration,
                                        silentVideo = height != null && !s.audio,
                                        selection = if (height == null) s.audioSelection
                                            else s.choices.single { it.height == height }.selection,
                                    )
                                }
                            )
                        }
                    }
                }
                relocate?.let { job ->
                    AlertDialog(
                        onDismissRequest = { relocate = null },
                        title = { Text(getString(R.string.recover_local)) },
                        text = { Text(getString(R.string.recover_local_detail, job.title)) },
                        confirmButton = { TextButton(onClick = {
                            relocate = null
                            work {
                                if (app.media.keepInLibrary(job.id, job.attempt))
                                    notify(getString(R.string.completed_media, job.title))
                            }
                        }) { Text(getString(R.string.save)) } },
                        dismissButton = { TextButton(onClick = { relocate = null }) { Text(getString(R.string.cancel)) } },
                    )
                }
                sourceJob?.let { job ->
                    var input by remember(job.id) { mutableStateOf("") }
                    var invalid by remember(job.id) { mutableStateOf(false) }
                    AlertDialog(
                        onDismissRequest = { sourceJob = null },
                        title = { Text(getString(R.string.needs_source)) },
                        text = {
                            OutlinedTextField(value = input, onValueChange = { input = it; invalid = false },
                                singleLine = true, isError = invalid,
                                label = { Text(getString(R.string.source_link)) },
                                supportingText = { Text(getString(if (invalid) R.string.source_mismatch else R.string.source_again)) })
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                if (app.sourceLinks.supply(job, input)) {
                                    sourceJob = null
                                    work {
                                        if (dao.restart(job.id, job.attempt) == 1) TransferService.start(this@MainActivity)
                                        else if (job.retryAt > System.currentTimeMillis()) notify(getString(R.string.retry_later))
                                    }
                                } else invalid = true
                            }) { Text(getString(R.string.resume_download)) }
                        },
                        dismissButton = { TextButton(onClick = { sourceJob = null }) { Text(getString(R.string.cancel)) } },
                    )
                }
                replacement?.let { s ->
                    AlertDialog(
                        onDismissRequest = { replacement = null },
                        title = { Text(getString(R.string.replace_link), style = MaterialTheme.typography.titleLarge) },
                        shape = FrameShapes.card,
                        containerColor = colors.surface,
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    replacement = null
                                    review = null
                                    receive(s)
                                }
                            ) {
                                Text(getString(R.string.replace))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { replacement = null }) {
                                Text(getString(R.string.cancel))
                            }
                        },
                    )
                }
                items
                    .find { it.id == menuId }
                    ?.let { m ->
                        val options =
                            listOf(
                                if (m.favorite) getString(R.string.remove_favorite)
                                else getString(R.string.add_favorite),
                                getString(R.string.rename),
                                getString(R.string.export_file),
                                getString(R.string.share_file),
                            ) +
                                (if (m.video) listOf(getString(R.string.convert_mp3))
                                else emptyList()) +
                                getString(R.string.delete_file)
                        Choices(m.title, options, { menuId = null }) { s ->
                            when (s) {
                                getString(R.string.rename) -> {
                                    renameId = m.id
                                    newTitle = m.title
                                }
                                getString(R.string.delete_file) -> deleted = arrayListOf(m.id)
                                getString(R.string.convert_mp3) ->
                                    enqueue(
                                        listOf(
                                            JobRow(
                                                UUID.randomUUID().toString(),
                                                "media:" + m.id,
                                                m.title.substringBeforeLast('.', m.title),
                                                "MP3",
                                                null,
                                                prefs[Preferences.destination]?.ifBlank { null },
                                                System.currentTimeMillis(),
                                                expectedDurationMs = m.duration,
                                            )
                                        )
                                    )
                                getString(R.string.export_file) -> {
                                    exportId = m.id
                                    export.launch(
                                        Intent(Intent.ACTION_CREATE_DOCUMENT)
                                            .setType(m.mime)
                                            .addCategory(Intent.CATEGORY_OPENABLE)
                                            .putExtra(
                                                Intent.EXTRA_TITLE,
                                                m.title.substringBeforeLast('.', m.title) +
                                                    "." +
                                                    m.fileName.substringAfterLast('.'),
                                            )
                                    )
                                }
                                getString(R.string.share_file) -> {
                                    val uri = app.media.share(m)
                                    startActivity(
                                        Intent.createChooser(
                                            Intent(Intent.ACTION_SEND)
                                                .setType(m.mime)
                                                .putExtra(Intent.EXTRA_STREAM, uri)
                                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                .apply {
                                                    clipData = ClipData.newRawUri("FRAME", uri)
                                                },
                                            null,
                                        )
                                    )
                                }
                                else -> work { dao.favorite(m.id) }
                            }
                        }
                    }
                renameId?.let { id ->
                    AlertDialog(
                        onDismissRequest = { renameId = null },
                        title = { Text(getString(R.string.library_name), style = MaterialTheme.typography.titleLarge) },
                        shape = FrameShapes.card,
                        containerColor = colors.surface,
                        text = {
                            OutlinedTextField(newTitle, { newTitle = it }, singleLine = true)
                        },
                        confirmButton = {
                            TextButton(
                                enabled = newTitle.isNotBlank(),
                                onClick = {
                                    work { app.media.rename(id, Rules.title(newTitle)) }
                                    renameId = null
                                },
                            ) {
                                Text(getString(R.string.save))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { renameId = null }) {
                                Text(getString(R.string.cancel))
                            }
                        },
                    )
                }
                if (deleted.isNotEmpty()) {
                    val remove = items.filter { it.id in deleted }
                    AlertDialog(
                        onDismissRequest = { deleted = arrayListOf() },
                        title = { Text(getString(R.string.delete_from_library), style = MaterialTheme.typography.titleLarge) },
                        shape = FrameShapes.card,
                        containerColor = colors.surface,
                        text = {
                            Text(
                                resources.getQuantityString(
                                    R.plurals.files_count,
                                    remove.size,
                                    remove.size,
                                ) +
                                    " · " +
                                    bytes(remove.sumOf { it.bytes }) +
                                    getString(R.string.originals_preserved) +
                                    (if (remove.any { it.id == audioId }) getString(R.string.delete_stops_playback) else "")
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    deleted = arrayListOf()
                                    work {
                                        var removed = 0
                                        var reason: String? = null
                                        for (m in remove) {
                                            try {
                                                app.media.delete(m) {
                                                    withContext(Dispatchers.Main.immediate) {
                                                        controller?.let { player ->
                                                            if (player.currentMediaItem?.mediaId == m.id) player.pause()
                                                            for (i in player.mediaItemCount - 1 downTo 0)
                                                                if (player.getMediaItemAt(i).mediaId == m.id) player.removeMediaItem(i)
                                                        }
                                                    }
                                                }
                                                removed++
                                            } catch (e: Exception) {
                                                if (e is CancellationException) throw e
                                                reason = if (e.message == getString(R.string.file_busy))
                                                    getString(R.string.file_busy) else getString(R.string.delete_failed)
                                            }
                                        }
                                        if (reason != null) notify(getString(R.string.delete_count, removed, remove.size, reason))
                                    }
                                }
                            ) {
                                Text(getString(R.string.delete_file))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { deleted = arrayListOf() }) {
                                Text(getString(R.string.cancel))
                            }
                        },
                    )
                }
            }
        }
    }
}
