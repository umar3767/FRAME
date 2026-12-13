package com.frame.eclipse.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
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
    items: List<Media>, url: String, change: (String) -> Unit, inspect: (String) -> Unit,
    settings: () -> Unit, library: () -> Unit, play: (Media) -> Unit, actions: (Media) -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as com.frame.eclipse.FrameApp
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var invalid by remember(url) { mutableStateOf(false) }
    fun submit(text: String) {
        invalid = runCatching { com.frame.eclipse.domain.Rules.sourceUrl(text) }.isFailure
        if (!invalid) { keyboard?.hide(); inspect(text) }
    }
    LaunchedEffect(url) {
        if (url.isNotBlank()) {
            kotlinx.coroutines.delay(300)
            invalid = runCatching { com.frame.eclipse.domain.Rules.sourceUrl(url) }.isFailure
        }
    }
    val available by produceState<Pair<Media?, List<Media>>>(null to emptyList(), items) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            fun availableFile(item: Media) = runCatching { app.media.file(item).isFile }.getOrDefault(false)
            val last = items.asSequence().filter { it.played > 0 }
                .sortedWith(compareByDescending<Media> { it.played }.thenBy { it.id }).firstOrNull(::availableFile)
            last to items.asSequence().filter(::availableFile).take(3).toList()
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().platinumWave(hero = true).padding(horizontal = contentGutter)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 100.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("FRAME", letterSpacing = 7.3.sp, fontWeight = FontWeight.Medium,
                    fontSize = 26.sp, fontFamily = FrameSans, color = Color(0xFF151517))
                Action(Icons.Outlined.Settings, context.getString(R.string.settings),
                    modifier = Modifier.clip(FrameShapes.pill).background(Frame.colors.surface), onClick = settings)
            }
            Column(Modifier.fillMaxWidth().frameSurface(RoundedCornerShape(32.dp)).padding(14.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 54.dp)
                    .clip(FrameShapes.pill).background(Frame.colors.mutedSurface)
                    .border(1.dp, Frame.colors.outline, FrameShapes.pill).padding(start = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Link, null, Modifier.size(22.dp), tint = Frame.colors.muted)
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(value = url, onValueChange = change, singleLine = true,
                        modifier = Modifier.weight(1f), cursorBrush = SolidColor(Frame.colors.ink),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Frame.colors.text),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { submit(url) }),
                        decorationBox = { field ->
                            Box {
                                if (url.isEmpty()) Label(context.getString(R.string.paste_link), 15, true)
                                field()
                            }
                        })
                    if (url.isNotEmpty()) Action(Icons.Outlined.Close, context.getString(R.string.clear_link)) { change("") }
                    Action(Icons.Outlined.ContentPaste, context.getString(R.string.paste_clipboard)) {
                        clipboard.getText()?.text?.let { text -> change(text); submit(text) }
                    }
                }
                if (invalid) Text(context.getString(R.string.single_https),
                    Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    color = Frame.colors.error, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(FrameShapes.pill)
                    .background(Brush.verticalGradient(listOf(Color(0xFF222327), Frame.colors.download)))
                    .framePressable { submit(url) }, verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.FileDownload, null, Modifier.size(22.dp), tint = Frame.colors.onDownload)
                    Spacer(Modifier.width(10.dp))
                    Text(context.getString(R.string.download), color = Frame.colors.onDownload,
                        style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        Column(Modifier.padding(horizontal = contentGutter)) {
            available.first?.let { last ->
                Box(Modifier.fillMaxWidth().aspectRatio(1.55f).clip(RoundedCornerShape(24.dp))
                    .clickable { play(last) }) {
                    Art(last, Modifier.fillMaxSize(), corner = 24.dp)
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                        0f to Color.Transparent, .35f to Color.Transparent, .74f to Color.Black.copy(alpha = .78f),
                        1f to Color.Black.copy(alpha = .90f))))
                    Box(Modifier.align(Alignment.Center).size(50.dp).clip(FrameShapes.pill)
                        .background(Color.Black.copy(alpha = .66f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.PlayArrow, context.getString(R.string.play), tint = Color.White)
                    }
                    Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp)) {
                        Text(context.getString(when {
                            last.playbackComplete && last.video -> R.string.watch_again
                            last.playbackComplete -> R.string.listen_again
                            last.video -> R.string.continue_watching
                            else -> R.string.continue_listening
                        }),
                            color = Color.White, style = MaterialTheme.typography.titleLarge)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(last.title, Modifier.weight(1f), color = Color.White, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(time(last.duration), color = Color.White, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { (last.position.toFloat() /
                            last.duration.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(4.dp), color = Color.White,
                            trackColor = Color.White.copy(alpha = .35f))
                    }
                }
            }
            if (available.second.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Section(context.getString(R.string.recent), click = library)
                available.second.forEach { item ->
                    MediaRow(item, { play(item) }) {
                        Action(Icons.Outlined.MoreVert, context.getString(R.string.file_actions)) { actions(item) }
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
    currentAudio: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val searchFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var descending by rememberSaveable { mutableStateOf(true) }
    var sortMenu by remember { mutableStateOf(false) }
    var favorites by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    fun toggle(id: String) {
        selected = ArrayList(if (id in selected) selected - id else selected + id)
    }
    androidx.activity.compose.BackHandler(selected.isNotEmpty()) { selected = arrayListOf() }
    val visible by produceState<List<Media>>(emptyList(), items, history, filter, query, sort, descending, favorites) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val order = when {
                history -> compareBy<Media> { it.played }
                sort == 1 -> compareBy<Media> { it.title.lowercase(java.util.Locale.ROOT) }
                sort == 2 -> compareBy<Media> { it.bytes }
                else -> compareBy<Media> { it.created }
            }
            val comparator = (if (history || descending) order.reversed() else order).thenBy { it.id }
            items.filter { item ->
                (!history || item.played > 0) && (!favorites || item.favorite) &&
                    item.title.contains(query.trim(), ignoreCase = true) && (filter == 0 || (filter == 1) == item.video)
            }.sortedWith(comparator)
        }
    }
    val listState = rememberLazyListState()
    var anchor by rememberSaveable { mutableStateOf<String?>(null) }
    var anchorOffset by rememberSaveable { mutableIntStateOf(0) }
    var restored by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible.isNotEmpty() && !restored) {
            val index = visible.indexOfFirst { it.id == anchor }
            if (index >= 0) listState.scrollToItem(index, anchorOffset)
            restored = true
        }
        if (items.isNotEmpty() && selected.isNotEmpty()) {
            val valid = items.mapTo(HashSet()) { it.id }
            selected = ArrayList(selected.filter { it in valid })
        }
    }
    LaunchedEffect(restored) {
        if (restored) snapshotFlow {
            listState.layoutInfo.visibleItemsInfo.firstOrNull()?.key as? String to listState.firstVisibleItemScrollOffset
        }.collect { (id, offset) ->
            if (id != null) { anchor = id; anchorOffset = offset }
        }
    }
    Column(Modifier.fillMaxSize().platinumWave(hero = false).padding(horizontal = contentGutter)) {
        Heading(
            if (selected.isNotEmpty()) context.getString(R.string.selected_count) + selected.size
            else if (history) context.getString(R.string.history)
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
                if (!history) Action(Icons.Outlined.Sort, context.getString(R.string.sort_order)) { sortMenu = true }
                Action(Icons.Outlined.MoreVert, context.getString(R.string.library_options)) { menu = true }
            }
        }
        if (menu) EclipseSheet(onDismiss = { menu = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = contentGutter).verticalScroll(rememberScrollState())) {
                Heading(context.getString(R.string.library_options))
                if (currentAudio != null) TextButton(onClick = { menu = false; currentAudio() }) {
                    Text(context.getString(R.string.current_audio))
                }
                TextButton(onClick = { menu = false; import() }) { Text(context.getString(R.string.import_action)) }
                if (!history) TextButton(onClick = { menu = false; openHistory() }) { Text(context.getString(R.string.history)) }
            }
        }
        if (sortMenu) EclipseSheet(onDismiss = { sortMenu = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = contentGutter).verticalScroll(rememberScrollState())) {
                Heading(context.getString(R.string.sort_order))
                listOf(R.string.sort_date, R.string.sort_name, R.string.sort_size).forEachIndexed { index, label ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(selected = sort == index, role = Role.RadioButton) {
                            if (sort != index) {
                                sort = index
                                descending = index != 1
                            }
                        }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = sort == index, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(context.getString(label))
                    }
                }
                Segments(listOf(context.getString(R.string.sort_ascending), context.getString(R.string.sort_descending)),
                    if (descending) 1 else 0) { descending = it == 1 }
                TextButton(onClick = { sortMenu = false }) { Text(context.getString(android.R.string.ok)) }
            }
        }
        run {
            OutlinedTextField(value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().focusRequester(searchFocus),
                shape = FrameShapes.pill, singleLine = true,
                placeholder = { Text(context.getString(R.string.search_title)) },
                leadingIcon = {
                    Action(Icons.Outlined.Search, context.getString(R.string.search)) {
                        if (query.isNotEmpty()) { query = ""; keyboard?.hide() }
                        else { searchFocus.requestFocus(); keyboard?.show() }
                    }
                }, trailingIcon = if (query.isEmpty()) null else ({
                    Action(Icons.Outlined.Close, context.getString(R.string.clear_search)) { query = "" }
                }))
            Spacer(Modifier.height(12.dp))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Segments(listOf(context.getString(R.string.all), context.getString(R.string.video),
                    context.getString(R.string.audio)), filter) { filter = it }
            }
            Action(if (favorites) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                context.getString(R.string.favorites), modifier = Modifier.semantics { this.selected = favorites }) {
                favorites = !favorites
            }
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
            LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 16.dp)) {
                items(visible, key = { it.id }) { item ->
                    val checked = item.id in selected
                    Row(Modifier.fillMaxWidth().heightIn(min = 76.dp)
                        .clip(FrameShapes.control)
                        .background(if (checked) Frame.colors.raised else Color.Transparent)
                        .combinedClickable(
                            onClick = { if (selected.isEmpty()) play(item, visible) else toggle(item.id) },
                            onLongClick = { toggle(item.id) })
                        .semantics { if (selected.isNotEmpty()) this.selected = checked }
                        .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Art(item, if (item.video) Modifier.size(64.dp, 48.dp) else Modifier.size(52.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.title, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium, color = Frame.colors.text)
                            Text(item.fileName.substringAfterLast('.').uppercase() + " · " + time(item.duration) +
                                " · " + bytes(item.bytes), style = MaterialTheme.typography.bodySmall,
                                color = Frame.colors.muted)
                        }
                        if (checked) Icon(Icons.Outlined.CheckCircle, context.getString(R.string.selected_item),
                            tint = Frame.colors.ink)
                        else if (item.favorite) Icon(Icons.Outlined.Favorite, context.getString(R.string.favorites),
                            modifier = Modifier.size(18.dp), tint = Frame.colors.muted)
                        if (selected.isEmpty())
                            Action(Icons.Outlined.MoreVert, context.getString(R.string.file_actions)) { actions(item) }
                    }
                    HorizontalDivider(color = Frame.colors.line)
                }
            }
    }
}

@Composable
fun Downloads(
    openFinished: String?,
    consumeRequest: () -> Unit,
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
    LaunchedEffect(openFinished) {
        if (openFinished != null) { tab = 1; consumeRequest() }
    }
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
