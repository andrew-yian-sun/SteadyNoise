package com.steady.noise

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

val Context.settingsDataStore by preferencesDataStore(name = "settings")

enum class StopMode {
    DURATION,
    UNTIL,
}

object UserPrefs {
    val noiseType = stringPreferencesKey("noise_type")
    val durationMinutes = intPreferencesKey("duration_minutes")
    val stopMode = stringPreferencesKey("stop_mode")
    val untilHour = intPreferencesKey("until_hour")
    val untilMinute = intPreferencesKey("until_minute")
    val tone = intPreferencesKey("tone")
    val fadeSeconds = intPreferencesKey("fade_seconds")
    val scheduleOn = booleanPreferencesKey("schedule_on")
    val scheduleStart = intPreferencesKey("schedule_start")
    val scheduleEnd = intPreferencesKey("schedule_end")
    val scheduleDays = stringPreferencesKey("schedule_days")

    const val DEFAULT_TONE = 50
    const val DEFAULT_FADE_SECONDS = 300
    const val MAX_FADE_SECONDS = 300
}
