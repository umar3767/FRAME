package com.frame.eclipse.ui

import android.content.*
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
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
    var cache by remember { mutableLongStateOf(0) }
    var free by remember { mutableLongStateOf(0) }
    var updateCheck by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    val context = LocalContext.current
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
        if (section == context.getString(R.string.storage))
            withContext(Dispatchers.IO) {
                cache = app.covers.diskBytes()
                free = app.filesDir.usableSpace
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
            Text(section.ifEmpty { context.getString(R.string.settings) },
                fontSize = 27.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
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
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(sandPanel())
                            .border(1.dp, colors.onSurface.copy(alpha = .06f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Section(name, icon) { section = name }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
            context.getString(R.string.downloads) -> {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Label(context.getString(R.string.wifi_only))
                    Switch(
                        state[Preferences.wifi] ?: false,
                        {
                            scope.launch {
                                app.prefs.set(Preferences.wifi, it)
                                if (!it && app.db.catalog().wakeWifi() > 0)
                                    com.frame.eclipse.acquisition.TransferService.start(context)
                            }
                        },
                    )
                }
                Section(context.getString(R.string.download_folder)) { sheet = "dest" }
                Notice(
                    if (state[Preferences.destination].isNullOrEmpty())
                        context.getString(R.string.managed_location)
                    else context.getString(R.string.selected_location)
                )
            }
            context.getString(R.string.player) -> {
                Section(
                    context.getString(R.string.seek_value) +
                        (state[Preferences.seek] ?: 10) +
                        context.getString(R.string.seconds_suffix)
                ) {
                    sheet = "seek"
                }
                Section(
                    context.getString(R.string.hold_value) + (state[Preferences.hold] ?: 2f) + "×"
                ) {
                    sheet = "hold"
                }
            }
            context.getString(R.string.appearance) ->
                Segments(
                    listOf(
                        context.getString(R.string.system_theme),
                        context.getString(R.string.dark_theme),
                        context.getString(R.string.light_theme),
                    ),
                    listOf("system", "dark", "light")
                        .indexOf(state[Preferences.theme] ?: "system")
                        .coerceAtLeast(0),
                ) {
                    scope.launch {
                        app.prefs.set(Preferences.theme, listOf("system", "dark", "light")[it])
                    }
                }
            context.getString(R.string.storage) -> {
                Notice(context.getString(R.string.library_usage) + bytes(items.sumOf { it.bytes }))
                Notice(context.getString(R.string.cache_usage) + bytes(cache))
                Notice(context.getString(R.string.free_space) + bytes(free))
                Section(context.getString(R.string.clear_cache)) {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            app.covers.clear()
                            cache = app.covers.diskBytes()
                        }
                        notify(context.getString(R.string.cache_cleared))
                    }
                }
            }
            context.getString(R.string.updates) -> {
                Notice("FRAME " + BuildConfig.VERSION_NAME)
                Notice(versions.ifEmpty { context.getString(R.string.checking_versions) })
                if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (updateCheck.isNotEmpty()) Notice(updateCheck)
                TextButton(
                    enabled = !checking,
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
                Section(context.getString(R.string.check_release)) {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/umar3767/FRAME/releases"),
                        )
                    )
                }
            }
            context.getString(R.string.about) -> {
                Notice("FRAME " + BuildConfig.VERSION_NAME)
                Notice("AndroidX, Kotlin, OkHttp · Apache 2.0")
                Notice("Inter · SIL Open Font License")
                Notice(context.getString(R.string.engine_licenses))
                Section(context.getString(R.string.license_texts)) { sheet = "licenses" }
            }
        }
    }
    when (sheet) {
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
            ) {
                if (it == context.getString(R.string.pick_folder)) picker.launch(null)
                else scope.launch { app.prefs.set(Preferences.destination, "") }
            }
        "seek" ->
            Choices(
                context.getString(R.string.seek_step),
                listOf("5", "10", "15", "30"),
                { sheet = "" },
            ) {
                scope.launch { app.prefs.set(Preferences.seek, it.toInt()) }
            }
        "hold" ->
            Choices(
                context.getString(R.string.hold_speed),
                listOf("1.5", "2.0", "2.5", "3.0"),
                { sheet = "" },
            ) {
                scope.launch { app.prefs.set(Preferences.hold, it.toFloat()) }
            }
    }
}
