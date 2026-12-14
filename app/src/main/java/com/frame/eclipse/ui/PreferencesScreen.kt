package com.frame.eclipse.ui

import android.content.*
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import com.frame.eclipse.*
import com.frame.eclipse.R
import com.frame.eclipse.data.*
import kotlinx.coroutines.*

@Composable
fun PreferencesScreen(
    app: FrameApp,
    items: List<Media>,
    back: () -> Unit,
    notify: (String) -> Unit,
) {
    val state by
        app.prefs.values.collectAsState(
            initial = androidx.datastore.preferences.core.emptyPreferences()
        )
    val scope = rememberCoroutineScope()
    var section by rememberSaveable { mutableStateOf("") }
    var sheet by remember { mutableStateOf("") }
    var versions by remember { mutableStateOf("") }
    var cache by remember { mutableStateOf<Long?>(null) }
    var clearingCache by remember { mutableStateOf(false) }
    var free by remember { mutableLongStateOf(0) }
    var updateCheck by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var notificationsEnabled by remember { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(context) {
        notificationsEnabled = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    val licenseFiles = remember {
        mapOf(
            "AndroidX, Kotlin, OkHttp" to "Apache-2.0.txt",
            "Inter" to "Inter-OFL.txt",
            "youtubedl-android" to "youtubedl-android-GPL.txt",
            "CPython" to "CPython.txt",
            "QuickJS" to "QuickJS.txt",
            "yt-dlp" to "yt-dlp.txt",
            "FFmpeg" to "FFmpeg-LGPL-2.1.txt",
            "LAME" to "LAME-COPYING.txt",
        )
    }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null)
                scope.launch {
                    runCatching {
                            context.contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                            )
                            app.prefs.set(Preferences.destination, uri.toString())
                        }
                        .onFailure { notify(context.getString(R.string.grant_failed)) }
                }
        }
    androidx.activity.compose.BackHandler(section.isNotEmpty()) { section = "" }
    LaunchedEffect(section) {
        if (section.isEmpty() || section == context.getString(R.string.storage)) {
            val (cached, available) = withContext(Dispatchers.IO) {
                runCatching { app.covers.diskBytes() }.getOrNull() to app.filesDir.usableSpace
            }
            cache = cached
            free = available
        }
        if (section == context.getString(R.string.updates))
            versions =
                runCatching { app.engine.versions().lines().take(2).joinToString(" · ") }
                    .getOrDefault(context.getString(R.string.engine_unavailable))
    }
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = contentGutter)
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            Action(Icons.Outlined.ChevronLeft, context.getString(R.string.back)) {
                if (section.isEmpty()) back() else section = ""
            }
            Text(when (section) {
                context.getString(R.string.downloads) -> context.getString(R.string.sand_download_settings)
                context.getString(R.string.storage) -> context.getString(R.string.sand_storage)
                context.getString(R.string.player) -> context.getString(R.string.sand_playback)
                else -> section.ifEmpty { context.getString(R.string.settings) }
            }, style = MaterialTheme.typography.headlineMedium)
        }
        Spacer(Modifier.height(16.dp))
        when (section) {
            "" ->
                listOf(
                        R.string.downloads to Icons.Outlined.FileDownload,
                        R.string.storage to Icons.Outlined.Storage,
                        R.string.player to Icons.Outlined.PlayArrow,
                        R.string.appearance to Icons.Outlined.Bedtime,
                        R.string.updates to Icons.Outlined.SystemUpdate,
                        R.string.about to Icons.Outlined.Info,
                    )
                    .forEach { (title, icon) ->
                        val name = context.getString(title)
                        Box(Modifier.fillMaxWidth().frameSurface()
                            .padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { section = name },
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(icon, null, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(20.dp))
                                Text(when (title) {
                                    R.string.downloads -> context.getString(R.string.sand_download_settings)
                                    R.string.storage -> context.getString(R.string.sand_storage)
                                    R.string.player -> context.getString(R.string.sand_playback)
                                    else -> name
                                }, Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                if (title == R.string.storage && free > 0)
                                    Text(bytes(free), fontSize = 12.sp, color = colors.onSurfaceVariant)
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Outlined.ChevronRight, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
            context.getString(R.string.downloads) -> {
                SandSectionLabel(context.getString(R.string.sand_network))
                SandPreferenceCard {
                    Row(Modifier.fillMaxWidth().heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(context.getString(R.string.wifi_only), Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Switch(state[Preferences.wifi] ?: false, {
                            scope.launch {
                                app.prefs.set(Preferences.wifi, it)
                                if (!it) app.db.catalog().wakeWifi()
                                app.transfers.request(null, null, policyChanged = true)
                            }
                        })
                    }
                }
                SandDetailRow(context.getString(R.string.default_quality),
                    "${state[Preferences.preferredHeight] ?: 1080}p") { sheet = "quality" }
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(context.getString(R.string.completion_sound), Modifier.weight(1f))
                    Switch(state[Preferences.completionSound] ?: true, { enabled ->
                        scope.launch { app.prefs.set(Preferences.completionSound, enabled) }
                    })
                }
                SandDetailRow(context.getString(R.string.system_notifications),
                    context.getString(if (notificationsEnabled) R.string.enabled_value else R.string.disabled_value)) {
                    context.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName))
                }
                Spacer(Modifier.height(32.dp))
                SandSectionLabel(context.getString(R.string.sand_storage_group))
                SandDetailRow(context.getString(R.string.download_folder),
                    context.getString(if (state[Preferences.destination].isNullOrEmpty()) R.string.managed_location else R.string.selected_location)) { sheet = "dest" }
                Spacer(Modifier.height(20.dp))
                Label(context.getString(R.string.sand_destination_help), 13, true)
            }
            context.getString(R.string.player) -> {
                SandSectionLabel(context.getString(R.string.sand_controls))
                SandDetailRow(context.getString(R.string.seek_step), (state[Preferences.seek] ?: 10).toString() + context.getString(R.string.seconds_suffix)) { sheet = "seek" }
                Spacer(Modifier.height(12.dp))
                SandDetailRow(context.getString(R.string.hold_speed), (state[Preferences.hold] ?: 2f).toString() + "×") { sheet = "hold" }
                Spacer(Modifier.height(20.dp))
                Label(context.getString(R.string.sand_gesture_help), 13, true)
            }
            context.getString(R.string.appearance) -> {
                SandSectionLabel(context.getString(R.string.sand_theme))
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(context.getString(R.string.haptic_feedback), Modifier.weight(1f))
                    Switch(state[Preferences.haptics] ?: true, { enabled ->
                        scope.launch { app.prefs.set(Preferences.haptics, enabled) }
                    })
                }
                val mode = state[Preferences.theme] ?: "system"
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("system" to R.string.system_theme, "dark" to R.string.dark_theme, "light" to R.string.light_theme)
                        .forEach { (key, label) ->
                            val active = mode == key
                            val ink = colors.onSurface
                            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).frameSurface(shape = FrameShapes.control, raised = active)
                                .selectable(active, role = Role.RadioButton) { scope.launch { app.prefs.set(Preferences.theme, key) } }
                                .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(active, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = ink, unselectedColor = colors.onSurfaceVariant))
                                Spacer(Modifier.width(16.dp))
                                Text(context.getString(label), color = ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                }
                Spacer(Modifier.height(36.dp))
                SandSectionLabel(context.getString(R.string.sand_preview))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SandThemePreview(Modifier.weight(1f), false)
                    SandThemePreview(Modifier.weight(1f), true)
                }
            }
            context.getString(R.string.storage) -> {
                SandSectionLabel(context.getString(R.string.sand_device_storage))
                val mediaBytes = items.sumOf { it.bytes }.coerceAtLeast(0)
                SandPreferenceCard {
                    Text(context.getString(R.string.sand_free), fontSize = 14.sp, color = colors.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(bytes(free), fontSize = 33.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(20.dp))
                    val knownCache = cache?.coerceAtLeast(0L) ?: 0L
                    val shownTotal = (mediaBytes.toDouble() + knownCache.toDouble() + free.coerceAtLeast(0).toDouble()).coerceAtLeast(1.0)
                    Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(colors.surfaceVariant)) {
                        if (mediaBytes > 0) Box(Modifier.weight((mediaBytes / shownTotal).toFloat()).fillMaxHeight().background(colors.primary))
                        if (knownCache > 0) Box(Modifier.weight((knownCache / shownTotal).toFloat()).fillMaxHeight().background(colors.onSurfaceVariant))
                        if (free > 0) Spacer(Modifier.weight((free / shownTotal).toFloat()))
                    }
                    Spacer(Modifier.height(18.dp))
                    SandStorageRow(context.getString(R.string.library), bytes(mediaBytes))
                    HorizontalDivider(color = colors.onSurface.copy(alpha = .12f))
                    SandStorageRow(context.getString(R.string.sand_cover_cache),
                        cache?.let { bytes(it) } ?: context.getString(R.string.cache_size_unknown))
                }
                Spacer(Modifier.height(24.dp))
                OutlinedButton(onClick = { sheet = "clear-cache" }, enabled = !clearingCache,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = FrameShapes.control) {
                    Text(context.getString(R.string.clear_cache))
                }
                Spacer(Modifier.height(20.dp))
                Label(context.getString(R.string.sand_cache_help), 13, true)
            }
            context.getString(R.string.updates) -> {
                SandPreferenceCard {
                    Text("FRAME", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                    Label(BuildConfig.VERSION_NAME, 13, true)
                    Spacer(Modifier.height(12.dp))
                    Label(context.getString(R.string.frame_check_unavailable), 13, true)
                    HorizontalDivider(color = colors.onSurface.copy(alpha = .12f))
                    Spacer(Modifier.height(12.dp))
                    Text(context.getString(R.string.sand_engine), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Label(versions.ifEmpty { context.getString(R.string.checking_versions) }, 13, true)
                }
                Spacer(Modifier.height(20.dp))
                if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (updateCheck.isNotEmpty()) Notice(updateCheck)
                Button(
                    enabled = !checking,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    shape = FrameShapes.control,
                    onClick = {
                        checking = true
                        scope.launch {
                            try {
                                val latest = app.engine.latestDownloaderVersion()
                                val installed = app.engine.downloaderVersion()
                                updateCheck =
                                    context.getString(
                                        if (installed == latest) R.string.downloader_current
                                        else R.string.downloader_available,
                                        latest,
                                    )
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                updateCheck = context.getString(R.string.update_check_failed)
                            } finally {
                                checking = false
                            }
                        }
                    },
                ) {
                    Text(context.getString(R.string.check_downloader))
                }
                Spacer(Modifier.height(20.dp))
                SandDetailRow(context.getString(R.string.check_release), context.getString(R.string.sand_open_release)) {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/umar3767/FRAME/releases"),
                        )
                    )
                }
            }
            context.getString(R.string.about) -> {
                SandPreferenceCard {
                    Column(Modifier.fillMaxWidth().heightIn(min = 140.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("FRAME", fontSize = 32.sp, letterSpacing = 7.sp)
                        Spacer(Modifier.height(12.dp))
                        Label(BuildConfig.VERSION_NAME, 13, true)
                    }
                }
                Spacer(Modifier.height(28.dp))
                SandSectionLabel(context.getString(R.string.sand_licenses))
                SandPreferenceCard {
                    Text("AndroidX, Kotlin, OkHttp", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Label("Apache 2.0", 12, true)
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = colors.onSurface.copy(alpha = .12f))
                    Spacer(Modifier.height(12.dp))
                    Text("Inter", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Label("SIL Open Font License", 12, true)
                    Spacer(Modifier.height(12.dp))
                    Label(context.getString(R.string.engine_licenses), 12, true)
                }
                Spacer(Modifier.height(20.dp))
                SandDetailRow(context.getString(R.string.license_texts), context.getString(R.string.sand_view_documents)) { sheet = "licenses" }
            }
        }
    }
    when (sheet) {
        "clear-cache" -> AlertDialog(
            onDismissRequest = { sheet = "" },
            shape = FrameShapes.card,
            containerColor = colors.surface,
            title = { Text(context.getString(R.string.clear_cache)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(context.getString(R.string.sand_cache_help))
                    Text(cache?.let { context.getString(R.string.cache_clear_estimate, bytes(it)) }
                        ?: context.getString(R.string.cache_size_unknown),
                        color = colors.onSurfaceVariant)
                }
            },
            dismissButton = { TextButton(onClick = { sheet = "" }) {
                Text(context.getString(R.string.cancel))
            } },
            confirmButton = { TextButton(enabled = !clearingCache, onClick = {
                sheet = ""
                clearingCache = true
                scope.launch {
                    try {
                        val report = withContext(Dispatchers.IO) { app.covers.clearWithReport() }
                        val size = android.text.format.Formatter.formatFileSize(context, report.removedBytes)
                        notify(context.getString(if (report.failedEntries == 0) R.string.cache_removed_bytes
                            else R.string.cache_partly_cleared, size))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        notify(context.getString(R.string.cache_clear_failed))
                    } finally {
                        clearingCache = false
                    }
                    val (cached, available) = withContext(Dispatchers.IO) {
                        runCatching { app.covers.diskBytes() }.getOrNull() to app.filesDir.usableSpace
                    }
                    cache = cached
                    free = available
                }
            }) { Text(context.getString(R.string.confirm_clear_cache)) } },
        )
        "licenses" ->
            Choices(
                context.getString(R.string.license_texts),
                licenseFiles.keys.toList(),
                { sheet = "" },
            ) {
                sheet = it
            }
        in licenseFiles.keys -> {
            val filename = licenseFiles.getValue(sheet)
            val document by
                produceState("", filename) {
                    value =
                        withContext(Dispatchers.IO) {
                            context.assets.open("licenses/$filename").bufferedReader().use {
                                it.readText()
                            }
                        }
                }
            EclipseSheet(onDismiss = { sheet = "" }) {
                Column(
                    Modifier.fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(contentGutter)
                ) {
                    Heading(sheet)
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(document, fontSize = 14.sp)
                    }
                }
            }
        }
        "dest" ->
            Choices(
                context.getString(R.string.download_folder),
                listOf(
                    context.getString(R.string.app_storage),
                    context.getString(R.string.pick_folder),
                ),
                { sheet = "" },
                selected = context.getString(if (state[Preferences.destination].isNullOrEmpty()) R.string.app_storage else R.string.pick_folder),
            ) {
                if (it == context.getString(R.string.pick_folder)) picker.launch(null)
                else scope.launch { app.prefs.set(Preferences.destination, "") }
            }
        "quality" -> Choices(context.getString(R.string.default_quality),
            listOf(144, 240, 360, 480, 720, 1080, 1440, 2160).map { "${it}p" }, { sheet = "" },
            selected = "${state[Preferences.preferredHeight] ?: 1080}p") {
                scope.launch { app.prefs.set(Preferences.preferredHeight, it.removeSuffix("p").toInt()) }
            }
        "seek" ->
            Choices(
                context.getString(R.string.seek_step),
                listOf("5", "10", "15", "30"),
                { sheet = "" },
                selected = (state[Preferences.seek] ?: 10).toString(),
            ) {
                scope.launch { app.prefs.set(Preferences.seek, it.toInt()) }
            }
        "hold" ->
            Choices(
                context.getString(R.string.hold_speed),
                listOf("1.5", "2.0", "2.5", "3.0"),
                { sheet = "" },
                selected = (state[Preferences.hold] ?: 2f).toString(),
            ) {
                scope.launch { app.prefs.set(Preferences.hold, it.toFloat()) }
            }
    }
}

@Composable
private fun SandSectionLabel(label: String) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
}

@Composable
private fun SandPreferenceCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().frameSurface()
        .padding(16.dp), content = content)
}

@Composable
private fun SandDetailRow(title: String, value: String, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).frameSurface()
        .clickable(onClick = click).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 13.sp, color = colors.onSurfaceVariant)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SandStorageRow(title: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = 15.sp)
        Text(value, fontSize = 14.sp, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun SandThemePreview(modifier: Modifier, dark: Boolean) {
    val palette = if (dark) FrameDark else FrameLight
    val background = palette.bg
    val foreground = palette.text
    val panel = palette.raised
    val accent = palette.ink
    Column(modifier.height(170.dp).clip(FrameShapes.card).background(background).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        Text("FRAME", fontSize = 20.sp, color = foreground, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().height(40.dp).background(panel, RoundedCornerShape(12.dp)))
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(32.dp).background(accent, FrameShapes.control))
    }
}
