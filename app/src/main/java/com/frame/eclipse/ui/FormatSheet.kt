package com.frame.eclipse.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import com.frame.eclipse.FrameApp
import com.frame.eclipse.R
import com.frame.eclipse.acquisition.Source
import com.frame.eclipse.domain.Rules
import kotlinx.coroutines.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormatSheet(
    app: FrameApp,
    url: String,
    close: () -> Unit,
    resolve: suspend (String) -> List<Source> = app.engine::inspect,
    preferredAudio: Boolean? = null,
    preferredHeight: Int = 1080,
    confirm: (List<Source>, Int?) -> Unit,
) {
    var sources by remember(url) { mutableStateOf(emptyList<Source>()) }
    var chosen by remember(url) { mutableStateOf(emptyList<Source>()) }
    var selected by remember(url) { mutableStateOf(emptySet<String>()) }
    var processing by remember(url) { mutableStateOf(true) }
    var error by remember(url) { mutableStateOf("") }
    var sequence by remember(url) { mutableIntStateOf(0) }
    var audio by remember(url) { mutableStateOf(false) }
    var quality by remember(url) { mutableStateOf<Int?>(null) }
    var submitting by remember(url) { mutableStateOf(false) }
    var playlist by remember(url) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun apply(list: List<Source>) {
        require(list.isNotEmpty())
        chosen = list
        val common = list.map { item -> item.choices.map { it.height }.toSet() }.reduce { a, b -> a intersect b }
        quality = com.frame.eclipse.acquisition.StreamFormat.defaultTier(common, preferredHeight)
        audio = (preferredAudio == true || common.isEmpty()) && list.all { it.audio }
    }
    LaunchedEffect(url, sequence) {
        processing = true
        error = ""
        sources = emptyList()
        chosen = emptyList()
        selected = emptySet()
        quality = null
        audio = false
        playlist = false
        submitting = false
        try {
            sources = withTimeout(60000) { resolve(url) }.distinctBy { it.url }
            if (sources.isEmpty())
                throw com.frame.eclipse.acquisition.SourceUnavailable(R.string.no_formats, app)
            playlist =
                sources.size > 1 ||
                    sources.singleOrNull()?.let {
                        it.choices.isEmpty() && !it.audio && it.url != url
                    } == true
            if (!playlist) apply(sources)
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            error = app.getString(R.string.timeout)
        } catch (e: Exception) {
            error =
                app.getString(
                    (e as? com.frame.eclipse.acquisition.SourceUnavailable)?.resource
                        ?: R.string.formats_failed
                )
        } finally {
            processing = false
        }
    }
    val heights = remember(chosen) {
        chosen.map { item -> item.choices.map { it.height }.toSet() }
            .reduceOrNull { a, b -> a intersect b }.orEmpty().sortedDescending()
    }
    EclipseSheet(onDismiss = close) {
        Row(Modifier.fillMaxWidth().padding(horizontal = contentGutter),
            verticalAlignment = Alignment.CenterVertically) {
            Text(app.getString(R.string.download), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Action(Icons.Outlined.Close, app.getString(R.string.close_panel), onClick = close)
        }
        Column(
            Modifier.fillMaxWidth().weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = contentGutter)
        ) {
            when {
                processing -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Notice(app.getString(R.string.metadata_loading))
                }
                error.isNotEmpty() -> {
                    Notice(error)
                    Notice(app.getString(R.string.source_help))
                    TextButton(onClick = { sequence++ }) { Text(app.getString(R.string.retry)) }
                    TextButton(onClick = close) { Text(app.getString(R.string.change_link)) }
                }
                playlist && chosen.isEmpty() -> {
                    sources.forEach { s ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                                value = s.url in selected,
                                role = Role.Checkbox,
                            ) { checked ->
                                selected = if (checked) selected + s.url else selected - s.url
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(s.url in selected, null)
                            Spacer(Modifier.width(12.dp))
                            Label(s.title)
                        }
                    }
                    Button(
                        enabled = selected.isNotEmpty(),
                        onClick = {
                            scope.launch {
                                processing = true
                                try {
                                    apply(
                                        sources
                                            .filter { it.url in selected }
                                            .map { withTimeout(60000) { resolve(it.url).single() } }
                                    )
                                } catch (e: Exception) {
                                    if (
                                        e is CancellationException &&
                                            e !is TimeoutCancellationException
                                    )
                                        throw e
                                    error =
                                        app.getString(
                                            (e as? com.frame.eclipse.acquisition.SourceUnavailable)
                                                ?.resource ?: R.string.selected_formats_failed
                                        )
                                } finally {
                                    processing = false
                                }
                            }
                        },
                    ) {
                        Text(app.getString(R.string.select_format))
                    }
                }
                chosen.isNotEmpty() -> {
                    val first = chosen.first()
                    if (chosen.size == 1) key(first.url) {
                        val image by
                        produceState<android.graphics.Bitmap?>(null, first.url) {
                            value =
                                app.covers.source(first.url) {
                                    first.preview
                                        ?: first.thumbnail?.let { link ->
                                            try {
                                                app.engine.http.cancellable { http ->
                                                    http.open(link).use { response ->
                                                        val data = requireNotNull(response.body).source()
                                                        if (data.request(2L * 1024 * 1024 + 1)) null else data.readByteArray()
                                                    }
                                                }
                                            } catch (e: Exception) {
                                                if (e is CancellationException) throw e
                                                null
                                            }
                                        }
                                }
                        }
                        image?.let { bitmap ->
                            Image(bitmap.asImageBitmap(), null,
                                Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp))
                                    .background(Frame.colors.mutedSurface),
                                contentScale = if (bitmap.height > bitmap.width) ContentScale.Fit else ContentScale.Crop)
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                    Label(if (chosen.size == 1) first.title else app.getString(R.string.selected_files) + chosen.size, 16)
                    if (chosen.size == 1) first.duration?.let { Label(time(it), 13, true) }
                    Spacer(Modifier.height(24.dp))
                    Text(app.getString(R.string.sand_format), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    val hasAudio = chosen.all { it.audio }
                    if (heights.isNotEmpty() && hasAudio) {
                        Segments(listOf(app.getString(R.string.video_mp4), app.getString(R.string.audio_mp3)),
                            if (audio) 1 else 0) { audio = it == 1 }
                    } else if (hasAudio || heights.isNotEmpty()) {
                        Label(app.getString(if (hasAudio) R.string.audio_mp3 else R.string.video_mp4))
                    }
                    if (!audio) {
                        if (chosen.any { !it.audio }) Notice(app.getString(R.string.silent_video))
                        if (heights.isEmpty()) Notice(app.getString(R.string.no_resolutions))
                        if (2160 in heights) Notice(app.getString(R.string.ultra_hd_playback))
                        Spacer(Modifier.height(20.dp))
                        Text(app.getString(R.string.sand_quality), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(8.dp))
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val columns = if (maxWidth < 320.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f) 2 else 3
                            Column {
                                heights.chunked(columns).forEach { row ->
                                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row.forEach { h ->
                                            val active = quality == h
                                            val palette = Frame.colors
                                            Column(Modifier.weight(1f).heightIn(min = 56.dp).clip(FrameShapes.control)
                                                .background(if (active) palette.ink else palette.surface)
                                                .border(1.dp, if (active) palette.ink else palette.outline, FrameShapes.control)
                                                .selectable(active, role = Role.RadioButton) { quality = h }
                                                .padding(vertical = 8.dp, horizontal = 2.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center) {
                                                val labels = chosen.map { item -> item.choices.single { it.height == h }.label }.distinct()
                                                val label = labels.joinToString(" / ")
                                                Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                                                    color = if (active) palette.onInk else palette.text)
                                                val tag = when (h) { 2160 -> "4K"; 1080 -> "Full HD"; 720 -> "HD"; 480 -> "SD"; else -> "" }
                                                if (tag.isNotEmpty() && labels.singleOrNull() == "${h}p") Text(tag, fontSize = 12.sp,
                                                    color = if (active) palette.onInk else palette.muted)
                                            }
                                        }
                                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                        quality?.takeIf { it in heights }?.let { tier ->
                            val sizes = chosen.map { it.choices.first { choice -> choice.height == tier }.bytes }
                            val unknown = sizes.count { it == null }
                            val known = Rules.totalBytes(sizes.filterNotNull())
                            Notice(when {
                                known == null || unknown == sizes.size -> app.getString(R.string.unknown_size)
                                unknown > 0 -> app.getString(R.string.partial_size, bytes(known), unknown)
                                else -> "≈ " + bytes(known)
                            })
                        }
                    } else
                        Notice(
                            if (chosen.all { it.audio }) app.getString(R.string.mp3_size)
                            else app.getString(R.string.audio_unavailable)
                        )
                    Spacer(Modifier.height(16.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (chosen.isNotEmpty() && !processing && error.isEmpty()) {
            Button(onClick = {
                if (!submitting) {
                    submitting = true
                    confirm(chosen, if (audio) null else quality)
                }
            }, enabled = !submitting && (if (audio) chosen.all { it.audio } else quality in heights),
                modifier = Modifier.fillMaxWidth().padding(start = contentGutter, end = contentGutter, bottom = 12.dp)
                    .heightIn(min = 54.dp).semantics { contentDescription = app.getString(R.string.confirm_download) },
                shape = FrameShapes.pill) {
                Text(app.getString(if (audio) R.string.download_mp3 else R.string.download_mp4))
            }
        }
    }
}
