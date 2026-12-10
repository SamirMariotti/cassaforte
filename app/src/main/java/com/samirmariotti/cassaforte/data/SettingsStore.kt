package com.samirmariotti.cassaforte.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val autoLockSeconds: Int = 60
)

private val Context.settingsDataStore by preferencesDataStore(name = "cassaforte_settings")

class SettingsStore(private val context: Context) {

    val settings: Flow<AppSettings> = context.settingsDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { p ->
            val theme = runCatching {
                ThemeMode.valueOf(p[KEY_THEME] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM)
            AppSettings(
                theme = theme,
                dynamicColor = p[KEY_DYNAMIC] ?: true,
                autoLockSeconds = p[KEY_AUTO_LOCK] ?: 60
            )
        }

    suspend fun setTheme(mode: ThemeMode) {
        context.settingsDataStore.edit { it[KEY_THEME] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_DYNAMIC] = enabled }
    }

    suspend fun setAutoLockSeconds(seconds: Int) {
        context.settingsDataStore.edit { it[KEY_AUTO_LOCK] = seconds }
    }

    companion object {
        private val KEY_THEME = stringPreferencesKey("theme")
        private val KEY_DYNAMIC = booleanPreferencesKey("dynamic_color")
        private val KEY_AUTO_LOCK = intPreferencesKey("auto_lock_seconds")
    }
}
