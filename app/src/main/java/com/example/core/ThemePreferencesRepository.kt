package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.augurThemeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "augur_appearance_prefs"
)

enum class ThemeMode(
    val storageKey: String,
    val label: String,
    val subtitle: String
) {
    SYSTEM("SYSTEM", "System default", "Follow your device appearance"),
    LIGHT("LIGHT", "Light", "Crisp daylight surfaces"),
    DARK("DARK", "Dark", "Deep midnight indigo");

    companion object {
        fun fromStorageKey(raw: String?): ThemeMode =
            entries.firstOrNull { it.storageKey.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

/**
 * Local DataStore persistence for user Appearance preference so the chosen theme
 * applies immediately on every app launch — including Splash and Sign-In — before
 * cloud profile sync completes.
 */
class ThemePreferencesRepository(private val context: Context) {

    private val themeKey = stringPreferencesKey("theme_mode_preference")

    /**
     * Emits the persisted ThemeMode, or null while initial disk read is still settling
     * if desired; defaults to [ThemeMode.SYSTEM] for new users.
     */
    val themeModeFlow: Flow<ThemeMode> = context.augurThemeDataStore.data.map { prefs ->
        ThemeMode.fromStorageKey(prefs[themeKey])
    }

    /**
     * Emits whether the user has previously stored a local preference explicitly.
     */
    val hasStoredPreferenceFlow: Flow<Boolean> = context.augurThemeDataStore.data.map { prefs ->
        prefs[themeKey] != null
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.augurThemeDataStore.edit { prefs ->
            prefs[themeKey] = mode.storageKey
        }
    }
}
