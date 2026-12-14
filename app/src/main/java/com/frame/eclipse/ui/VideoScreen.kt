package com.frame.eclipse.ui

import android.content.*
import android.content.pm.ActivityInfo
import android.media.MediaMetadataRetriever
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.*
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.frame.eclipse.FrameApp
import com.frame.eclipse.MainActivity
import com.frame.eclipse.R
import com.frame.eclipse.data.Media
import com.frame.eclipse.domain.Rules
import com.frame.eclipse.playback.PlayerPositions
import com.frame.eclipse.playback.ScrubFrames
import com.frame.eclipse.playback.VideoGestures
import com.frame.eclipse.playback.VideoSubtitles
import kotlin.math.abs
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.conflate

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoScreen(
    item: Media,
    step: Int,
    holdSpeed: Float,
    back: () -> Unit,
    startPlaying: Boolean = false,
) {
    val activity = requireNotNull(androidx.activity.compose.LocalActivity.current)
    val app = activity.application as FrameApp
    val reducedMotion = rememberReducedMotion()
    val controlDuration = if (reducedMotion) 0 else Motion.controls
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var restored by
        rememberSaveable(item.id) { mutableLongStateOf(Rules.resume(item.position, item.duration, item.playbackComplete)) }
    var firstPlay by rememberSaveable(item.id) { mutableStateOf(startPlaying) }
    var sidecar by rememberSaveable(item.id) { mutableStateOf<String?>(null) }
    val player =
        remember(item.id) {
            ExoPlayer.Builder(activity)
                .setHandleAudioBecomingNoisy(true)
                .setAudioAttributes(AudioAttributes.DEFAULT, true)
                .build()
        }
    val positions = remember(player) { PlayerPositions(player, app) }
    val video = remember(item.id) {
        MediaItem.Builder().setMediaId(item.id)
            .setUri(android.net.Uri.fromFile(app.media.file(item))).build()
    }
    var subtitleRequest by remember(player) { mutableStateOf(sidecar?.let { android.net.Uri.parse(it) }) }
    var subtitlesDisabled by rememberSaveable(item.id) { mutableStateOf(false) }
    var visible by remember { mutableStateOf(true) }
    var locked by rememberSaveable { mutableStateOf(false) }
    var full by rememberSaveable { mutableStateOf(false) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    var menu by remember { mutableStateOf("") }
    var position by remember { mutableLongStateOf(restored) }
    var playing by remember { mutableStateOf(false) }
    var wantsPlayback by remember { mutableStateOf(player.playWhenReady) }
    var feedback by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var scrub by remember { mutableStateOf<Long?>(null) }
    var gestureEpoch by remember { mutableIntStateOf(0) }
    val power = activity.getSystemService(android.os.PowerManager::class.java)
    val keyguard = activity.getSystemService(android.app.KeyguardManager::class.java)

    val gestures = remember(player) { VideoGestures(player::setPlaybackSpeed) }
    var inputGeneration by remember(player) { mutableIntStateOf(0) }
    var pauseAnchor by remember(player) { mutableStateOf<Long?>(null) }
    fun pauseVideo() {
        gestures.cancel()
        inputGeneration++
        scrub = null
        feedback = ""
        firstPlay = false
        val anchor = pauseAnchor ?: player.currentPosition
        val freeze = pauseAnchor == null && player.currentMediaItem != null
        if (freeze) pauseAnchor = anchor
        player.pause()
        // Flush queued renderer time once. ON_PAUSE, screen-off and ON_STOP
        // can arrive separately and must all persist the same playhead.
        if (freeze) player.seekTo(anchor)
        wantsPlayback = false
        playing = false
        visible = true
        if (player.currentMediaItem != null) {
            restored = anchor
            position = restored
            positions.checkpoint()
        }
    }

    val ownerPause: () -> Unit = remember(player) { { pauseVideo() } }
    fun canPlayVideo(): Boolean =
        lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            app.playbackOwner.ownsVideo(ownerPause) && power.isInteractive && !keyguard.isKeyguardLocked

    fun requestPlay() {
        if (canPlayVideo()) {
            pauseAnchor = null
            if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
            player.play()
            wantsPlayback = player.playWhenReady
        } else pauseVideo()
    }

    val subtitlePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) subtitleRequest = uri
        }
    LaunchedEffect(player, subtitleRequest) {
        val uri = subtitleRequest ?: return@LaunchedEffect
        val parsed = try {
            withContext(Dispatchers.IO) {
                if (uri.scheme != ContentResolver.SCHEME_CONTENT) null
                else activity.contentResolver.openInputStream(uri)?.use { VideoSubtitles.parse(it) }
            }
        } catch (_: Exception) {
            ensureActive()
            null
        }
        ensureActive()
        if (subtitleRequest != uri) return@LaunchedEffect
        subtitleRequest = null
        if (parsed == null) {
            feedback = activity.getString(R.string.invalid_subtitles)
            return@LaunchedEffect
        }
        if (sidecar != uri.toString()) subtitlesDisabled = false
        sidecar = uri.toString()
        restored = player.currentPosition
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitlesDisabled).build()
        player.setMediaSource(parsed.source(app, video), restored)
        player.prepare()
    }
    LaunchedEffect(player) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitlesDisabled).build()
        player.setMediaItem(video, restored)
        player.prepare()
        player.setPlaybackSpeed(speed)
        if (firstPlay) {
            firstPlay = false
            requestPlay()
        }
        var lastSave = android.os.SystemClock.elapsedRealtime()
        while (isActive) {
            // Backup guard if a screen-off broadcast is delayed or a lifecycle event is missed.
            if (player.playWhenReady && !canPlayVideo()) pauseVideo()
            position = pauseAnchor ?: player.currentPosition
            restored = position
            playing = player.isPlaying
            wantsPlayback = player.playWhenReady
            error = player.playerError?.let { activity.getString(R.string.video_failed) }
            val now = android.os.SystemClock.elapsedRealtime()
            if (playing && now - lastSave >= 5000) {
                positions.checkpoint()
                lastSave = now
            }
            delay(220)
        }
    }
    DisposableEffect(player, lifecycle) {
        val host = activity as? MainActivity
        app.playbackOwner.openVideo(ownerPause)
        host?.pauseVideoPlayback = ownerPause
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP)
                pauseVideo()
        }
        val playbackListener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                wantsPlayback = playWhenReady
                if (playWhenReady && !canPlayVideo()) pauseVideo()
                else if (!playWhenReady) visible = true
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    gestures.cancel()
                    inputGeneration++
                    player.pause()
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }
        }
        player.addListener(positions)
        player.addListener(playbackListener)
        val lockReceiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    pauseVideo()
                }
            }
        lifecycle.addObserver(observer)
        androidx.core.content.ContextCompat.registerReceiver(
            activity,
            lockReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose {
            app.playbackOwner.closeVideo(ownerPause)
            if (host != null && host.pauseVideoPlayback === ownerPause) host.pauseVideoPlayback = null
            lifecycle.removeObserver(observer)
            activity.unregisterReceiver(lockReceiver)
            player.removeListener(playbackListener)
            pauseVideo()
            player.removeListener(positions)
            player.release()
        }
    }
    val originalOrientation = rememberSaveable { activity.requestedOrientation }
    var preferredOrientation by rememberSaveable { mutableIntStateOf(originalOrientation) }
    fun toggleFullScreen() {
        if (!full) {
            preferredOrientation = if (activity.resources.configuration.orientation ==
                android.content.res.Configuration.ORIENTATION_PORTRAIT)
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
        full = !full
    }
    val immersive = full
    DisposableEffect(immersive) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        if (immersive) {
            bars.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = preferredOrientation
        }
        onDispose {
            if (immersive && !activity.isChangingConfigurations) {
                bars.show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = originalOrientation
            }
        }
    }
    BackHandler {
        when {
            menu.isNotEmpty() -> menu = ""
            full -> full = false
            locked -> locked = false
            else -> back()
        }
    }
    LaunchedEffect(visible, playing, menu, gestureEpoch, scrub, locked) {
        if (
            visible && !locked &&
                playing &&
                menu.isEmpty() &&
                scrub == null &&
                !activity
                    .getSystemService(AccessibilityManager::class.java)
                    .isTouchExplorationEnabled
        ) {
            delay(3000)
            visible = false
        }
    }
    LaunchedEffect(feedback) {
        if (feedback.isNotEmpty()) {
            delay(1000)
            feedback = ""
        }
    }
    fun seek(ms: Long) {
        val target = ms.coerceIn(0, item.duration)
        if (pauseAnchor != null) pauseAnchor = target
        player.seekTo(target)
        position = player.currentPosition
        gestureEpoch++
    }
    val previews = remember(item.id) {
        ScrubFrames<Bitmap>(SystemClock::elapsedRealtime) { ms ->
            withContext(Dispatchers.IO) {
                try {
                    val path = app.media.file(item).path
                    val reader = MediaMetadataRetriever()
                    try {
                        reader.setDataSource(path)
                        ensureActive()
                        // The scaled API fits the native aspect inside this box, also for portrait.
                        if (android.os.Build.VERSION.SDK_INT < 27) null
                        else reader.getScaledFrameAtTime(ms * 1000L,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 192, 192)
                    } finally {
                        reader.release()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null // Missing, corrupt or unsupported media still has a time preview.
                }
            }
        }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF09090B)).clipToBounds()) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    this.player = player
                    useController = false
                }
            },
            update = {
                it.scaleX = zoom
                it.scaleY = zoom
            },
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().semantics {
                if (locked) {
                    customActions = listOf(CustomAccessibilityAction(activity.getString(R.string.unlock)) {
                        locked = false
                        visible = true
                        true
                    })
                } else {
                    customActions = buildList {
                        if (item.duration > 0 && player.isCurrentMediaItemSeekable) {
                            add(CustomAccessibilityAction(activity.getString(R.string.seek_back)) {
                                seek(player.currentPosition - step * 1000L)
                                true
                            })
                            add(CustomAccessibilityAction(activity.getString(R.string.seek_forward)) {
                                seek(player.currentPosition + step * 1000L)
                                true
                            })
                        }
                        add(CustomAccessibilityAction(activity.getString(
                            if (wantsPlayback) R.string.pause_playback else R.string.play)) {
                            if (player.playWhenReady) pauseVideo() else requestPlay()
                            true
                        })
                        if (zoom != 1f) add(CustomAccessibilityAction(activity.getString(R.string.zoom_reset)) {
                            zoom = 1f
                            true
                        })
                    }
                }
            }.pointerInput(locked, step, holdSpeed, speed, inputGeneration, menu, player) {
                if (locked) {
                    detectTapGestures { visible = true }
                    return@pointerInput
                }
                coroutineScope {
                    val gestureScope = this
                    var priorTap = 0L
                    var priorSide = 0
                    var single: Job? = null
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val lifecycleGeneration = inputGeneration
                        val pointer = down.id.value
                        val session = gestures.begin(pointer)
                        val seekable = item.duration > 0 && player.isCurrentMediaItemSeekable
                        val start = player.currentPosition
                        var moved = false
                        var pinched = false
                        var held = false
                        var commit = false
                        val priorSpeed = player.playbackParameters.speed
                        val hold =
                            gestureScope.launch {
                                delay(350)
                                if (!gestures.owns(pointer, session)) return@launch
                                held = true
                                single?.cancel()
                                if (down.position.x > size.width / 2) {
                                    feedback = if (gestures.accelerate(pointer, session, priorSpeed, holdSpeed))
                                        holdSpeed.toString() + "×"
                                    else activity.getString(R.string.speed_already_set, priorSpeed.toString())
                                } else if (seekable) {
                                    feedback =
                                        "−" + step + activity.getString(R.string.seconds_suffix)
                                    while (isActive && gestures.owns(pointer, session) && player.currentPosition > 0) {
                                        seek(player.currentPosition - step * 1000L)
                                        delay(250)
                                    }
                                }
                            }
                        try {
                            do {
                                val event = awaitPointerEvent()
                                if (inputGeneration != lifecycleGeneration || locked || menu.isNotEmpty() ||
                                    event.changes.any { it.isConsumed }) {
                                    single?.cancel()
                                    return@awaitEachGesture
                                }
                                if (event.changes.size > 1) {
                                    hold.cancel()
                                    single?.cancel()
                                    if (gestures.owns(pointer, session)) gestures.cancel()
                                    pinched = true
                                    scrub = null
                                    zoom = (zoom * event.calculateZoom()).coerceIn(1f, 3f)
                                    event.changes.forEach { it.consume() }
                                } else if (!pinched) {
                                    val point = event.changes.first()
                                    val dx = point.position.x - down.position.x
                                    val dy = point.position.y - down.position.y
                                    if (!moved && maxOf(abs(dx), abs(dy)) > viewConfiguration.touchSlop) {
                                        hold.cancel()
                                        single?.cancel()
                                        if (gestures.owns(pointer, session)) gestures.cancel()
                                        if (!seekable || abs(dy) >= abs(dx)) return@awaitEachGesture
                                        moved = true
                                    }
                                    if (moved) {
                                        scrub =
                                            (start +
                                                    dx / size.width * minOf(item.duration, 120000L))
                                                .toLong()
                                                .coerceIn(0, item.duration)
                                        point.consume()
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                            commit = true
                        } finally {
                            hold.cancel()
                            if (gestures.owns(pointer, session)) gestures.cancel()
                            if (commit && moved && !pinched && inputGeneration == lifecycleGeneration) {
                                scrub?.let { seek(it) }
                            }
                            scrub = null
                        }
                        if (!pinched && !held && !moved) {
                            val now = android.os.SystemClock.uptimeMillis()
                            val side = if (down.position.x < size.width / 2) -1 else 1
                            if (seekable && side == priorSide && now - priorTap <= viewConfiguration.doubleTapTimeoutMillis) {
                                single?.cancel()
                                priorTap = now
                                val direction = side
                                seek(player.currentPosition + direction * step * 1000L)
                                feedback =
                                    if (direction < 0)
                                        activity.getString(R.string.seek_negative, step)
                                    else activity.getString(R.string.seek_positive, step)
                            } else {
                                single?.cancel()
                                priorTap = now
                                priorSide = side
                                single =
                                    gestureScope.launch {
                                        delay(viewConfiguration.doubleTapTimeoutMillis)
                                        if (inputGeneration != lifecycleGeneration || locked || menu.isNotEmpty()) return@launch
                                        visible = !visible
                                        gestureEpoch++
                                    }
                            }
                        } else {
                            priorTap = 0L
                            priorSide = 0
                            single?.cancel()
                        }
                    }
                }
            }
        )
        androidx.compose.animation.AnimatedVisibility(
            visible = visible && !locked,
            enter =
                androidx.compose.animation.fadeIn(
                    androidx.compose.animation.core.tween(controlDuration, easing = easing)
                ),
            exit =
                androidx.compose.animation.fadeOut(
                    androidx.compose.animation.core.tween(controlDuration, easing = easing)
                ),
        ) {
            val shade = Color.Black.copy(alpha = .62f)
            val format = item.fileName.substringAfterLast('.', item.mime.substringAfter('/')).uppercase()
            Box(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(Modifier.fillMaxWidth().align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(0f to shade, .68f to shade, 1f to Color.Transparent))
                    .padding(start = 12.dp, end = 12.dp, bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Action(Icons.Outlined.ArrowBack, activity.getString(R.string.back), tint = Color.White, onClick = back)
                    Column(Modifier.weight(1f)) {
                        Text(item.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(format, color = Color.White, style = MaterialTheme.typography.bodySmall)
                    }
                    Action(Icons.Outlined.MoreHoriz, activity.getString(R.string.video_options), tint = Color.White) {
                        menu = "options"
                    }
                }
                val transport = activity.getString(if (wantsPlayback) R.string.pause_playback else R.string.play)
                Box(Modifier.align(Alignment.Center).size(64.dp).clip(FrameShapes.pill).background(shade)
                    .framePressable { if (player.playWhenReady) pauseVideo() else requestPlay() }
                    .semantics {
                        contentDescription = transport
                        role = androidx.compose.ui.semantics.Role.Button
                    }, contentAlignment = Alignment.Center) {
                    Icon(if (wantsPlayback) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        null, Modifier.size(36.dp), tint = Color.White)
                }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(0f to Color.Transparent, .24f to shade, 1f to shade))
                    .padding(start = 12.dp, end = 12.dp, top = 24.dp)) {
                    error?.let {
                        TextButton(
                            onClick = {
                                player.prepare()
                                requestPlay()
                            }
                        ) {
                            Text(it + activity.getString(R.string.retry_suffix))
                        }
                    }
                    Timeline(
                        value = (scrub ?: position).coerceIn(0, item.duration).toFloat(),
                        onValueChange = { scrub = it.toLong() },
                        valueRange = 0f..item.duration.coerceAtLeast(1).toFloat(),
                        onValueChangeFinished = {
                            scrub?.let { seek(it) }
                            scrub = null
                        },
                        ink = Color.White,
                        enabled = item.duration > 0 && player.isCurrentMediaItemSeekable,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            time(scrub ?: position) + " / " + time(item.duration),
                            Modifier.weight(1f),
                            color = Color.White,
                        )
                        if (zoom != 1f)
                            Action(Icons.Outlined.ZoomOut, activity.getString(R.string.zoom_reset), tint = Color.White) {
                                zoom = 1f
                            }
                        Action(Icons.Outlined.Lock, activity.getString(R.string.lock), tint = Color.White) {
                            gestures.cancel()
                            inputGeneration++
                            scrub = null
                            locked = true
                        }
                        Action(if (full) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                            activity.getString(if (full) R.string.exit_fullscreen else R.string.fullscreen),
                            tint = Color.White, onClick = ::toggleFullScreen)
                    }
                }
            }
        }
        if (locked && visible)
            Box(Modifier.align(Alignment.TopEnd).systemBarsPadding()) {
                Action(Icons.Outlined.LockOpen, activity.getString(R.string.unlock),
                    modifier = Modifier.clip(FrameShapes.pill).background(Color.Black.copy(alpha = .62f)),
                    tint = Color.White) {
                    locked = false
                }
            }
        androidx.compose.animation.AnimatedContent(
            targetState = feedback,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 72.dp),
            transitionSpec = {
                androidx.compose.animation.ContentTransform(
                    androidx.compose.animation.fadeIn(
                        androidx.compose.animation.core.tween(controlDuration, easing = easing)
                    ),
                    androidx.compose.animation.fadeOut(
                        androidx.compose.animation.core.tween(controlDuration, easing = easing)
                    ),
                )
            },
            label = "seek",
        ) { message ->
            if (message.isNotEmpty()) Text(message, color = Color.White, modifier = Modifier
                .background(Color.Black.copy(alpha = .62f), FrameShapes.pill).padding(horizontal = 16.dp, vertical = 8.dp))
        }
        val target = scrub
        if (target != null) {
            val frame by produceState<Bitmap?>(null, previews) {
                if (android.os.Build.VERSION.SDK_INT >= 27) {
                    snapshotFlow { scrub?.div(200) }.conflate().collect {
                        value = previews.at { scrub }
                    }
                }
            }
            Column(
                Modifier.align(Alignment.Center)
                    .background(Color.Black.copy(alpha = .72f), FrameShapes.control)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                frame?.let { Image(it.asImageBitmap(), null, Modifier.size(128.dp, 80.dp)) }
                Text(time(target), color = Color.White)
            }
        }
    }
    if (menu == "options") {
        val entries = listOf(R.string.speed to "speed", R.string.subtitles to "sub",
            R.string.video_scale to "scale", R.string.video_info to "info")
        Choices(activity.getString(R.string.video_options), entries.map { activity.getString(it.first) },
            { menu = "" }) { choice ->
            menu = entries.first { activity.getString(it.first) == choice }.second
        }
    }
    if (menu == "info") EclipseSheet(onDismiss = { menu = "" }, navigateUp = { menu = "options" }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(contentGutter)) {
            Text(item.title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Label(item.mime)
            val size = player.videoSize
            if (size.width > 0 && size.height > 0) Label("${size.width} × ${size.height}")
            if (item.duration > 0) Label(time(item.duration))
            Label(bytes(item.bytes))
        }
    }
    if (menu == "speed" || menu == "scale") {
        val resizing = menu == "scale"
        val levels = if (resizing) listOf(1f, 1.25f, 1.5f, 2f, 2.5f, 3f)
            else listOf(.25f, .5f, .75f, 1f, 1.25f, 1.5f, 2f, 2.5f, 3f)
        val names = levels.map { level ->
            if (resizing && level == 1f) activity.getString(R.string.zoom_reset) else "$level×"
        }
        EclipseSheet(onDismiss = { menu = "" }, navigateUp = { menu = "options" }) {
            ChoiceRows(activity.getString(if (resizing) R.string.video_scale else R.string.speed),
                names, names.getOrNull(levels.indexOf(if (resizing) zoom else speed))) { label ->
                val value = levels[names.indexOf(label)]
                if (resizing) zoom = value else {
                    speed = value
                    player.setPlaybackSpeed(speed)
                }
                menu = ""
            }
        }
    }
    if (menu == "sub") {
        val groups = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
        val tracks = groups.flatMap { g ->
            (0 until g.length).filter { g.isTrackSupported(it) }.map { g to it }
        }
        val labels =
            tracks.mapIndexed { i, (g, n) ->
                val track = g.getTrackFormat(n)
                val name = track.label ?: track.language ?: activity.getString(R.string.track)
                "${i + 1}. $name"
            }
        Choices(
            activity.getString(R.string.subtitles),
            listOf(
                activity.getString(R.string.disable),
                activity.getString(R.string.open_subtitles),
            ) + labels,
            { menu = "" },
        ) { label ->
            when (label) {
                activity.getString(R.string.open_subtitles) ->
                    subtitlePicker.launch(
                        arrayOf("text/*", "application/x-subrip", "application/octet-stream")
                    )
                activity.getString(R.string.disable) -> {
                    subtitlesDisabled = true
                    player.trackSelectionParameters =
                        player.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                }
                else -> {
                    subtitlesDisabled = false
                    val (g, n) = tracks[labels.indexOf(label)]
                    player.trackSelectionParameters =
                        player.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, n))
                            .build()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Choices(title: String, labels: List<String>, close: () -> Unit, selected: String? = null, choose: (String) -> Unit) {
    EclipseSheet(onDismiss = close) {
        ChoiceRows(title, labels, selected) { close(); choose(it) }
    }
}

/** The same rows can be hosted by a persistent dialog for nested audio menus. */
@Composable
internal fun ChoiceRows(title: String, labels: List<String>, selected: String? = null, choose: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = contentGutter)
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = FrameSpace.lg))
        labels.forEach { s ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .frameSurface(shape = FrameShapes.control, hairline = false)
                    .framePressable { choose(s) }
                    .padding(horizontal = FrameSpace.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (s == selected) Icon(Icons.Outlined.Check, null, tint = Frame.colors.ink)
            }
        }
    }
}
