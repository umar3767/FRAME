package com.frame.eclipse.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.*
import com.frame.eclipse.FrameApp
import com.frame.eclipse.acquisition.Source
import kotlinx.coroutines.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun FormatSheet(app: FrameApp,url: String,close: ()->Unit,confirm: (List<Source>,Int?)->Unit) {
    var sources by remember(url){mutableStateOf(emptyList<Source>())}
    var chosen by remember(url){mutableStateOf(emptyList<Source>())}
    var selected by remember(url){mutableStateOf(emptySet<String>())}
    var processing by remember(url){mutableStateOf(true)}
    var error by remember(url){mutableStateOf("")};var sequence by remember(url){mutableIntStateOf(0)}
    var audio by remember {mutableStateOf(false)};var quality by remember {mutableStateOf<Int?>(null)}
    var submitting by remember {mutableStateOf(false)}
    var playlist by remember {mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    fun apply(list: List<Source>) {
        chosen=list
        quality=list.map {it.choices.map {c->c.height}.toSet()}.reduce {a,b->a intersect b}.maxOrNull()
        audio=quality==null && list.all {it.audio}
    }
    LaunchedEffect(url,sequence) {
        processing=true;error=""
        try {
            sources=withTimeout(60000){app.engine.inspect(url)}
            playlist=sources.size>1 || sources.singleOrNull()?.let {it.choices.isEmpty() && !it.audio && it.url!=url}==true
            if(!playlist) apply(sources)
        } catch(e:CancellationException){if(e !is TimeoutCancellationException)throw e;error="Превышено время ожидания"}
        catch(_:Exception){error="Не удалось получить форматы. Проверьте ссылку, сеть и доступность источника"}
        finally {processing=false}
    }
    ModalBottomSheet(onDismissRequest=close,containerColor=colors.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=20.dp)) {
            Heading("Скачать")
            when {
                processing -> { LinearProgressIndicator(Modifier.fillMaxWidth());Notice("Получение метаданных…") }
                error.isNotEmpty()->{Notice(error);TextButton(onClick={sequence++}){Text("Повторить")}}
                playlist && chosen.isEmpty()->{
                    sources.forEach {s->Row(Modifier.fillMaxWidth().clickable {selected=if(s.url in selected)selected-s.url else selected+s.url},verticalAlignment=Alignment.CenterVertically){
                        Checkbox(s.url in selected,null);Spacer(Modifier.width(12.dp));Label(s.title)
                    }}
                    Button(enabled=selected.isNotEmpty(),onClick={scope.launch {
                        processing=true
                        try {apply(sources.filter {it.url in selected}.map {withTimeout(60000){app.engine.inspect(it.url).single()}})}
                        catch(e:Exception){if(e is CancellationException && e !is TimeoutCancellationException)throw e;error="Не удалось получить форматы выбранных файлов"}
                        finally {processing=false}
                    }}){Text("Выбрать формат")}
                }
                chosen.isNotEmpty()->{
                    val first=chosen.first()
                    val image by produceState<android.graphics.Bitmap?>(null,first.thumbnail) {
                        first.preview?.let { data -> value=withContext(Dispatchers.IO) { BitmapFactory.decodeByteArray(data,0,data.size) } }
                        first.thumbnail?.let {link->value=withContext(Dispatchers.IO){runCatching {
                            app.engine.http.open(link).use {response->
                                val source=requireNotNull(response.body).source()
                                require(!source.request(2L*1024*1024+1))
                                val data=source.readByteArray()
                                BitmapFactory.decodeByteArray(data,0,data.size)
                            }
                        }.getOrNull()}}
                    }
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        image?.let {Image(it.asImageBitmap(),null,Modifier.size(80.dp,48.dp))}
                        Column {Label(if(chosen.size==1)first.title else "Выбрано файлов · "+chosen.size,18)
                            first.duration?.takeIf {chosen.size==1}?.let {Label(time(it),13,true)}}
                    }
                    val heights=chosen.map {s->s.choices.map {it.height}.toSet()}.reduce {a,b->a intersect b}.sortedDescending()
                    Spacer(Modifier.height(12.dp));Segments(listOf("Видео (MP4)","Аудио (MP3)"),if(audio)1 else 0){audio=it==1}
                    if(!audio) {
                        if(heights.isEmpty()) Notice("Нет доступных разрешений MP4")
                        heights.forEach {h->
                            val sizes=chosen.map {s->s.choices.first {it.height==h}.bytes}
                            Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable {quality=h},verticalAlignment=Alignment.CenterVertically) {
                                RadioButton(quality==h,null);Spacer(Modifier.width(12.dp));Label(h.toString()+"p",modifier=Modifier.weight(1f))
                                Label(if(sizes.any {it==null}) "Размер неизвестен" else "≈ "+bytes(sizes.filterNotNull().sum()),12,true)
                            }
                        }
                    } else Notice(if(chosen.all {it.audio}) "MP3 · размер после обработки" else "Аудиодорожка недоступна")
                    Button(onClick={submitting=true;confirm(chosen,if(audio)null else quality)},enabled=!submitting &&
                        (if(audio)chosen.all {it.audio} else quality in heights),modifier=Modifier.fillMaxWidth(),shape=radius) {Text("Скачать")}
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
