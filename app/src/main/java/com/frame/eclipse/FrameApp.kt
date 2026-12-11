package com.frame.eclipse

import android.app.Application
import androidx.room.Room
import com.frame.eclipse.acquisition.*
import com.frame.eclipse.data.*
import kotlinx.coroutines.*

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
        startup.start()
    }

    fun interruptTransfer(id: String, attempt: Int, reschedule: Boolean = false) {
        storageScope.launch {
            val dao = db.catalog()
            if (dao.interruptAttempt(id, attempt) == 1 && reschedule)
                dao.resumeAfterSystemStop(id, attempt)
        }
    }

    fun savePosition(id: String, ms: Long) {
        storageScope.launch { db.catalog().position(id, ms, System.currentTimeMillis()) }
    }

    internal val transfers by lazy { TransferControl(this) }
    internal val transferWriter = kotlinx.coroutines.sync.Mutex()
    internal val sourceLinks = SourceLinks()
    val db by lazy { Room.databaseBuilder(this, FrameDb::class.java, "frame.db").build() }
    val media by lazy { MediaRepository(this, db) }
    val prefs by lazy { Preferences(this) }
    val covers by lazy { CoverStore(this) }
    val engine by lazy { Engine(this) }
}
