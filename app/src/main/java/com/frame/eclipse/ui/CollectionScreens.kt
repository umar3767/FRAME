package com.frame.eclipse.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import com.frame.eclipse.R
import com.frame.eclipse.data.*

@Composable
fun Home(
    items: List<Media>,
    url: String,
    change: (String) -> Unit,
    resolve: () -> Unit,
    settings: () -> Unit,
    library: () -> Unit,
    history: () -> Unit,
    play: (Media) -> Unit,
    actions: (Media) -> Unit,
    quick: (Int) -> Unit = { resolve() },
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val linkFocus = remember { FocusRequester() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(230.dp)) {
            if (sandLight) {
                // Exact isolated Figma artwork, not a screenshot of the application.
                val relief = remember(context.resources) {
                    context.resources.openRawResource(R.raw.sand_brand_relief)
                        .bufferedReader().use { reader ->
                            val bytes = android.util.Base64.decode(reader.readText(), android.util.Base64.DEFAULT)
                            requireNotNull(android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
                                .asImageBitmap()
                        }
                }
                Image(
                    relief, contentDescription = null,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = 50.dp)
                        .fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true)
                        .height(maxWidth * (230f / 393f)),
                    contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
                )
            } else Arc(Modifier.fillMaxSize())
            Column(
                Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 30.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    "FRAME",
                    letterSpacing = 7.sp,
                    fontWeight = FontWeight.Medium,
                    fontSize = 29.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    context.getString(R.string.tagline),
                    fontSize = 10.sp,
                    letterSpacing = 2.4.sp,
                    color = colors.onSurfaceVariant,
                )
                
            }
            Box(Modifier.align(Alignment.TopEnd).padding(top = 20.dp, end = 20.dp).clip(FrameShapes.control).background(Frame.colors.raised)) {
                Action(
                    Icons.Outlined.GridView,
                    context.getString(R.string.settings),
                    onClick = settings,
                )
            }
        }
        Column(Modifier.padding(horizontal = contentGutter)) {
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .frameSurface(shape = FrameShapes.control)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Action(Icons.Outlined.Link, context.getString(R.string.paste_clipboard)) {
                    clipboard.getText()?.text?.let(change)
                }
                BasicTextField(
                    url,
                    change,
                    Modifier.weight(1f).focusRequester(linkFocus),
                    singleLine = true,
                    cursorBrush = SolidColor(colors.primary),
                    textStyle = TextStyle(color = colors.onSurface, fontSize = 15.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions =
                        KeyboardActions(
                            onGo = {
                                keyboard?.hide()
                                if (url.isNotBlank()) resolve()
                            }
                        ),
                    decorationBox = { field ->
                        Box {
                            if (url.isEmpty())
                                Label(context.getString(R.string.paste_link), 15, true)
                            field()
                        }
                    },
                )
                Box(Modifier.size(48.dp).clip(FrameShapes.control).background(if (url.isNotBlank()) Frame.colors.ink else Frame.colors.raised)) {
                    IconButton(enabled = url.isNotBlank(), onClick = {
                        keyboard?.hide()
                        resolve()
                    }) { Icon(Icons.Outlined.ChevronRight, context.getString(R.string.select_format), tint = if (url.isNotBlank()) Frame.colors.onInk else Frame.colors.muted) }
                }
            }
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Icons.Outlined.PlayArrow to R.string.video,
                    Icons.Outlined.MusicNote to R.string.audio,
                    Icons.Outlined.Layers to R.string.sand_playlist,
                    Icons.Outlined.HighQuality to R.string.sand_quality,
                ).forEachIndexed { index, (icon, label) ->
                    Column(
                        Modifier.weight(1f).heightIn(min = 92.dp)
                            .frameSurface()
                            .clickable {
                                if (url.isBlank()) {
                                    linkFocus.requestFocus()
                                    keyboard?.show()
                                } else {
                                    keyboard?.hide()
                                    quick(index)
                                }
                            }.padding(horizontal = 2.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(icon, null, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(context.getString(label), style = MaterialTheme.typography.bodySmall,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Section(context.getString(R.string.continue_watching), click = history)
            val last = items.filter { it.played > 0 }.maxByOrNull { it.played }
            if (last == null) Notice(context.getString(R.string.continue_empty))
            else
                Box(
                    Modifier.fillMaxWidth()
                        .aspectRatio(353f / 214f)
                        .clip(FrameShapes.card)
                        .clickable { play(last) }
                ) {
                    Art(last, Modifier.fillMaxSize(), corner = 20.dp)
                    Box(
                        Modifier.fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = .86f))
                                )
                            )
                    )
                    Icon(
                        Icons.Outlined.PlayCircleOutline,
                        context.getString(R.string.continue_action),
                        Modifier.size(44.dp).align(Alignment.Center),
                        tint = Color.White,
                    )
                    Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                        Text(last.title, color = Color.White, maxLines = 2)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val format =
                                if (last.video && last.height > 0) "${last.height}p"
                                else last.fileName.substringAfterLast('.').uppercase()
                            Text(
                                format + " · " + bytes(last.bytes),
                                color = Color.LightGray,
                                fontSize = 12.sp,
                            )
                            Text(time(last.duration), color = Color.LightGray, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = {
                                (last.position.toFloat() / last.duration.coerceAtLeast(1)).coerceIn(
                                    0f,
                                    1f,
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                            color = Frame.colors.clay,
                            trackColor = Frame.colors.line,
                        )
                    }
                }
            Spacer(Modifier.height(24.dp))
            Section(context.getString(R.string.recent), click = library)
            if (items.isEmpty()) Notice(context.getString(R.string.library_empty))
            items.take(2).forEach { item ->
                MediaRow(item, { play(item) }) {
                    Action(Icons.Outlined.MoreVert, context.getString(R.string.file_actions)) {
                        actions(item)
                    }
                }
            }
        }
    }
}

