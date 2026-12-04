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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import com.frame.eclipse.data.*

@Composable fun Home(items: List<Media>, url: String, change: (String)->Unit, resolve: ()->Unit, settings: ()->Unit,
                     library: ()->Unit, history: ()->Unit, play: (Media)->Unit, actions: (Media)->Unit) {
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(172.dp)) {
            Arc(Modifier.fillMaxSize())
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom=16.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Text("FRAME",letterSpacing=8.sp,fontWeight=FontWeight.Medium,fontSize=32.sp)
                Spacer(Modifier.height(6.dp)); Text("МЕДИА БЕЗ ГРАНИЦ",fontSize=10.sp,letterSpacing=3.sp,color=colors.onSurfaceVariant)
                Spacer(Modifier.height(12.dp)); Box(Modifier.size(42.dp,1.dp).background(colors.primary))
            }
            Box(Modifier.align(Alignment.TopEnd).padding(end=12.dp)) { Action(Icons.Outlined.Settings,"Настройки",onClick=settings) }
        }
        Column(Modifier.padding(horizontal=20.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min=54.dp).clip(radius).background(colors.surfaceVariant)
                .border(1.dp,colors.onSurface.copy(alpha=.08f),radius),verticalAlignment=Alignment.CenterVertically) {
                Action(Icons.Outlined.Link,"Вставить из буфера") { clipboard.getText()?.text?.let(change) }
                BasicTextField(url,change,Modifier.weight(1f),singleLine=true,cursorBrush=SolidColor(colors.primary),
                    textStyle=TextStyle(color=colors.onSurface,fontSize=15.sp),
                    keyboardOptions=KeyboardOptions(imeAction=ImeAction.Go),keyboardActions=KeyboardActions(onGo={ keyboard?.hide();resolve() }),
                    decorationBox={ field -> Box { if(url.isEmpty()) Label("Вставить ссылку",15,true); field() } })
                Action(Icons.Outlined.FileDownload,"Выбрать формат") { keyboard?.hide();resolve() }
            }
            Spacer(Modifier.height(16.dp))
            Section("Продолжить просмотр",history)
            val last = items.filter { it.played>0 }.maxByOrNull { it.played }
            if(last==null) Notice("Здесь появится медиа, которое вы начали смотреть или слушать")
            else Box(Modifier.fillMaxWidth().aspectRatio(16f/9).clip(radius).clickable { play(last) }) {
                Art(last,Modifier.fillMaxSize()); Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent,Color.Black.copy(alpha=.86f)))))
                Icon(Icons.Outlined.PlayCircleOutline,"Продолжить",Modifier.size(44.dp).align(Alignment.Center),tint=Color.White)
                Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                    Text(last.title,color=Color.White,maxLines=2); Text(time(last.position)+" / "+time(last.duration),color=Color.LightGray,fontSize=12.sp)
                    Spacer(Modifier.height(6.dp)); LinearProgressIndicator(progress={ (last.position.toFloat()/last.duration.coerceAtLeast(1)).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth().height(2.dp))
                }
            }
            Spacer(Modifier.height(16.dp)); Section("Недавние",library)
            if(items.isEmpty()) Notice("В медиатеке пока нет файлов")
            items.take(2).forEach { item -> MediaRow(item,{play(item)}) { Action(Icons.Outlined.MoreVert,"Действия с файлом") {actions(item)} } }
        }
    }
}
@Composable fun Section(title: String, click: ()->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(onClick=click),verticalAlignment=Alignment.CenterVertically) {
        Text(title,Modifier.weight(1f),fontSize=19.sp);Icon(Icons.Outlined.ChevronRight,title,tint=colors.onSurfaceVariant)
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable fun Library(items: List<Media>, history: Boolean, play: (Media,List<Media>)->Unit, actions: (Media)->Unit,
                        import: ()->Unit, openHistory: ()->Unit, delete: (List<Media>)->Unit) {
    var search by rememberSaveable { mutableStateOf(false) };var query by rememberSaveable {mutableStateOf("")}
    var filter by rememberSaveable {mutableIntStateOf(0)};var sort by rememberSaveable {mutableIntStateOf(0)}
    var favorites by rememberSaveable {mutableStateOf(false)};var menu by remember {mutableStateOf(false)}
    var selected by rememberSaveable {mutableStateOf(arrayListOf<String>())}
    fun toggle(id: String) { selected = ArrayList(if(id in selected) selected-id else selected+id) }
    androidx.activity.compose.BackHandler(selected.isNotEmpty()) { selected=arrayListOf() }
    val visible = remember(items,history,filter,query,sort,favorites) {
        items.filter { (!history || it.played>0) && (!favorites || it.favorite) && it.title.contains(query,true) &&
            (filter==0 || (filter==1)==it.video) }.let { list ->
            when { history -> list.sortedByDescending { it.played }; sort==1 -> list.sortedBy { it.title.lowercase() }
                sort==2 -> list.sortedByDescending { it.bytes };else -> list }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal=20.dp)) {
        Heading(if(selected.isNotEmpty()) "Выбрано · "+selected.size else if(history) "История" else "Медиатека") {
            if(selected.isNotEmpty()) {
                Action(Icons.Outlined.Delete,"Удалить выбранные") {delete(items.filter { it.id in selected });selected=arrayListOf()}
                Action(Icons.Outlined.Close,"Снять выбор") {selected=arrayListOf()}
            } else {
                Action(Icons.Outlined.Search,"Поиск") {search=!search;if(!search)query=""}
                Box {
                    Action(Icons.Outlined.MoreVert,"Параметры медиатеки") {menu=true}
                    DropdownMenu(menu,{menu=false}) {
                        listOf("Импортировать","Избранное","По дате","По названию","По размеру","История").forEachIndexed { i,s ->
                            DropdownMenuItem(text={Text(s+if((i==1&&favorites) || i==sort+2) " ✓" else "")},onClick={
                                menu=false;when(i){0->import();1->favorites=!favorites;5->openHistory();else->sort=i-2}
                            })
                        }
                    }
                }
            }
        }
        if(search) OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,label={Text("Поиск по названию")})
        Segments(listOf("Все","Видео","Аудио"),filter){filter=it}
        Spacer(Modifier.height(12.dp))
        if(visible.isEmpty()) {
            Notice(if(items.isEmpty()) "В медиатеке пока нет файлов" else if(history) "История просмотров пуста" else "Ничего не найдено")
            if(items.isEmpty()) TextButton(onClick=import) {Text("Импортировать файл")}
        } else LazyVerticalGrid(GridCells.Adaptive(if(LocalDensity.current.fontScale>1.3f) 220.dp else 136.dp),
            horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            items(visible,key={it.id}) { item ->
                Column(Modifier.clip(radius).combinedClickable(onClick={if(selected.isEmpty())play(item,visible) else toggle(item.id)},onLongClick={toggle(item.id)})) {
                    Box { Art(item,Modifier.fillMaxWidth().aspectRatio(1.6f))
                        if(item.id in selected) Icon(Icons.Outlined.CheckCircle,"Выбрано",Modifier.align(Alignment.TopEnd).background(colors.surface),tint=colors.primary)
                    }
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Label(item.title);Label(time(item.duration)+" · "+bytes(item.bytes),12,true) }
                        Action(Icons.Outlined.MoreVert,"Действия с файлом") {actions(item)}
                    }
                }
            }
        }
    }
}
@Composable fun Downloads(jobs: List<JobRow>, open: (String)->Unit, cancel: (String)->Unit, pause: (String)->Unit, retry: (String)->Unit) {
    var tab by rememberSaveable {mutableIntStateOf(0)}
    val visible=jobs.filter { (it.stage==Stage.COMPLETE)==(tab==1) }
    Column(Modifier.fillMaxSize().padding(horizontal=20.dp)) {
        Heading("Загрузки");Segments(listOf("Активные","Завершённые"),tab){tab=it}
        if(visible.isEmpty()) Notice(if(tab==0) "Нет активных загрузок" else "Завершённых загрузок пока нет")
        LazyColumn { items(visible,key={it.id}) { job ->
            Column(Modifier.padding(vertical=8.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Label(job.title);Label(job.problem ?: stageText(job.stage),13,true) }
                    if(job.stage==Stage.DOWNLOADING && job.resumable) Action(Icons.Outlined.Pause,"Приостановить"){pause(job.id)}
                    when(job.stage) {
                        Stage.COMPLETE -> Action(Icons.Outlined.PlayArrow,"Открыть файл"){open(job.id)}
                        Stage.FAILED, Stage.CANCELLED, Stage.INTERRUPTED, Stage.WAITING_NETWORK, Stage.WAITING_WIFI -> Action(Icons.Outlined.Refresh,"Начать заново"){retry(job.id)}
                        Stage.PAUSED -> {
                            Action(Icons.Outlined.PlayArrow,"Продолжить загрузку"){retry(job.id)}
                            Action(Icons.Outlined.Close,"Отменить загрузку"){cancel(job.id)}
                        }
                        Stage.PUBLISHING -> Unit
                        else -> Action(Icons.Outlined.Close,"Отменить загрузку"){cancel(job.id)}
                    }
                }
                if(job.stage==Stage.DOWNLOADING) {
                    val total=job.total
                    if(total!=null && total>0) LinearProgressIndicator(progress={ (job.bytes.toFloat()/total).coerceIn(0f,.99f) },modifier=Modifier.fillMaxWidth().height(3.dp))
                    else LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp))
                    val speed=job.speed ?: 0
                    Label(bytes(job.bytes)+(if(total!=null)" / "+bytes(total) else "")+
                        (if(speed>0) " · "+bytes(speed)+"/с" else "")+
                        (if(total!=null && speed>0) " · "+time((total-job.bytes).coerceAtLeast(0)/speed*1000) else ""),12,true)
                }
                HorizontalDivider(color=colors.onSurface.copy(alpha=.08f))
            }
        } }
    }
}
fun stageText(stage: Stage) = when(stage) {
    Stage.PAUSED->"Приостановлено";Stage.QUEUED->"В очереди";Stage.RESOLVING->"Получение ссылки";Stage.DOWNLOADING->"Загрузка";Stage.PROCESSING->"Обработка"
    Stage.VERIFYING->"Проверка файла";Stage.PUBLISHING->"Сохранение";Stage.COMPLETE->"Готово";Stage.CANCELLED->"Отменено"
    Stage.INTERRUPTED->"Прервано · можно начать заново";Stage.WAITING_NETWORK->"Ожидание сети";Stage.WAITING_WIFI->"Ожидание Wi-Fi";Stage.FAILED->"Не удалось завершить"
}
