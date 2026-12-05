package com.frame.eclipse.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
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
        quality =
            list
                .map { it.choices.map { c -> c.height }.toSet() }
                .reduce { a, b -> a intersect b }
                .maxOrNull()
        audio = quality == null && list.all { it.audio }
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
            sources = withTimeout(60000) { resolve(url) }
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
    EclipseSheet(onDismiss = close) {
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = contentGutter)
        ) {
            Heading(app.getString(R.string.download))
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
                    val image by
                        produceState<android.graphics.Bitmap?>(null, first.url) {
                            value =
                                app.covers.source(first.url) {
                                    first.preview
                                        ?: first.thumbnail?.let { link ->
                                            try {
                                                app.engine.http.open(link).use { response ->
                                                    val data =
                                                        requireNotNull(response.body).source()
                                                    if (data.request(2L * 1024 * 1024 + 1)) null
                                                    else data.readByteArray()
                                                }
                                            } catch (e: Exception) {
                                                if (e is CancellationException) throw e
                                                null
                                            }
                                        }
                                }
                        }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        image?.let { Image(it.asImageBitmap(), null, Modifier.size(80.dp, 48.dp)) }
                        Column {
                            Label(
                                if (chosen.size == 1) first.title
                                else app.getString(R.string.selected_files) + chosen.size,
                                18,
                            )
                            first.duration
                                ?.takeIf { chosen.size == 1 }
                                ?.let { Label(time(it), 13, true) }
                        }
                    }
                    val heights =
                        chosen
                            .map { s -> s.choices.map { it.height }.toSet() }
                            .reduce { a, b -> a intersect b }
                            .sortedDescending()
                    Spacer(Modifier.height(12.dp))
                    Segments(
                        listOf(
                            app.getString(R.string.video_mp4),
                            app.getString(R.string.audio_mp3),
                        ),
                        if (audio) 1 else 0,
                    ) {
                        audio = it == 1
                    }
                    if (!audio) {
                        if (chosen.any { !it.audio }) Notice(app.getString(R.string.silent_video))
                        if (heights.isEmpty()) Notice(app.getString(R.string.no_resolutions))
                        if (2160 in heights) Notice(app.getString(R.string.ultra_hd_playback))
                        heights.forEach { h ->
                            val size =
                                Rules.totalBytes(
                                    chosen.map { s -> s.choices.first { it.height == h }.bytes }
                                )
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                    selected = quality == h,
                                    role = Role.RadioButton,
                                ) {
                                    quality = h
                                },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(quality == h, null)
                                Spacer(Modifier.width(12.dp))
                                Label(h.toString() + "p", modifier = Modifier.weight(1f))
                                Label(
                                    if (size == null) app.getString(R.string.unknown_size)
                                    else "≈ " + bytes(size),
                                    12,
                                    true,
                                )
                            }
                        }
                    } else
                        Notice(
                            if (chosen.all { it.audio }) app.getString(R.string.mp3_size)
                            else app.getString(R.string.audio_unavailable)
                        )
                    Button(
                        onClick = {
                            if (!submitting) {
                                submitting = true
                                confirm(chosen, if (audio) null else quality)
                            }
                        },
                        enabled =
                            !submitting &&
                                (if (audio) chosen.all { it.audio } else quality in heights),
                        modifier =
                            Modifier.fillMaxWidth().semantics {
                                contentDescription = app.getString(R.string.confirm_download)
                            },
                        shape = radius,
                    ) {
                        Text(app.getString(R.string.download))
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
