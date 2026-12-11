package com.frame.eclipse.acquisition

import android.app.*
import android.content.*
import android.net.*
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.frame.eclipse.FrameApp
import com.frame.eclipse.MainActivity
import com.frame.eclipse.R
import com.frame.eclipse.data.*
import com.frame.eclipse.domain.Rules
import java.io.File
import java.io.IOException
import kotlin.random.Random
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock

internal class TransferQueue(
    private val app: FrameApp,
    private val kind: TransferKind,
    private val show: (Notification) -> Unit,
    private val finished: () -> Unit,
) : ContextWrapper(app) {
    private val dao
        get() = app.db.catalog()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Volatile private var assignedNetwork: Network? = null
    private var runner: Job? = null
    private var retryWake: Job? = null
    private var current: Job? = null
    private var currentId: String? = null
    private var currentAttempt = 0
    private var generation = 0
    private var rescheduleOnStop: Boolean? = null
    private var initialized = false
    private var initializedWifi = false
    private val connectivity
        get() = getSystemService(ConnectivityManager::class.java)

    private val wifiCallback =
        object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities,
            ) {
                if (kind == TransferKind.REMOTE && network != assignedNetwork) return
                if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
                    scope.launch {
                        val networkJobs = dao.wakeNetwork()
                        val wifiJobs =
                            if (capabilities.permitsWifiTransfer())
                                dao.wakeWifi()
                            else 0
                        if (networkJobs + wifiJobs > 0) wake()
                    }
            }
        }

    fun notification(text: String, job: JobRow? = null): Notification {
        val open =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val n =
            NotificationCompat.Builder(this, "transfers")
                .setSmallIcon(R.drawable.mark)
                .setContentTitle("FRAME")
                .setContentText(text)
                .setContentIntent(open)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
        if (job != null)
            n.addAction(
                0,
                getString(R.string.cancel_transfer),
                PendingIntent.getBroadcast(
                    this,
                    0,
                    Intent(this, TransferCommandReceiver::class.java)
                        .setData(android.net.Uri.Builder().scheme("frame").authority("cancel")
                            .appendPath(job.id).appendPath(job.attempt.toString()).build())
                        .putExtra("cancel", job.id).putExtra("attempt", job.attempt),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        return n.build()
    }

    fun networkChanged(network: Network?) {
        if (assignedNetwork == network) return
        assignedNetwork = network
        val id = currentId
        val attempt = currentAttempt
        scope.launch {
            if (id != null && dao.yieldNetwork(id, attempt) == 1) stopAttempt(id, attempt)
            if (online()) dao.wakeNetwork()
            if (wifi()) dao.wakeWifi()
            wake()
        }
    }

    fun wake() {
        generation++
        drain()
    }

    fun stopAttempt(id: String, attempt: Int): Boolean {
        if (id != currentId || attempt != currentAttempt) return false
        current?.cancel()
        return true
    }

    private fun drain() {
        if (runner?.isActive == true) return
        retryWake?.cancel()
        runner =
            scope.launch {
                if (!initialized) {
                    initialized = true
                    app.startup.await()
                    if (kind != TransferKind.LOCAL && !initializedWifi) {
                        initializedWifi = true
                        if (kind == TransferKind.REMOTE)
                            connectivity.registerNetworkCallback(NetworkRequest.Builder()
                                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), wifiCallback)
                        else connectivity.registerDefaultNetworkCallback(wifiCallback)
                    }
                    if (kind != TransferKind.LOCAL) {
                        if (online()) dao.wakeNetwork()
                        if (wifi() || app.prefs.values.first()[Preferences.wifi] != true) dao.wakeWifi()
                    }
                }
                while (isActive) {
                    val lastStart = generation
                    val ran = app.transferWriter.withLock {
                        val row = withContext(NonCancellable) { dao.claimNext(kind) } ?: return@withLock false
                        currentId = row.id
                        currentAttempt = row.attempt
                        val worker = launch(Dispatchers.IO) { execute(row) }
                        current = worker
                        try {
                            worker.join()
                        } finally {
                            withContext(NonCancellable) {
                                worker.cancelAndJoin()
                                rescheduleOnStop?.let { retry ->
                                    if (dao.interruptAttempt(row.id, row.attempt) == 1 && retry)
                                        dao.resumeAfterSystemStop(row.id, row.attempt)
                                }
                            }
                            current = null
                            currentId = null
                        }
                        true
                    }
                    if (!ran) {
                        val retryAt = dao.earliestQueued(kind)
                        if (lastStart != generation) continue
                        if (retryAt != null) {
                            val wait = retryAt - System.currentTimeMillis()
                            if (wait <= 0) continue
                            retryWake = scope.launch {
                                delay(wait)
                                drain()
                            }
                            break
                        }
                        val jobs = dao.jobs().first().filter(kind::accepts)
                        if (lastStart != generation || jobs.any { it.stage == Stage.QUEUED }) continue
                        if (jobs.none { it.stage in setOf(Stage.WAITING_WIFI, Stage.WAITING_NETWORK) })
                            finished()
                        else
                            show(notification(getString(R.string.waiting_connection)))
                        break
                    }

                }
            }
    }

    private fun network() = if (kind == TransferKind.REMOTE) assignedNetwork else connectivity.activeNetwork

    private fun online() =
        connectivity
            .getNetworkCapabilities(network())
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

    private fun wifi() =
        connectivity
            .getNetworkCapabilities(network())
            .permitsWifiTransfer()

    private suspend fun execute(row: JobRow) {
        val id = row.id
        val attempt = row.attempt
        val local = row.source.startsWith("media:")
        suspend fun transition(stage: Stage) {
            if (dao.stage(id, attempt, stage) != 1) throw CancellationException()
            currentCoroutineContext().ensureActive()
        }
        try {
            // A verified publication may still need a destination write after a restart.
            if (app.media.resumePublication(id)) return
            val source = app.sourceLinks.resolve(row)
            if (source == null) {
                transition(Stage.NEEDS_SOURCE)
                return
            }
            if (!local && !online()) {
                transition(Stage.WAITING_NETWORK)
                return
            }
            if (!local && app.prefs.values.first()[Preferences.wifi] == true && !wifi()) {
                transition(Stage.WAITING_WIFI)
                return
            }
            val directory = app.media.staging(id)
            withContext(Dispatchers.Main.immediate) { show(notification(row.title, row)) }
            val inputs =
                if (local) {
                    listOf(
                        app.media.file(
                            requireNotNull(dao.find(row.source.removePrefix("media:"))) {
                                getString(R.string.file_deleted)
                            }
                        )
                    )
                } else {
                    val transferNetwork = if (kind == TransferKind.REMOTE)
                        assignedNetwork ?: throw IOException(getString(R.string.waiting_network))
                    else null
                    if (transferNetwork != null && transferNetwork != connectivity.activeNetwork &&
                        Rules.url(source).host.lowercase() in Rules.youtubeHosts)
                        throw SourceUnavailable(R.string.extractor_route_unavailable, this)
                    val urls = app.engine.streams(source, row.quality, row.silentVideo)
                    transition(Stage.DOWNLOADING)
                    var prior = 0L
                    val start = SystemClock.elapsedRealtime()
                    var reported = 0L
                    urls.mapIndexed { index, url ->
                        val temp = File(directory, "source-$index")
                        val marker = File(directory, "range-validator")
                        val validator =
                            if (urls.size == 1 && temp.length() > 0 && marker.isFile)
                                marker.readText()
                            else null
                        val offset = if (validator == null) 0L else temp.length()
                        app.engine.http.cancellable(transferNetwork) { http ->
                            http.open(url, if (offset > 0) "bytes=$offset-" else null, validator)
                            .use { response ->
                                if (
                                    offset > 0 &&
                                        (response.code != 206 ||
                                            response
                                                .header("Content-Range")
                                                ?.startsWith("bytes $offset-") != true ||
                                            response.header("ETag") != validator)
                                ) {
                                    marker.delete()
                                    temp.delete()
                                    error(getString(R.string.source_changed))
                                }
                                val body = requireNotNull(response.body)
                                val bytes = HttpMedia.responseBytes(response)
                                val etag =
                                    response.header("ETag")?.takeIf {
                                        it.startsWith('"') && it.length < 512
                                    }
                                val supports =
                                    urls.size == 1 &&
                                        etag != null &&
                                        (response.code == 206 ||
                                            response.header("Accept-Ranges").equals("bytes", true))
                                if (supports) marker.writeText(requireNotNull(etag))
                                else marker.delete()
                                dao.canResume(id, attempt, supports)
                                if (bytes != null && !Rules.roomFor(directory.usableSpace, bytes, 2))
                                    throw StorageFull()
                                body.byteStream().use { input ->
                                    app.media.stream(input, temp, bytes, append = offset > 0) {
                                        count ->
                                        val now = SystemClock.elapsedRealtime()
                                        if (now - reported >= 250) {
                                            if (
                                                app.prefs.values.first()[Preferences.wifi] ==
                                                    true && !wifi()
                                            ) {
                                                transition(Stage.WAITING_WIFI)
                                                throw CancellationException()
                                            }
                                            val speed =
                                                (prior + count) * 1000 / maxOf(1, now - start)
                                            dao.progress(
                                                id,
                                                attempt,
                                                prior + offset + count,
                                                if (urls.size == 1) bytes?.plus(offset) else null,
                                                speed,
                                            )
                                            reported = now
                                        }
                                    }
                                }
                            }
                        }
                        prior += temp.length()
                        temp
                    }
                }
            val mp3 = row.kind == "MP3"
            val output = File(directory, if (mp3) "result.mp3" else "result.mp4")
            transition(Stage.PROCESSING)
            val prepared = if (local) app.media.readMedia(row.source.removePrefix("media:")) {
                app.engine.convert(inputs, output, mp3, row.silentVideo)
                Engine.PreparedMedia(output)
            } else app.engine.prepareStaged(inputs, output, mp3, row.quality, row.silentVideo)
            transition(Stage.VERIFYING)
            app.engine.verifyPrepared(prepared, mp3, row.quality, row.expectedDurationMs, row.silentVideo)
            app.media.publish(id, row.title, prepared.file, destination = row.destination, attempt = attempt)
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException)
                dao.stage(id, attempt, Stage.FAILED, getString(R.string.timeout))
            else throw e
        } catch (e: IOException) {
            if (e is StorageFull || generateSequence<Throwable>(e) { it.cause }
                    .filterIsInstance<android.system.ErrnoException>()
                    .any { it.errno == android.system.OsConstants.ENOSPC }) {
                dao.stage(id, attempt, Stage.WAITING_STORAGE, getString(R.string.waiting_storage))
                return
            }
            if (!local && app.prefs.values.first()[Preferences.wifi] == true && !wifi() &&
                dao.stage(id, attempt, Stage.WAITING_WIFI) == 1) return
            if (!local && !online() && dao.stage(id, attempt, Stage.WAITING_NETWORK) == 1) return
            val networkStage = dao.job(id)?.stage in listOf(Stage.RESOLVING, Stage.DOWNLOADING)
            if (!local && networkStage && row.retries < 3) {
                val backoff = listOf(2000L, 5000L, 15000L)[row.retries] + Random.nextLong(300)
                dao.scheduleRetry(id, attempt, getString(R.string.disconnected), System.currentTimeMillis() + backoff)
            } else dao.stage(id, attempt, Stage.FAILED, getString(R.string.io_failed))
        } catch (e: Exception) {
            if (e is SourceUnavailable && e.resource == R.string.waiting_wifi &&
                dao.stage(id, attempt, Stage.WAITING_WIFI) == 1) return
            if (e is SourceUnavailable && e.retryAt != null) {
                val now = System.currentTimeMillis()
                val retryAt = maxOf(now + 2000, e.retryAt)
                val problem = getString(R.string.retry_later)
                if (retryAt - now <= 15 * 60_000 && row.retries < 3)
                    dao.scheduleRetry(id, attempt, problem, retryAt)
                else dao.deferToServer(id, attempt, problem, retryAt)
                return
            }
            val message =
                when (e) {
                    is SourceUnavailable -> getString(e.resource)
                    is SecurityException -> getString(R.string.folder_revoked)
                    else ->
                        e.message?.takeIf {
                            it.length < 120 && it.any { c -> c in 'А'..'я' } && !it.contains('/')
                        } ?: getString(R.string.media_failed)
                }
            dao.stage(id, attempt, Stage.FAILED, message)
        } finally {
            val interrupted = !currentCoroutineContext().isActive
            withContext(NonCancellable + Dispatchers.IO) {
                val state = dao.job(id)?.stage
                if (state in listOf(Stage.COMPLETE, Stage.CANCELLED)) app.sourceLinks.forget(id)
                if (state == Stage.CANCELLED) {
                    // Keep a failed cleanup journal for recovery if a provider went offline.
                    runCatching { app.media.cleanCancelled(id) }
                } else if (
                    state !in
                        listOf(
                            Stage.QUEUED,
                            Stage.PAUSED,
                            Stage.NEEDS_SOURCE,
                            Stage.WAITING_STORAGE,
                            Stage.WAITING_WIFI,
                            Stage.WAITING_NETWORK,
                            Stage.INTERRUPTED,
                        ) && !(interrupted && state == Stage.DOWNLOADING) && dao.pending(id) == null
                )
                    app.media.clearStaging(id)
            }
        }
    }

    fun close(reschedule: Boolean = false) {
        if (rescheduleOnStop != null) return
        rescheduleOnStop = reschedule
        if (initializedWifi) {
            connectivity.unregisterNetworkCallback(wifiCallback)
            initializedWifi = false
        }
        scope.cancel()
    }
}
