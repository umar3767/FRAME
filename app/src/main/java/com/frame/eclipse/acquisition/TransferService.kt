package com.frame.eclipse.acquisition

import android.app.*
import android.app.job.*
import android.content.*
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.frame.eclipse.FrameApp
import com.frame.eclipse.R
import com.frame.eclipse.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

internal class TransferControl(private val app: FrameApp) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sessions = mutableMapOf<TransferKind, TransferQueue>()

    fun attach(kind: TransferKind, queue: TransferQueue) { sessions[kind] = queue }
    fun detach(kind: TransferKind, queue: TransferQueue) { sessions.remove(kind, queue) }

    fun request(cancel: JobRow?, pause: JobRow?, policyChanged: Boolean = false) {
        scope.launch {
            app.startup.await()
            if (cancel != null) { command(cancel.id, cancel.attempt, true); return@launch }
            if (pause != null) { command(pause.id, pause.attempt, false); return@launch }
            val kinds = if (Build.VERSION.SDK_INT >= 34) listOf(TransferKind.LOCAL, TransferKind.REMOTE)
                else listOf(TransferKind.ALL)
            for (kind in kinds) {
                val session = sessions[kind]
                if (session == null && !app.db.catalog().needsScheduler(kind)) continue
                try {
                    if (kind == TransferKind.REMOTE && Build.VERSION.SDK_INT >= 34) {
                        if (session == null || policyChanged) scheduleRemote(session)
                        else session.wake()
                    } else if (session != null) session.wake()
                    else ContextCompat.startForegroundService(app, Intent(app, TransferService::class.java))
                } catch (e: RuntimeException) {
                    if (e is CancellationException) throw e
                    app.db.catalog().interruptQueued(kind, app.getString(R.string.transfer_start_denied))
                }
            }
        }
    }

    @RequiresApi(34)
    private suspend fun scheduleRemote(active: TransferQueue?) {
        val wifiOnly = app.prefs.values.first()[Preferences.wifi] == true
        val connectivity = app.getSystemService(ConnectivityManager::class.java)
        val caps = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        val waiting = when {
            wifiOnly && !caps.permitsWifiTransfer() -> Stage.WAITING_WIFI
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != true -> Stage.WAITING_NETWORK
            else -> null
        }
        if (waiting != null) app.db.catalog().waitForRoute(waiting)
        val network = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (wifiOnly) network.addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        else network.removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        val scheduler = app.getSystemService(JobScheduler::class.java)
        val job = JobInfo.Builder(5601, ComponentName(app, RemoteTransferService::class.java))
            .setRequiredNetwork(network.build())
            .setUserInitiated(true)
            .build()
        if (scheduler.getPendingJob(job.id)?.requiredNetwork == job.requiredNetwork) {
            active?.wake()
            return
        }
        check(scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS)
        // Replacing a running request hands its claim to the newly constrained job.
        active?.close(reschedule = true)
    }

    suspend fun command(id: String, attempt: Int, cancel: Boolean) {
        val dao = app.db.catalog()
        val changed = if (cancel) dao.cancel(id, attempt) else dao.pause(id, attempt)
        if (changed != 1) return
        val active = sessions.values.any { it.stopAttempt(id, attempt) }
        if (cancel) {
            app.sourceLinks.forget(id)
            if (!active) try {
                app.media.cleanCancelled(id)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // The owned journal remains available for recovery after permission/storage returns.
            }
        }
        sessions.values.toList().forEach { it.wake() }
    }
}

internal fun transferTarget(intent: Intent): Pair<String, Int>? {
    val uri = intent.data ?: return null
    if (uri.scheme != "frame" || uri.authority != "transfer" || uri.pathSegments.size != 2) return null
    val id = uri.pathSegments[0].takeIf { it.isNotBlank() && it.length <= 128 } ?: return null
    val attempt = uri.pathSegments[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
    return id to attempt
}

class TransferCommandReceiver : BroadcastReceiver() {
    companion object { const val PAUSE = "com.frame.eclipse.PAUSE_TRANSFER" }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PAUSE) return
        val (id, attempt) = transferTarget(intent) ?: return
        val result = goAsync()
        CoroutineScope(Dispatchers.Main.immediate).launch {
            try {
                val app = context.applicationContext as FrameApp
                app.startup.await()
                app.transfers.command(id, attempt, false)
            } finally {
                result.finish()
            }
        }
    }
}

private fun Service.createTransferChannel() {
    getSystemService(NotificationManager::class.java).createNotificationChannel(
        NotificationChannel("transfers", getString(R.string.downloads), NotificationManager.IMPORTANCE_LOW))
}

class TransferService : Service() {
    private val app get() = application as FrameApp
    private val kind = if (Build.VERSION.SDK_INT >= 34) TransferKind.LOCAL else TransferKind.ALL
    private lateinit var queue: TransferQueue
    private var latestStart = 0

    companion object {
        fun start(context: Context, cancel: JobRow? = null, pause: JobRow? = null) {
            (context.applicationContext as FrameApp).transfers.request(cancel, pause)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createTransferChannel()
        queue = TransferQueue(app, kind,
            { getSystemService(NotificationManager::class.java).notify(41, it) },
            { stopSelfResult(latestStart) })
        app.transfers.attach(kind, queue)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStart = startId
        val notice = queue.notification(getString(R.string.transfer_queue))
        if (Build.VERSION.SDK_INT >= 35)
            startForeground(41, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
        else if (Build.VERSION.SDK_INT >= 29)
            startForeground(41, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(41, notice)
        queue.wake()
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) { queue.close(); stopSelf() }
    override fun onDestroy() {
        app.transfers.detach(kind, queue)
        queue.close()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}

class RemoteTransferService : JobService() {
    private val app get() = application as FrameApp
    private var queue: TransferQueue? = null

    override fun onStartJob(params: JobParameters): Boolean =
        if (Build.VERSION.SDK_INT >= 34) startRemote(params) else false

    @RequiresApi(34)
    private fun startRemote(params: JobParameters): Boolean {
        createTransferChannel()
        fun update(notice: Notification) =
            setNotification(params, 42, notice, JOB_END_NOTIFICATION_POLICY_REMOVE)
        val next = TransferQueue(app, TransferKind.REMOTE, ::update) {
            release(false)
            jobFinished(params, false)
        }
        queue = next
        app.transfers.attach(TransferKind.REMOTE, next)
        update(next.notification(getString(R.string.transfer_queue)))
        next.networkChanged(params.network)
        next.wake()
        return true
    }

    @RequiresApi(34)
    override fun onNetworkChanged(params: JobParameters) { queue?.networkChanged(params.network) }

    override fun onStopJob(params: JobParameters): Boolean {
        if (Build.VERSION.SDK_INT < 34) return false
        val retry = params.stopReason == JobParameters.STOP_REASON_CONSTRAINT_CONNECTIVITY ||
            params.stopReason == JobParameters.STOP_REASON_PREEMPT
        release(retry)
        return retry
    }

    private fun release(retry: Boolean) {
        queue?.let {
            app.transfers.detach(TransferKind.REMOTE, it)
            it.close(retry)
        }
        queue = null
    }

    override fun onDestroy() {
        release(false)
        super.onDestroy()
    }
}
