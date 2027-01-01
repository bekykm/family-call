package com.familycall.launcher.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Settings(
    /** Empty means: SOS opens the phone dialer. */
    val sosNumber: String = "",
    val keepScreenOnWhileCharging: Boolean = true,
    val keepVolumeMax: Boolean = true,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
    private val sosNumber = stringPreferencesKey("sos_number")
    private val keepScreenOn = booleanPreferencesKey("keep_screen_on")
    private val keepVolumeMax = booleanPreferencesKey("keep_volume_max")

    val settings: Flow<Settings> = context.dataStore.data.map { prefs ->
        Settings(
            sosNumber = prefs[sosNumber] ?: "",
            keepScreenOnWhileCharging = prefs[keepScreenOn] ?: true,
            keepVolumeMax = prefs[keepVolumeMax] ?: true,
        )
    }

    suspend fun setSosNumber(value: String) {
        context.dataStore.edit { prefs -> prefs[sosNumber] = value }
    }

    suspend fun setKeepScreenOn(value: Boolean) {
        context.dataStore.edit { prefs -> prefs[keepScreenOn] = value }
    }

    suspend fun setKeepVolumeMax(value: Boolean) {
        context.dataStore.edit { prefs -> prefs[keepVolumeMax] = value }
    }
}
