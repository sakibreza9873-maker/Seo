package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.util.Date

private val Context.minesafDataStore: DataStore<Preferences> by preferencesDataStore(name = "minesaf_ai_prefs")

data class UserAppPreferences(
    val themeMode: ThemeMode = ThemeMode.DEFAULT,
    val cloudSyncEnabled: Boolean = true,
    val googleDriveSyncEnabled: Boolean = false,
    val googleDriveAccountEmail: String = "",
    val lowDataMode: Boolean = false,
    val smartRetryEnabled: Boolean = true,
    val lastBackupTimestamp: Long = 0L,
    val hiddenPaymentRecordIds: Set<String> = emptySet()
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
        val HIDDEN_PAYMENT_IDS = stringSetPreferencesKey("hidden_payment_record_ids")
    }

    val preferencesFlow: Flow<UserAppPreferences> = context.minesafDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            val themeMode = runCatching { ThemeMode.fromStoredName(prefs[Keys.THEME_MODE]) }.getOrDefault(ThemeMode.DEFAULT)
            UserAppPreferences(
                themeMode = themeMode,
                cloudSyncEnabled = prefs[Keys.CLOUD_SYNC] ?: true,
                googleDriveSyncEnabled = prefs[Keys.DRIVE_SYNC] ?: false,
                googleDriveAccountEmail = prefs[Keys.DRIVE_EMAIL] ?: "",
                lowDataMode = prefs[Keys.LOW_DATA] ?: false,
                smartRetryEnabled = prefs[Keys.SMART_RETRY] ?: true,
                lastBackupTimestamp = prefs[Keys.LAST_BACKUP] ?: 0L,
                hiddenPaymentRecordIds = prefs[Keys.HIDDEN_PAYMENT_IDS] ?: emptySet()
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

    suspend fun hidePaymentRecordId(recordKey: String) {
        val clean = recordKey.trim()
        if (clean.isBlank()) return
        context.minesafDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_PAYMENT_IDS] ?: emptySet()
            prefs[Keys.HIDDEN_PAYMENT_IDS] = current + clean
        }
    }

    suspend fun hidePaymentRecordIds(recordKeys: Set<String>) {
        val clean = recordKeys.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (clean.isEmpty()) return
        context.minesafDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_PAYMENT_IDS] ?: emptySet()
            prefs[Keys.HIDDEN_PAYMENT_IDS] = current + clean
        }
    }
}

/**
 * Lightweight synchronous session cache (<1ms read) used to open directly into the Studio
 * screen on launch without flashing a blank screen.
 * Background verification runs silently to sync account profile and membership status.
 */
class CachedSessionStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveVerifiedSession(uid: String, deviceId: String, profile: UserProfile) {
        prefs.edit()
            .putString(KEY_UID, uid)
            .putString(KEY_DEVICE_ID, deviceId)
            .putString(KEY_EMAIL, profile.email)
            .putString(KEY_FIRST_NAME, profile.firstName)
            .putString(KEY_LAST_NAME, profile.lastName)
            .putString(KEY_UNIQUE_USER_ID, profile.uniqueUserId)
            .putString(KEY_YOUTUBE_HANDLE, profile.youtubeHandle)
            .putString(KEY_PLAN_ID, profile.planId)
            .putString(KEY_PLAN_NAME, profile.planName)
            .putLong(KEY_PLAN_EXPIRES_MS, profile.planExpiresAt?.toDate()?.time ?: 0L)
            .putString(KEY_REFERRAL_CODE, profile.referralCode)
            .putString(KEY_REFERRED_BY_CODE, profile.referredByCode)
            .putBoolean(KEY_REFERRAL_BLOCKED, profile.referralBlocked)
            .putLong(KEY_VERIFIED_AT_MS, System.currentTimeMillis())
            .apply()
    }

    fun loadVerifiedProfile(uid: String, currentDeviceId: String): UserProfile? {
        return runCatching {
            val cachedUid = prefs.getString(KEY_UID, null) ?: return@runCatching null
            if (cachedUid != uid) return@runCatching null
            val cachedDevice = prefs.getString(KEY_DEVICE_ID, null).orEmpty().ifBlank { currentDeviceId }

            val expiresMs = prefs.getLong(KEY_PLAN_EXPIRES_MS, 0L)
            UserProfile(
                id = cachedUid,
                userId = cachedUid,
                firstName = prefs.getString(KEY_FIRST_NAME, "").orEmpty(),
                lastName = prefs.getString(KEY_LAST_NAME, "").orEmpty(),
                uniqueUserId = prefs.getString(KEY_UNIQUE_USER_ID, "").orEmpty(),
                youtubeHandle = prefs.getString(KEY_YOUTUBE_HANDLE, "").orEmpty(),
                email = prefs.getString(KEY_EMAIL, "").orEmpty(),
                planId = prefs.getString(KEY_PLAN_ID, "free").orEmpty().ifBlank { "free" },
                planName = prefs.getString(KEY_PLAN_NAME, "Free Plan").orEmpty().ifBlank { "Free Plan" },
                planExpiresAt = if (expiresMs > 0L) Timestamp(Date(expiresMs)) else null,
                referralCode = prefs.getString(KEY_REFERRAL_CODE, "").orEmpty(),
                referredByCode = prefs.getString(KEY_REFERRED_BY_CODE, "").orEmpty(),
                referralBlocked = prefs.getBoolean(KEY_REFERRAL_BLOCKED, false),
                activeDeviceId = cachedDevice
            )
        }.getOrNull()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "minesaf_cached_session_v1"
        private const val KEY_UID = "uid"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_EMAIL = "email"
        private const val KEY_FIRST_NAME = "first_name"
        private const val KEY_LAST_NAME = "last_name"
        private const val KEY_UNIQUE_USER_ID = "unique_user_id"
        private const val KEY_YOUTUBE_HANDLE = "youtube_handle"
        private const val KEY_PLAN_ID = "plan_id"
        private const val KEY_PLAN_NAME = "plan_name"
        private const val KEY_PLAN_EXPIRES_MS = "plan_expires_ms"
        private const val KEY_REFERRAL_CODE = "referral_code"
        private const val KEY_REFERRED_BY_CODE = "referred_by_code"
        private const val KEY_REFERRAL_BLOCKED = "referral_blocked"
        private const val KEY_VERIFIED_AT_MS = "verified_at_ms"
    }
}
