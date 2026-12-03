package com.frame.eclipse.ui

import android.os.Bundle
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
import com.frame.eclipse.data.Media
import com.frame.eclipse.playback.AudioService
import kotlinx.coroutines.delay

@Composable fun AudioScreen(item: Media, controller: MediaController, collapse: ()->Unit, favorite: ()->Unit, notify: (String)->Unit) {
    val context=LocalContext.current
    var sheet by remember {mutableStateOf("")};var names by remember {mutableStateOf(listOf<String>())}
    var status by remember {mutableIntStateOf(0)}
    var pos by remember {mutableLongStateOf(controller.currentPosition)}
    var drag by remember {mutableStateOf<Float?>(null)}
    val listener=remember {object:Player.Listener { override fun onEvents(player: Player, events: Player.Events) {status++} }}
    DisposableEffect(controller) {controller.addListener(listener);onDispose {controller.removeListener(listener)}}
    LaunchedEffect(controller,item.id) {while(true){pos=controller.currentPosition;delay(250)}}
    fun command(name: String, args: Bundle, after: (Bundle)->Unit = {}) {
        val result=controller.sendCustomCommand(SessionCommand(name,Bundle.EMPTY),args)
        result.addListener({runCatching {result.get()}.onSuccess {
            if(it.resultCode==SessionResult.RESULT_SUCCESS) after(it.extras) else notify("Функция недоступна на устройстве")
        }.onFailure {notify("Нет связи с аудиоплеером")}},ContextCompat.getMainExecutor(context))
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Action(Icons.Outlined.KeyboardArrowDown,"Свернуть плеер",onClick=collapse)
            Action(if(item.favorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,"Избранное",onClick=favorite)
        }
        Spacer(Modifier.height(20.dp))
        Art(item,Modifier.widthIn(max=300.dp).fillMaxWidth(.9f).aspectRatio(1f))
        Spacer(Modifier.height(20.dp));Label(item.title,21);Label(item.mime.substringAfter('/').uppercase()+" · "+bytes(item.bytes),13,true)
        Spacer(Modifier.height(16.dp))
        Slider(drag ?: pos.coerceIn(0,item.duration).toFloat(),{drag=it},valueRange=0f..item.duration.coerceAtLeast(1).toFloat(),
            onValueChangeFinished={drag?.let {controller.seekTo(it.toLong())};drag=null})
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Label(time(drag?.toLong() ?: pos),12,true);Label(time(item.duration),12,true)}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
            key(status) {
                Action(Icons.Outlined.Shuffle,if(controller.shuffleModeEnabled)"Выключить перемешивание" else "Перемешать"){controller.shuffleModeEnabled=!controller.shuffleModeEnabled}
                Action(Icons.Outlined.SkipPrevious,"Предыдущий"){controller.seekToPrevious()}
                FilledIconButton(onClick={if(controller.isPlaying) controller.pause() else controller.play()},modifier=Modifier.size(58.dp)) {
                    Icon(if(controller.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,"Воспроизведение")
                }
                Action(Icons.Outlined.SkipNext,"Следующий",controller.hasNextMediaItem()){controller.seekToNextMediaItem()}
                Action(if(controller.repeatMode==Player.REPEAT_MODE_ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,"Повтор"){controller.repeatMode=(controller.repeatMode+1)%3
                    notify(listOf("Повтор выключен","Повтор трека","Повтор очереди")[controller.repeatMode])}
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            Action(Icons.Outlined.Replay10,"Назад на 10 секунд"){controller.seekBack()}
            Action(Icons.Outlined.Speed,"Скорость"){sheet="speed"}
            Action(Icons.Outlined.Equalizer,"Эквалайзер"){command(AudioService.EQ,Bundle()) {names=it.getStringArrayList("presets").orEmpty();sheet="eq"}}
            Action(Icons.Outlined.Bedtime,"Таймер сна"){sheet="timer"}
            Action(Icons.Outlined.QueueMusic,"Очередь"){sheet="queue"}
            Action(Icons.Outlined.Forward10,"Вперёд на 10 секунд"){controller.seekForward()}
        }
    }
    when(sheet) {
        "speed"->Choices("Скорость",listOf("0.5×","0.75×","1.0×","1.25×","1.5×","2.0×","3.0×"),{sheet=""}) {controller.setPlaybackSpeed(it.removeSuffix("×").toFloat())}
        "timer"->Choices("Таймер сна",listOf("Выключить","5 мин","15 мин","30 мин","60 мин"),{sheet=""}) {s->
            command(AudioService.SLEEP,Bundle().apply {putInt("minutes",s.substringBefore(' ').toIntOrNull() ?: 0)}) {notify(if(s=="Выключить")"Таймер выключен" else "Таймер · "+s)}
        }
        "eq"->Choices("Эквалайзер",listOf("Выключить")+names,{sheet=""}) {s->command(AudioService.EQ,Bundle().apply {putInt("preset",names.indexOf(s))})}
        "queue"->{
            val queue=(0 until controller.mediaItemCount).map {i-> (i+1).toString()+". "+controller.getMediaItemAt(i).mediaMetadata.title}
            Choices("Очередь",queue,{sheet=""}) {s->controller.seekToDefaultPosition(queue.indexOf(s));controller.play()}
        }
    }
}
