package com.frame.eclipse.acquisition

import android.app.*
import android.content.*
import android.net.*
import android.os.*
import android.provider.DocumentsContract
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import com.frame.eclipse.FrameApp
import com.frame.eclipse.MainActivity
import com.frame.eclipse.R
import com.frame.eclipse.data.*
import com.frame.eclipse.domain.Rules
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.IOException
import kotlin.random.Random

class TransferService : Service() {
    private val app get() = application as FrameApp
    private val dao get() = app.db.catalog()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var runner: Job? = null
    private var current: Job? = null
    private var currentId: String? = null
    private var generation = 0
    private var initialized = false
    private var initializedWifi = false
    private val connectivity get() = getSystemService(ConnectivityManager::class.java)
    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) scope.launch { dao.wakeWifi(); drain() }
        }
    }
    companion object {
        fun start(context: Context, cancel: String? = null) {
            val intent = Intent(context, TransferService::class.java).putExtra("cancel", cancel)
            ContextCompat.startForegroundService(context, intent)
        }
    }
    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("transfers", "Загрузки", NotificationManager.IMPORTANCE_LOW))
    }
    private fun notification(text: String, id: String? = null): Notification {
        val open = PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this,"transfers").setSmallIcon(R.drawable.mark).setContentTitle("FRAME")
            .setContentText(text).setContentIntent(open).setOnlyAlertOnce(true).setOngoing(true)
        if (id != null) n.addAction(0,"Отменить", PendingIntent.getService(this,id.hashCode(),
            Intent(this,TransferService::class.java).putExtra("cancel",id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        return n.build()
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(41, notification("Очередь загрузок"))
        generation = startId
        scope.launch {
            intent?.getStringExtra("cancel")?.let { id -> if (dao.cancel(id) > 0 && id == currentId) current?.cancel() }
            drain()
        }
        return START_NOT_STICKY
    }
    private fun drain() {
        if (runner?.isActive == true) return
        runner = scope.launch {
            if (!initialized) {
                initialized = true
                dao.interrupt()
                if (!initializedWifi) {
                    initializedWifi = true
                    connectivity.registerDefaultNetworkCallback(wifiCallback)
                }
                if (wifi()) dao.wakeWifi()
            }
            while (isActive) {
                val lastStart = generation
                val row = dao.next()
                if (row == null) {
                    if (lastStart != generation) continue
                    if (dao.jobs().first().none { it.stage == Stage.WAITING_WIFI }) stopSelfResult(lastStart)
                    else getSystemService(NotificationManager::class.java).notify(41, notification("Ожидание Wi-Fi"))
                    break
                }
                if (dao.claim(row.id) != 1) continue
                currentId = row.id
                current = launch(Dispatchers.IO) { execute(row.copy(attempt = row.attempt + 1)) }
                current?.join()
                currentId = null
                current = null
            }
        }
    }
    private fun wifi() = connectivity.getNetworkCapabilities(connectivity.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    private suspend fun execute(row: JobRow) {
        val id = row.id
        val attempt = row.attempt
        val directory = app.media.staging(id)
        val local = row.source.startsWith("media:")
        suspend fun transition(stage: Stage) {
            if (dao.stage(id, attempt, stage) != 1) throw CancellationException()
            currentCoroutineContext().ensureActive()
        }
        try {
            if (!local && app.prefs.values.first()[Preferences.wifi] == true && !wifi()) {
                transition(Stage.WAITING_WIFI)
                return
            }
            getSystemService(NotificationManager::class.java).notify(41,notification(row.title,id))
            val inputs = if (local) {
                listOf(app.media.file(requireNotNull(dao.find(row.source.removePrefix("media:"))) { "Файл удалён" }))
            } else {
                val urls = app.engine.streams(row.source,row.quality)
                transition(Stage.DOWNLOADING)
                var prior = 0L
                val start = SystemClock.elapsedRealtime()
                var reported = 0L
                urls.mapIndexed { index, url ->
                    val temp = File(directory, "source-$index")
                    app.engine.http.open(url).use { response ->
                        val body = requireNotNull(response.body)
                        val bytes = body.contentLength().takeIf { it > 0 }
                        require(bytes == null || Rules.roomFor(directory.usableSpace, bytes, 2)) { "Недостаточно памяти" }
                        body.byteStream().use { input -> app.media.stream(input,temp,bytes) { count ->
                            val now = SystemClock.elapsedRealtime()
                            if (now - reported >= 250) {
                                if (app.prefs.values.first()[Preferences.wifi] == true && !wifi()) {
                                    transition(Stage.WAITING_WIFI)
                                    throw CancellationException()
                                }
                                val speed = (prior+count)*1000 / maxOf(1, now-start)
                                dao.progress(id,attempt,prior+count,if (urls.size == 1) bytes else null,speed)
                                reported = now
                            }
                        } }
                    }
                    prior += temp.length()
                    temp
                }
            }
            val mp3 = row.kind == "MP3"
            val output = File(directory, if (mp3) "result.mp3" else "result.mp4")
            transition(Stage.PROCESSING)
            app.engine.convert(inputs, output, mp3)
            transition(Stage.VERIFYING)
            app.engine.verify(output,mp3,row.quality)
            transition(Stage.PUBLISHING)
            withContext(NonCancellable) {
                val item = app.media.publish(id,row.title,output)
                if (row.destination != null) {
                    val tree = Uri.parse(row.destination)
                    val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
                    val name = Rules.title(row.title).substringBeforeLast('.',Rules.title(row.title)) + if (mp3) ".mp3" else ".mp4"
                    val doc = requireNotNull(DocumentsContract.createDocument(contentResolver,parent,item.mime,name)) { "Нет доступа к папке" }
                    app.media.export(item,doc)
                }
                dao.stage(id,attempt,Stage.COMPLETE)
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) dao.stage(id,attempt,Stage.FAILED,"Превышено время ожидания")
            else throw e
        } catch (e: IOException) {
            if (!local && attempt <= 3) {
                dao.stage(id,attempt,Stage.FAILED,"Соединение прервано")
                delay(listOf(2000L,5000L,15000L)[attempt-1]+Random.nextLong(300))
                if (dao.job(id)?.stage == Stage.FAILED) dao.restart(id)
            } else dao.stage(id,attempt,Stage.FAILED,"Ошибка чтения или записи. Проверьте сеть и память")
        } catch (e: Exception) {
            val message = when (e) {
                is SecurityException -> "Нет доступа к выбранной папке"
                else -> e.message?.takeIf { it.length < 120 && it.any { c -> c in 'А'..'я' } && !it.contains('/') } ?: "Не удалось обработать медиа"
            }
            dao.stage(id,attempt,Stage.FAILED,message)
        } finally { directory.deleteRecursively() }
    }
    override fun onTimeout(startId: Int, fgsType: Int) { scope.cancel(); stopSelf() }
    override fun onDestroy() {
        if (initializedWifi) connectivity.unregisterNetworkCallback(wifiCallback)
        scope.cancel()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?) = null
}
