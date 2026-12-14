package com.frame.eclipse

import android.app.Application
import androidx.room.Room
import com.frame.eclipse.acquisition.*
import com.frame.eclipse.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn

class FrameApp : Application() {
    private val storageScope =
        kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() +
                kotlinx.coroutines.Dispatchers.IO.limitedParallelism(1)
        )
    val startup by lazy {
        storageScope.async {
            media.recover()
            db.catalog().interrupt()
        }
    }

    override fun onCreate() {
        super.onCreate()
        storageScope.launch {
            try {
                startup.await()
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                return@launch
            }
            while (isActive) {
                try {
                    completions.run()
                } catch (_: android.database.SQLException) {
                    // A temporarily full or unavailable database retains pending delivery rows.
                    delay(30_000)
                }
            }
        }
    }

    internal val playbackOwner = com.frame.eclipse.playback.PlaybackOwner()

    private var lastQueueWrite: Job? = null

    @androidx.annotation.MainThread
    internal fun saveAudioQueue(ids: List<String>, current: String?, repeat: Int, shuffle: Boolean,
        speed: Float, order: List<String>) {
        val previous = lastQueueWrite
        lastQueueWrite = storageScope.launch {
            previous?.join()
            prefs.saveQueue(ids, current, repeat, shuffle, speed, order)
        }
    }

    private var lastPositionWrite: Job? = null

    @androidx.annotation.MainThread
    internal fun savePosition(id: String, ms: Long, meaningful: Boolean, complete: Boolean?) {
        val previous = lastPositionWrite
        val playedAt = if (meaningful) System.currentTimeMillis() else null
        lastPositionWrite = storageScope.launch {
            previous?.join()
            db.catalog().savePlayback(id, ms, playedAt, complete)
        }
    }

    internal val completions by lazy { CompletionDispatcher(this) }
    internal val transfers by lazy { TransferControl(this) }
    internal val transferWriter = kotlinx.coroutines.sync.Mutex()
    internal val sourceLinks = SourceLinks()
    val db by lazy { Room.databaseBuilder(this, FrameDb::class.java, "frame.db").build() }
    val media by lazy { MediaRepository(this, db) }
    val prefs by lazy { Preferences(this) }
    internal val settings by lazy {
        prefs.values.retryWhen { failure, attempt ->
            if (failure !is java.io.IOException) return@retryWhen false
            if (attempt == 0L) emit(androidx.datastore.preferences.core.emptyPreferences())
            delay(5000)
            true
        }.stateIn(storageScope + Dispatchers.IO, SharingStarted.Eagerly, null)
    }
    private val coverStore = lazy { CoverStore(this) }
    val covers by coverStore

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (coverStore.isInitialized() && level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            covers.trimMemory(background = level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
        }
    }

    val engine by lazy { Engine(this) }
}
