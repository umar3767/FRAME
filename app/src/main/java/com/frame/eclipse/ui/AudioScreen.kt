package com.frame.eclipse.ui

import android.os.Bundle
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.*
import com.frame.eclipse.R
import com.frame.eclipse.data.Media
import com.frame.eclipse.playback.AudioService
import kotlinx.coroutines.delay

@Composable
fun AudioScreen(
    item: Media,
    controller: MediaController,
    collapse: () -> Unit,
    favorite: () -> Unit,
    notify: (String) -> Unit,
    seekStep: Int = 10,
    share: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var sheet by remember { mutableStateOf("") }
    var eqRequest by remember { mutableIntStateOf(0) }
    var names by remember { mutableStateOf(listOf<String>()) }
    var status by remember { mutableIntStateOf(0) }
    var pos by remember { mutableLongStateOf(controller.currentPosition) }
    var drag by remember { mutableStateOf<Float?>(null) }
    var feedback by remember { mutableStateOf("") }
    var feedbackEpoch by remember { mutableIntStateOf(0) }
    val palette = Frame.colors
    val ink = palette.text
    val muted = palette.muted
    fun seekBy(direction: Int): Boolean {
        if (!controller.isCurrentMediaItemSeekable || item.duration <= 0) return false
        controller.seekTo((controller.currentPosition + direction * seekStep * 1000L).coerceIn(0L, item.duration))
        feedback = context.getString(if (direction < 0) R.string.seek_negative else R.string.seek_positive, seekStep)
        feedbackEpoch++
        return true
    }
    LaunchedEffect(feedbackEpoch) { if (feedback.isNotEmpty()) { delay(650); feedback = "" } }
    val listener = remember {
        object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                status++
            }
        }
    }
    DisposableEffect(controller) {
        controller.addListener(listener)
        onDispose { controller.removeListener(listener) }
    }
    LaunchedEffect(controller, item.id) {
        while (true) {
            pos = controller.currentPosition
            delay(250)
        }
    }
    fun command(name: String, args: Bundle, after: (Bundle) -> Unit = {}) {
        val result = controller.sendCustomCommand(SessionCommand(name, Bundle.EMPTY), args)
        result.addListener(
            {
                runCatching { result.get() }
                    .onSuccess {
                        if (it.resultCode == SessionResult.RESULT_SUCCESS) after(it.extras)
                        else notify(context.getString(R.string.unsupported_device))
                    }
                    .onFailure { notify(context.getString(R.string.audio_disconnected)) }
            },
            ContextCompat.getMainExecutor(context),
        )
    }
    CompositionLocalProvider(LocalContentColor provides ink) {
    Column(
        Modifier.fillMaxSize()
            
            .platinumWave(hero = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = contentGutter),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Action(
                Icons.Outlined.KeyboardArrowDown,
                context.getString(R.string.collapse_player),
                onClick = collapse,
            )
            Spacer(Modifier.weight(1f))
            Action(
                if (item.favorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                context.getString(R.string.favorites),
                tint = if (item.favorite) palette.clay else palette.text,
                onClick = favorite,
            )
            Action(Icons.Outlined.MoreVert, context.getString(R.string.file_actions)) { eqRequest++; sheet = "more" }
        }
        val coverSize = if (sheet == "more") 234.dp else 297.dp
        Spacer(Modifier.height(if (sheet == "more") 12.dp else 40.dp))
        Box(Modifier.widthIn(max = coverSize).fillMaxWidth().aspectRatio(1f)
            .clip(FrameShapes.card)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(context.getString(R.string.seek_back)) { seekBy(-1) },
                    CustomAccessibilityAction(context.getString(R.string.seek_forward)) { seekBy(1) },
                )
            }, contentAlignment = Alignment.Center) {
            Art(item, Modifier.fillMaxSize(), corner = 20.dp)
            Row(Modifier.matchParentSize()) {
                listOf(-1, 1).forEach { direction ->
                    Box(Modifier.weight(1f).fillMaxHeight().pointerInput(item.id, seekStep, controller) {
                        detectTapGestures(onDoubleTap = { seekBy(direction) })
                    })
                }
            }
            if (feedback.isNotEmpty()) Text(feedback, color = palette.onInk,
                modifier = Modifier.background(palette.ink, FrameShapes.control).padding(FrameSpace.md))
        }
        Spacer(Modifier.height(if (sheet == "more") 16.dp else 36.dp))
        Text(item.title, style = MaterialTheme.typography.headlineMedium, color = ink, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        Text(item.mime.substringAfter('/').uppercase() + " · " + bytes(item.bytes), style = MaterialTheme.typography.bodySmall, color = muted)
        Spacer(Modifier.height(64.dp))
        Timeline(
            drag ?: pos.coerceIn(0, item.duration).toFloat(),
            { drag = it },
            valueRange = 0f..item.duration.coerceAtLeast(1).toFloat(),
            onValueChangeFinished = {
                drag?.let { controller.seekTo(it.toLong()) }
                drag = null
            },
            enabled = controller.isCurrentMediaItemSeekable && item.duration > 0,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(time(drag?.toLong() ?: pos), fontSize = 12.sp, color = muted)
            Text(time(item.duration), fontSize = 12.sp, color = muted)
        }
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            key(status) {
                Action(
                    Icons.Outlined.Shuffle,
                    if (controller.shuffleModeEnabled) context.getString(R.string.shuffle_off)
                    else context.getString(R.string.shuffle_on),
                ) {
                    controller.shuffleModeEnabled = !controller.shuffleModeEnabled
                }
                Action(Icons.Outlined.SkipPrevious, context.getString(R.string.previous)) {
                    controller.seekToPrevious()
                }
                val wantsPlayback = controller.playWhenReady
                val transportLabel = context.getString(
                    if (wantsPlayback) R.string.pause_playback else R.string.play
                )
                Box(
                    Modifier.size(75.dp).clip(FrameShapes.pill).background(palette.ink)
                        .framePressable {
                            if (controller.playWhenReady) controller.pause() else controller.play()
                        }.semantics {
                            role = androidx.compose.ui.semantics.Role.Button
                            contentDescription = transportLabel
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (wantsPlayback) Icons.Outlined.Pause
                        else Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(25.dp),
                        tint = palette.onInk,
                    )
                }
                Action(
                    Icons.Outlined.SkipNext,
                    context.getString(R.string.next),
                    controller.hasNextMediaItem(),
                ) {
                    controller.seekToNextMediaItem()
                }
                Action(
                    if (controller.repeatMode == Player.REPEAT_MODE_ONE) Icons.Outlined.RepeatOne
                    else Icons.Outlined.Repeat,
                    context.getString(R.string.repeat_action),
                ) {
                    controller.repeatMode = (controller.repeatMode + 1) % 3
                    notify(
                        listOf(
                            context.getString(R.string.repeat_off),
                            context.getString(R.string.repeat_one),
                            context.getString(R.string.repeat_all),
                        )[controller.repeatMode]
                    )
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
    }
    if (sheet.isNotEmpty()) EclipseSheet(
        onDismiss = { eqRequest++; sheet = "" },
        navigateUp = if (sheet == "more") null else ({ sheet = "more" }),
    ) {
        key(sheet) {
            when (sheet) {
        "more" -> {
            Column(Modifier.fillMaxWidth().padding(horizontal = contentGutter).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    Triple(Icons.Outlined.Speed, R.string.speed, "speed"),
                    Triple(Icons.Outlined.Equalizer, R.string.equalizer, "eq"),
                    Triple(Icons.Outlined.Bedtime, R.string.sleep_timer, "timer"),
                    Triple(Icons.Outlined.QueueMusic, R.string.queue, "queue"),
                    Triple(Icons.Outlined.Share, R.string.share_file, "share"),
                    Triple(Icons.Outlined.Info, R.string.sand_details, "details"),
                ).forEach { (icon, label, key) ->
                    Row(Modifier.fillMaxWidth().clip(FrameShapes.control)
                        .semantics { contentDescription = context.getString(label) }
                        .clickable(enabled = key != "share" || share != null) {
                            when (key) {
                                "eq" -> {
                                    val request = ++eqRequest
                                    command(AudioService.EQ, Bundle()) {
                                        if (sheet == "more" && request == eqRequest) {
                                            names = it.getStringArrayList("presets").orEmpty()
                                            sheet = "eq"
                                        }
                                    }
                                }
                                "share" -> { sheet = ""; share?.invoke() }
                                else -> sheet = key
                            }
                        }.heightIn(min = 52.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(16.dp))
                        Text(context.getString(label), Modifier.weight(1f), fontSize = 15.sp)
                        if (key == "speed") Text("${controller.playbackParameters.speed}×", style = MaterialTheme.typography.bodySmall, color = muted)
                        Icon(Icons.Outlined.ChevronRight, null, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        "details" -> {
            Column(Modifier.fillMaxWidth().padding(contentGutter)) {
                Heading(context.getString(R.string.sand_details))
                Label(item.title)
                Label(item.mime.substringAfter('/').uppercase() + " · " + bytes(item.bytes), 13, true)
                Label(time(item.duration), 13, true)
            }
        }

        "speed" ->
            ChoiceRows(
                context.getString(R.string.speed),
                listOf("0.5×", "0.75×", "1.0×", "1.25×", "1.5×", "2.0×", "3.0×"),
                selected = controller.playbackParameters.speed.toString() + "×",
            ) {
                sheet = "more"
                controller.setPlaybackSpeed(it.removeSuffix("×").toFloat())
            }
        "timer" ->
            ChoiceRows(
                context.getString(R.string.sleep_timer),
                listOf(
                    context.getString(R.string.turn_off),
                    context.getString(R.string.five_minutes),
                    context.getString(R.string.fifteen_minutes),
                    context.getString(R.string.thirty_minutes),
                    context.getString(R.string.sixty_minutes),
                ),
            ) { s ->
                sheet = "more"
                command(
                    AudioService.SLEEP,
                    Bundle().apply { putInt("minutes", s.substringBefore(' ').toIntOrNull() ?: 0) },
                ) {
                    notify(
                        if (s == context.getString(R.string.turn_off))
                            context.getString(R.string.timer_off)
                        else context.getString(R.string.timer_value) + s
                    )
                }
            }
        "eq" ->
            ChoiceRows(
                context.getString(R.string.equalizer),
                listOf(context.getString(R.string.turn_off)) + names,
            ) { s ->
                sheet = "more"
                command(AudioService.EQ, Bundle().apply { putInt("preset", names.indexOf(s)) })
            }
        "queue" -> {
            val queue =
                (0 until controller.mediaItemCount).map { i ->
                    (i + 1).toString() + ". " + controller.getMediaItemAt(i).mediaMetadata.title
                }
            ChoiceRows(context.getString(R.string.queue), queue, selected = queue.getOrNull(controller.currentMediaItemIndex)) { s ->
                sheet = "more"
                controller.seekToDefaultPosition(queue.indexOf(s))
                controller.play()
            }
        }
            }
        }
    }
}
