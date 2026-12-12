package com.frame.eclipse.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore

private val Context.settings by preferencesDataStore("frame")

class Preferences(private val context: Context) {
    companion object {
        val theme = stringPreferencesKey("theme")
        val preferredHeight = intPreferencesKey("preferred_height")
        val completionSound = booleanPreferencesKey("completion_sound")
        val haptics = booleanPreferencesKey("haptics")
        val wifi = booleanPreferencesKey("wifi")
        val seek = intPreferencesKey("seek")
        val hold = floatPreferencesKey("hold")
        val destination = stringPreferencesKey("destination")
        val currentAudio = stringPreferencesKey("current_audio")
        val repeatMode = intPreferencesKey("repeat_mode")
        val shuffleEnabled = booleanPreferencesKey("shuffle_enabled")
        val audioSpeed = floatPreferencesKey("audio_speed")
        val shuffleOrder = stringPreferencesKey("shuffle_order")
        val audioQueue = stringPreferencesKey("audio_queue")
    }

    suspend fun saveQueue(
        ids: List<String>,
        current: String?,
        repeat: Int,
        shuffle: Boolean,
        speed: Float,
        order: List<String>,
    ) {
        context.settings.edit {
            it[shuffleOrder] = order.joinToString(",")
            it[audioQueue] = ids.joinToString(",")
            it[currentAudio] = current.orEmpty()
            it[repeatMode] = repeat
            it[shuffleEnabled] = shuffle
            it[audioSpeed] = speed
        }
    }

    val values = context.settings.data

    suspend fun <T> set(key: androidx.datastore.preferences.core.Preferences.Key<T>, value: T) {
        context.settings.edit { it[key] = value }
    }
}
