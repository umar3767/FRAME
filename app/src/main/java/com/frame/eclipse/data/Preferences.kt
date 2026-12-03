package com.frame.eclipse.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.settings by preferencesDataStore("frame")
class Preferences(private val context: Context) {
    companion object {
        val theme = stringPreferencesKey("theme")
        val wifi = booleanPreferencesKey("wifi")
        val seek = intPreferencesKey("seek")
        val hold = floatPreferencesKey("hold")
        val destination = stringPreferencesKey("destination")
        val audioQueue = stringPreferencesKey("audio_queue")
    }
    val values = context.settings.data
    suspend fun <T> set(key: androidx.datastore.preferences.core.Preferences.Key<T>, value: T) {
        context.settings.edit { it[key] = value }
    }
}
