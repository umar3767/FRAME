package com.frame.eclipse

import android.app.Application
import androidx.room.Room
import com.frame.eclipse.data.*
import com.frame.eclipse.acquisition.*

class FrameApp : Application() {
    val db by lazy { Room.databaseBuilder(this, FrameDb::class.java, "frame.db").build() }
    val media by lazy { MediaRepository(this, db) }
    val prefs by lazy { Preferences(this) }
    val engine by lazy { Engine(this) }
}
