package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hakimiPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hakimi_soccer_prefs"
)

class PreferencesStore(private val context: Context) {

    private object Keys {
        val ACTIVE_SEASON_ID = stringPreferencesKey("active_season_id")
        val LAST_BACKUP_MILLIS = longPreferencesKey("last_backup_millis")
        val CUSTOM_LOGO_PATH = stringPreferencesKey("custom_logo_path")
    }

    val activeSeasonId: Flow<String?> = context.hakimiPrefsDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_SEASON_ID]
    }

    val lastBackupMillis: Flow<Long?> = context.hakimiPrefsDataStore.data.map { prefs ->
        prefs[Keys.LAST_BACKUP_MILLIS]
    }

    val customLogoPath: Flow<String?> = context.hakimiPrefsDataStore.data.map { prefs ->
        prefs[Keys.CUSTOM_LOGO_PATH]
    }

    suspend fun setActiveSeasonId(id: String) {
        context.hakimiPrefsDataStore.edit { it[Keys.ACTIVE_SEASON_ID] = id }
    }

    suspend fun setLastBackupMillis(millis: Long) {
        context.hakimiPrefsDataStore.edit { it[Keys.LAST_BACKUP_MILLIS] = millis }
    }

    suspend fun setCustomLogoPath(path: String?) {
        context.hakimiPrefsDataStore.edit { prefs ->
            if (path.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_LOGO_PATH)
            } else {
                prefs[Keys.CUSTOM_LOGO_PATH] = path
            }
        }
    }
}
