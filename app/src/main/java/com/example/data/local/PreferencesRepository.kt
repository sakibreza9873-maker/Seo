package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.minesafDataStore: DataStore<Preferences> by preferencesDataStore(name = "minesaf_ai_prefs")

data class UserAppPreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val cloudSyncEnabled: Boolean = true,
    val googleDriveSyncEnabled: Boolean = false,
    val googleDriveAccountEmail: String = "",
    val lowDataMode: Boolean = false,
    val smartRetryEnabled: Boolean = true,
    val lastBackupTimestamp: Long = 0L
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CLOUD_SYNC = booleanPreferencesKey("cloud_sync_enabled")
        val DRIVE_SYNC = booleanPreferencesKey("google_drive_sync_enabled")
        val DRIVE_EMAIL = stringPreferencesKey("google_drive_account_email")
        val LOW_DATA = booleanPreferencesKey("low_data_mode")
        val SMART_RETRY = booleanPreferencesKey("smart_retry_enabled")
        val LAST_BACKUP = longPreferencesKey("last_backup_timestamp")
    }

    val preferencesFlow: Flow<UserAppPreferences> = context.minesafDataStore.data.map { prefs ->
        val modeName = prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name
        val themeMode = enumValues<ThemeMode>().firstOrNull { it.name == modeName } ?: ThemeMode.LIGHT
        UserAppPreferences(
            themeMode = themeMode,
            cloudSyncEnabled = prefs[Keys.CLOUD_SYNC] ?: true,
            googleDriveSyncEnabled = prefs[Keys.DRIVE_SYNC] ?: false,
            googleDriveAccountEmail = prefs[Keys.DRIVE_EMAIL] ?: "",
            lowDataMode = prefs[Keys.LOW_DATA] ?: false,
            smartRetryEnabled = prefs[Keys.SMART_RETRY] ?: true,
            lastBackupTimestamp = prefs[Keys.LAST_BACKUP] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.minesafDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) {
        context.minesafDataStore.edit { it[Keys.CLOUD_SYNC] = enabled }
    }

    suspend fun setGoogleDriveSyncEnabled(enabled: Boolean, accountEmail: String? = null) {
        context.minesafDataStore.edit { prefs ->
            prefs[Keys.DRIVE_SYNC] = enabled
            if (accountEmail != null) {
                prefs[Keys.DRIVE_EMAIL] = accountEmail
            }
        }
    }

    suspend fun setLowDataMode(enabled: Boolean) {
        context.minesafDataStore.edit { it[Keys.LOW_DATA] = enabled }
    }

    suspend fun setSmartRetryEnabled(enabled: Boolean) {
        context.minesafDataStore.edit { it[Keys.SMART_RETRY] = enabled }
    }

    suspend fun setLastBackupTimestamp(millis: Long) {
        context.minesafDataStore.edit { it[Keys.LAST_BACKUP] = millis }
    }
}