@Composable
fun Section(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    click: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = click),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
        }
        Text(title, Modifier.weight(1f), style = if (icon == null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
        Icon(Icons.Outlined.ChevronRight, null, tint = colors.onSurfaceVariant)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Library(
    items: List<Media>,
    history: Boolean,
    play: (Media, List<Media>) -> Unit,
    actions: (Media) -> Unit,
    import: () -> Unit,
    openHistory: () -> Unit,
    delete: (List<Media>) -> Unit,
) {
    val context = LocalContext.current
    var search by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var favorites by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    fun toggle(id: String) {
        selected = ArrayList(if (id in selected) selected - id else selected + id)
    }
    androidx.activity.compose.BackHandler(selected.isNotEmpty()) { selected = arrayListOf() }
    val visible =
        remember(items, history, filter, query, sort, favorites) {
            items
                .filter {
                    (!history || it.played > 0) &&
                        (!favorites || it.favorite) &&
                        it.title.contains(query, true) &&
                        (filter == 0 || (filter == 1) == it.video)
                }
                .let { list ->
                    when {
                        history -> list.sortedByDescending { it.played }
                        sort == 1 -> list.sortedBy { it.title.lowercase() }
                        sort == 2 -> list.sortedByDescending { it.bytes }
                        else -> list
                    }
                }
        }
    Column(Modifier.fillMaxSize().padding(horizontal = contentGutter)) {
        Heading(
            if (selected.isNotEmpty()) context.getString(R.string.selected_count) + selected.size
            else if (history) context.getString(R.string.history)
            else if (favorites) context.getString(R.string.favorites)
            else context.getString(R.string.library)
        ) {
            if (selected.isNotEmpty()) {
                Action(Icons.Outlined.Delete, context.getString(R.string.delete_selected)) {
                    delete(items.filter { it.id in selected })
                    selected = arrayListOf()
                }
                Action(Icons.Outlined.Close, context.getString(R.string.clear_selection)) {
                    selected = arrayListOf()
                }
            } else {
                Action(Icons.Outlined.Search, context.getString(R.string.search)) {
                    search = !search
                    if (!search) query = ""
                }
                Box {
                    Action(Icons.Outlined.MoreVert, context.getString(R.string.library_options)) {
                        menu = true
                    }
                    if (menu) EclipseSheet(onDismiss = { menu = false }) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = contentGutter).verticalScroll(rememberScrollState())) {
                        Text(context.getString(R.string.library_options), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = FrameSpace.lg))
                        listOf(
                                context.getString(R.string.import_action),
                                context.getString(R.string.favorites),
                                context.getString(R.string.sort_date),
                                context.getString(R.string.sort_name),
                                context.getString(R.string.sort_size),
                                context.getString(R.string.history),
                            )
                            .forEachIndexed { i, s ->
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        .framePressable {
                                            menu = false
                                            when (i) {
                                                0 -> import()
                                                1 -> favorites = !favorites
                                                5 -> openHistory()
                                                else -> sort = i - 2
                                            }
                                        }.padding(horizontal = FrameSpace.md),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(s, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                    if ((i == 1 && favorites) || i == sort + 2)
                                        Icon(Icons.Outlined.Check, null, tint = Frame.colors.ink)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (search)
            OutlinedTextField(
                query,
                { query = it },
                Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(context.getString(R.string.search_title)) },
            )
        Segments(
            listOf(
                context.getString(R.string.all),
                context.getString(R.string.video),
                context.getString(R.string.audio),
            ),
            filter,
        ) {
            filter = it
        }
        Spacer(Modifier.height(12.dp))
        if (visible.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(top = FrameSpace.xxl).frameSurface()
                    .heightIn(min = 216.dp).padding(FrameSpace.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(if (items.isEmpty()) Icons.Outlined.FolderOpen else Icons.Outlined.Search,
                    null, tint = Frame.colors.muted, modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(FrameSpace.lg))
                Text(
                    if (items.isEmpty()) context.getString(R.string.library_empty)
                    else if (history) context.getString(R.string.history_empty)
                    else context.getString(R.string.no_results),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                if (items.isEmpty()) {
                    Spacer(Modifier.height(FrameSpace.lg))
                    TextButton(onClick = import, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .frameSurface(shape = FrameShapes.control, raised = true, hairline = false)) {
                        Text(context.getString(R.string.import_file))
                    }
                }
            }
        } else
            LazyVerticalGrid(
                GridCells.Fixed(if (LocalDensity.current.fontScale > 1.3f) 1 else 2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(visible, key = { it.id }) { item ->
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(171f / 220f)
                            .clip(FrameShapes.card)
                            .combinedClickable(
                                onClick = { if (selected.isEmpty()) play(item, visible) else toggle(item.id) },
                                onLongClick = { toggle(item.id) },
                            )
                    ) {
                        Art(item, Modifier.fillMaxSize(), corner = 20.dp)
                        Box(Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0xe6201912)))
                        ))
                        if (item.id in selected) {
                            Icon(Icons.Outlined.CheckCircle, context.getString(R.string.media_selected),
                                Modifier.align(Alignment.TopEnd).padding(12.dp).size(24.dp), tint = Color(0xfffff9f2))
                        } else {
                            IconButton(onClick = { actions(item) }, modifier = Modifier.align(Alignment.TopEnd).size(48.dp)) {
                                Icon(Icons.Outlined.MoreVert, context.getString(R.string.file_actions), tint = Color(0xfffff9f2))
                            }
                        }
                        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                            Text(item.title, color = Color(0xfffff9f2), fontSize = 15.sp,
                                fontWeight = FontWeight.Medium, maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Text(item.fileName.substringAfterLast('.').uppercase() + " · " + time(item.duration),
                                color = FrameLight.onInk, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                    }
                }
            }
    }
}

@Composable
fun Downloads(
    jobs: List<JobRow>,
    media: List<Media>,
    recoverable: List<String>,
    recover: (JobRow) -> Unit,
    open: (String) -> Unit,
    cancel: (JobRow) -> Unit,
    pause: (JobRow) -> Unit,
    retry: (JobRow) -> Unit,
) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val byId = remember(media) { media.associateBy { it.id } }
    val visible = jobs.filter { (it.stage == Stage.COMPLETE) == (tab == 1) }
    Column(Modifier.fillMaxSize().padding(horizontal = contentGutter)) {
        Heading(context.getString(R.string.downloads))
        Segments(
            listOf(context.getString(R.string.active), context.getString(R.string.finished)),
            tab,
        ) {
            tab = it
        }
        if (visible.isEmpty())
            Column(
                Modifier.fillMaxWidth().padding(top = FrameSpace.xxl).frameSurface()
                    .heightIn(min = 216.dp).padding(FrameSpace.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Outlined.FileDownload, null, tint = Frame.colors.muted, modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(FrameSpace.lg))
                Text(if (tab == 0) context.getString(R.string.no_active)
                    else context.getString(R.string.no_finished),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        LazyColumn {
            items(visible, key = { it.id }) { job ->
                Column(Modifier.fillMaxWidth().padding(vertical = FrameSpace.sm).frameSurface().padding(FrameSpace.md)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val local = byId[job.id] ?: byId[job.source.removePrefix("media:")]
                        val coverSize = Modifier.size(76.dp)
                        if (local != null) Art(local, coverSize)
                        else {
                            val app = context.applicationContext as com.frame.eclipse.FrameApp
                            val cover by
                                produceState<android.graphics.Bitmap?>(null, job.source) {
                                    value = app.covers.source(job.source)
                                }
                            Box(
                                coverSize.clip(radius).background(colors.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                val bitmap = cover
                                if (bitmap != null)
                                    Image(
                                        bitmap.asImageBitmap(),
                                        null,
                                        Modifier.fillMaxSize(),
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    )
                                else
                                    Icon(
                                        if (job.kind == "MP3") Icons.Outlined.MusicNote
                                        else Icons.Outlined.Movie,
                                        null,
                                        tint = colors.onSurfaceVariant,
                                    )
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Label(job.title)
                            Label(job.problem ?: stageText(context, job.stage), 13, true)
                            val markerColor = when (job.stage) {
                                Stage.DOWNLOADING, Stage.PAUSED -> Frame.colors.clay
                                Stage.COMPLETE -> Frame.colors.success
                                Stage.FAILED, Stage.INTERRUPTED -> Frame.colors.error
                                else -> Frame.colors.muted
                            }
                            val markerAlpha = if (job.stage == Stage.DOWNLOADING) rememberPulseAlpha() else 1f
                            Spacer(Modifier.height(FrameSpace.xs))
                            Box(Modifier.size(8.dp).background(markerColor.copy(alpha = markerAlpha), FrameShapes.pill))
                        }
                        if (job.stage == Stage.DOWNLOADING && job.resumable)
                            Action(Icons.Outlined.Pause, context.getString(R.string.pause_action)) {
                                pause(job)
                            }
                        when (job.stage) {
                            Stage.COMPLETE ->
                                Action(
                                    Icons.Outlined.PlayArrow,
                                    context.getString(R.string.open_file),
                                ) {
                                    open(job.id)
                                }
                            Stage.FAILED,

                            Stage.INTERRUPTED,
                            Stage.NEEDS_SOURCE,
                            Stage.WAITING_STORAGE,
                            Stage.WAITING_NETWORK,
                            Stage.WAITING_WIFI -> {
                                Action(
                                    Icons.Outlined.Refresh,
                                    context.getString(R.string.restart),
                                ) {
                                    retry(job)
                                }
                                if (!job.commitDecided) {
                                    Action(Icons.Outlined.Close, context.getString(R.string.cancel_download)) { cancel(job) }
                                }
                            }
                            Stage.PAUSED -> {
                                Action(
                                    Icons.Outlined.PlayArrow,
                                    context.getString(R.string.resume_download),
                                ) {
                                    retry(job)
                                }
                                Action(
                                    Icons.Outlined.Close,
                                    context.getString(R.string.cancel_download),
                                ) {
                                    cancel(job)
                                }
                            }
                            Stage.CANCELLED -> Unit
                            Stage.PUBLISHING -> if (!job.commitDecided) {
                                Action(Icons.Outlined.Close, context.getString(R.string.cancel_download)) {
                                    cancel(job)
                                }
                            } else Unit
                            else ->
                                Action(
                                    Icons.Outlined.Close,
                                    context.getString(R.string.cancel_download),
                                ) {
                                    cancel(job)
                                }
                        }
                    }
                    if (job.id in recoverable) {
                        TextButton(onClick = { recover(job) }) { Text(context.getString(R.string.recover_local)) }
                    }
                    if (job.stage == Stage.DOWNLOADING) {
                        val total = job.total
                        if (total != null && total > 0)
                            key(job.attempt) {
                                val fraction = (job.bytes.toFloat() / total).coerceIn(0f, .99f)
                                val shown by
                                    androidx.compose.animation.core.animateFloatAsState(
                                        fraction,
                                        androidx.compose.animation.core.tween(
                                            Motion.pressUp,
                                            easing = easing,
                                        ),
                                        label = "bytes",
                                    )
                                LinearProgressIndicator(
                                    progress = { shown },
                                    modifier = Modifier.fillMaxWidth().height(4.dp),
                                    color = Frame.colors.clay,
                                    trackColor = Frame.colors.line,
                                )
                                Label(
                                    java.text.NumberFormat.getPercentInstance()
                                        .format(fraction.toDouble()),
                                    12,
                                    true,
                                )
                            }
                        else LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp), color = Frame.colors.clay, trackColor = Frame.colors.line)
                        val speed = job.speed ?: 0
                        Label(
                            bytes(job.bytes) +
                                (if (total != null) " / " + bytes(total) else "") +
                                (if (speed > 0)
                                    " · " + bytes(speed) + context.getString(R.string.per_second)
                                else "") +
                                (if (total != null && speed > 0)
                                    " · " +
                                        time((total - job.bytes).coerceAtLeast(0) / speed * 1000)
                                else ""),
                            12,
                            true,
                        )
                    }
                }
            }
        }
    }
}

fun stageText(context: android.content.Context, stage: Stage) =
    when (stage) {
        Stage.PAUSED -> context.getString(R.string.paused)
        Stage.QUEUED -> context.getString(R.string.queued)
        Stage.RESOLVING -> context.getString(R.string.resolving)
        Stage.DOWNLOADING -> context.getString(R.string.downloading)
        Stage.PROCESSING -> context.getString(R.string.processing)
        Stage.VERIFYING -> context.getString(R.string.verifying)
        Stage.PUBLISHING -> context.getString(R.string.publishing)
        Stage.COMPLETE -> context.getString(R.string.complete)
        Stage.CANCELLED -> context.getString(R.string.cancelled)
        Stage.INTERRUPTED -> context.getString(R.string.interrupted)
        Stage.WAITING_NETWORK -> context.getString(R.string.waiting_network)
        Stage.NEEDS_SOURCE -> context.getString(R.string.needs_source)
        Stage.WAITING_STORAGE -> context.getString(R.string.waiting_storage)
        Stage.WAITING_WIFI -> context.getString(R.string.waiting_wifi)
        Stage.FAILED -> context.getString(R.string.failed)
    }
