package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.livePinDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "livepin_settings"
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val SWIPE_GUARD_ENABLED = booleanPreferencesKey("swipe_guard_enabled")
        val PIN_EACH_SEPARATELY = booleanPreferencesKey("pin_each_separately")
        val SHOW_CHRONOMETER_IN_PILL = booleanPreferencesKey("show_chronometer_in_pill")
        val VIBRATE_ON_TRIGGER = booleanPreferencesKey("vibrate_on_trigger")
        val ACTIVE_FOCUS_TASK_ID = longPreferencesKey("active_focus_task_id")
    }

    val settingsFlow: Flow<LivePinSettings> = context.livePinDataStore.data.map { prefs ->
        LivePinSettings(
            swipeGuardEnabled = prefs[Keys.SWIPE_GUARD_ENABLED] ?: true,
            pinEachTaskSeparately = prefs[Keys.PIN_EACH_SEPARATELY] ?: false,
            showChronometerInPill = prefs[Keys.SHOW_CHRONOMETER_IN_PILL] ?: true,
            vibrateOnTrigger = prefs[Keys.VIBRATE_ON_TRIGGER] ?: true,
            activeFocusTaskId = prefs[Keys.ACTIVE_FOCUS_TASK_ID] ?: -1L
        )
    }

    suspend fun getSettingsOnce(): LivePinSettings = settingsFlow.first()

    suspend fun setSwipeGuardEnabled(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.SWIPE_GUARD_ENABLED] = enabled }
    }

    suspend fun setPinEachTaskSeparately(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.PIN_EACH_SEPARATELY] = enabled }
    }

    suspend fun setShowChronometerInPill(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.SHOW_CHRONOMETER_IN_PILL] = enabled }
    }

    suspend fun setVibrateOnTrigger(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.VIBRATE_ON_TRIGGER] = enabled }
    }

    suspend fun setActiveFocusTaskId(taskId: Long) {
        context.livePinDataStore.edit { it[Keys.ACTIVE_FOCUS_TASK_ID] = taskId }
    }
}
