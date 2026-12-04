package com.frame.eclipse.ui

import android.content.*
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import com.frame.eclipse.*
import com.frame.eclipse.data.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File

@Composable fun PreferencesScreen(app: FrameApp, items: List<Media>, back: ()->Unit, notify: (String)->Unit) {
    val state by app.prefs.values.collectAsState(initial=androidx.datastore.preferences.core.emptyPreferences())
    val scope=rememberCoroutineScope()
    var section by rememberSaveable {mutableStateOf("")};var sheet by remember {mutableStateOf("")}
    var versions by remember {mutableStateOf("")};var cache by remember {mutableLongStateOf(0)}
    var free by remember {mutableLongStateOf(0)}
    val context=LocalContext.current
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {uri->
        if(uri!=null) scope.launch {
            runCatching {context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                app.prefs.set(Preferences.destination,uri.toString())}.onFailure {notify("Не удалось сохранить доступ к папке")}
        }
    }
    androidx.activity.compose.BackHandler(section.isNotEmpty()){section=""}
    LaunchedEffect(section) {
        if(section=="Память") withContext(Dispatchers.IO){cache=app.cacheDir.walkTopDown().filter {it.isFile}.sumOf {it.length()};free=app.filesDir.usableSpace}
        if(section=="Обновления") versions=runCatching {app.engine.versions().lines().take(2).joinToString(" · ")}.getOrDefault("Движок недоступен")
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp)) {
        Heading(section.ifEmpty {"Настройки"}) {Action(Icons.Outlined.Close,"Назад"){if(section.isEmpty())back() else section=""}}
        when(section) {
            "" -> listOf("Загрузки","Плеер","Внешний вид","Память","Обновления","О приложении").forEach {s->Section(s){section=s}}
            "Загрузки" -> {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    Label("Только Wi-Fi");Switch(state[Preferences.wifi] ?: false,{scope.launch {app.prefs.set(Preferences.wifi,it)
                        if (!it && app.db.catalog().wakeWifi()>0) com.frame.eclipse.acquisition.TransferService.start(context)}})
                }
                Section("Папка загрузки"){sheet="dest"}
                Notice(if(state[Preferences.destination].isNullOrEmpty()) "В памяти приложения" else "Копировать в выбранную папку")
            }
            "Плеер"->{Section("Шаг перемотки · "+(state[Preferences.seek] ?: 10)+" с"){sheet="seek"}
                Section("Скорость удержания · "+(state[Preferences.hold] ?: 2f)+"×"){sheet="hold"}}
            "Внешний вид" -> Segments(listOf("Система","Тёмная","Светлая"),listOf("system","dark","light").indexOf(state[Preferences.theme] ?: "system").coerceAtLeast(0)) {
                scope.launch {app.prefs.set(Preferences.theme,listOf("system","dark","light")[it])}}
            "Память"->{Notice("Медиатека · "+bytes(items.sumOf {it.bytes}));Notice("Кеш · "+bytes(cache));Notice("Свободно · "+bytes(free))
                Section("Очистить кеш"){scope.launch {withContext(Dispatchers.IO){File(app.cacheDir,"art").deleteRecursively()
                    cache=app.cacheDir.walkTopDown().filter {it.isFile}.sumOf {it.length()}};notify("Кеш обложек очищен")}}}
            "Обновления"->{Notice("FRAME "+BuildConfig.VERSION_NAME);Notice(versions.ifEmpty {"Проверка версий…"})
                Section("Проверить выпуск на GitHub"){
                    context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/umar3767/FRAME/releases")))
                }}
            "О приложении"->{Notice("FRAME "+BuildConfig.VERSION_NAME);Notice("AndroidX, Kotlin, OkHttp · Apache 2.0");Notice("Inter · SIL Open Font License");Notice("youtubedl-android · GPL-3.0. FFmpeg и библиотеки кодеков · лицензии сборки")}
        }
    }
    when(sheet){
        "dest"->Choices("Папка загрузки",listOf("Память приложения","Выбрать папку"),{sheet=""}) {
            if(it=="Выбрать папку")picker.launch(null) else scope.launch {app.prefs.set(Preferences.destination,"")}
        }
        "seek"->Choices("Шаг перемотки",listOf("5","10","15","30"),{sheet=""}) {scope.launch {app.prefs.set(Preferences.seek,it.toInt())}}
        "hold"->Choices("Скорость удержания",listOf("1.5","2.0","2.5","3.0"),{sheet=""}) {scope.launch {app.prefs.set(Preferences.hold,it.toFloat())}}
    }
}
