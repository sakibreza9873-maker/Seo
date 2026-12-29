package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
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
    val autoRetryExtractionsEnabled: Boolean = true,
    val lastBackupTimestamp: Long = 0L,
    val hiddenPaymentRecordIds: Set<String> = emptySet(),
    val defaultLanguageLock: String = "Hinglish",
    val ttsSpeed: Float = 1.0f,
    val ttsMuted: Boolean = false,
    val reducedMotion: Boolean = false,
    val hasSeenOnboarding: Boolean = false
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("kriptcheck_theme_mode_v1")
        val CLOUD_SYNC = booleanPreferencesKey("cloud_sync_enabled")
        val DRIVE_SYNC = booleanPreferencesKey("google_drive_sync_enabled")
        val DRIVE_EMAIL = stringPreferencesKey("google_drive_account_email")
        val LOW_DATA = booleanPreferencesKey("low_data_mode")
        val SMART_RETRY = booleanPreferencesKey("smart_retry_enabled")
        val AUTO_RETRY_EXTRACTIONS = booleanPreferencesKey("auto_retry_extractions_enabled")
        val LAST_BACKUP = longPreferencesKey("last_backup_timestamp")
        val HIDDEN_PAYMENT_IDS = stringSetPreferencesKey("hidden_payment_record_ids")
        val DEFAULT_LANG_LOCK = stringPreferencesKey("skripzo_default_lang_lock")
        val TTS_SPEED = floatPreferencesKey("skripzo_tts_speed")
        val TTS_MUTED = booleanPreferencesKey("skripzo_tts_muted")
        val REDUCED_MOTION = booleanPreferencesKey("skripzo_reduced_motion")
        val HAS_SEEN_ONBOARDING = booleanPreferencesKey("skripzo_has_seen_onboarding_v1")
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
                autoRetryExtractionsEnabled = prefs[Keys.AUTO_RETRY_EXTRACTIONS] ?: true,
                lastBackupTimestamp = prefs[Keys.LAST_BACKUP] ?: 0L,
                hiddenPaymentRecordIds = prefs[Keys.HIDDEN_PAYMENT_IDS] ?: emptySet(),
                defaultLanguageLock = prefs[Keys.DEFAULT_LANG_LOCK] ?: "Hinglish",
                ttsSpeed = (prefs[Keys.TTS_SPEED] ?: 1.0f).coerceIn(0.75f, 1.5f),
                ttsMuted = prefs[Keys.TTS_MUTED] ?: false,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                hasSeenOnboarding = prefs[Keys.HAS_SEEN_ONBOARDING] ?: false
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.minesafDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultLanguageLock(language: String) {
        context.minesafDataStore.edit { it[Keys.DEFAULT_LANG_LOCK] = language.trim().ifBlank { "Hinglish" } }
    }

    suspend fun setTtsSpeed(speed: Float) {
        context.minesafDataStore.edit { it[Keys.TTS_SPEED] = speed.coerceIn(0.75f, 1.5f) }
    }

    suspend fun setTtsMuted(muted: Boolean) {
        context.minesafDataStore.edit { it[Keys.TTS_MUTED] = muted }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.minesafDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setHasSeenOnboarding(seen: Boolean) {
        context.minesafDataStore.edit { it[Keys.HAS_SEEN_ONBOARDING] = seen }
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

    suspend fun setAutoRetryExtractionsEnabled(enabled: Boolean) {
        context.minesafDataStore.edit { it[Keys.AUTO_RETRY_EXTRACTIONS] = enabled }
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
        val existingCreatedMs = prefs.getLong("${KEY_CREATED_AT_MS_PREFIX}$uid", 0L)
        val profileCreatedMs = profile.createdAt?.toDate()?.time ?: 0L
        val resolvedCreatedMs = when {
            profileCreatedMs > 0L -> profileCreatedMs
            existingCreatedMs > 0L -> existingCreatedMs
            else -> System.currentTimeMillis()
        }
        val onboardingSeen = profile.hasCompletedOnboarding ||
            prefs.getBoolean("${KEY_ONBOARDING_SEEN_PREFIX}$uid", false)
        val guideSeen = profile.hasSeenAppGuide ||
            prefs.getBoolean("${KEY_APP_GUIDE_SEEN_PREFIX}$uid", false)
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
            .putString(KEY_REFERRED_BY_UID, profile.referredByUid)
            .putString(KEY_REFERRED_BY_NAME, profile.referredByName)
            .putBoolean(KEY_REFERRAL_BLOCKED, profile.referralBlocked)
            .putBoolean("${KEY_ONBOARDING_SEEN_PREFIX}$uid", onboardingSeen)
            .putBoolean("${KEY_APP_GUIDE_SEEN_PREFIX}$uid", guideSeen)
            .apply {
                if (profile.hasDismissedReferralPrompt || profile.referredByCode.isNotBlank()) {
                    putBoolean("${KEY_NEW_USER_REF_POPUP_DISMISSED_PREFIX}$uid", true)
                    putBoolean("${KEY_NEW_USER_REF_POPUP_PENDING_PREFIX}$uid", false)
                }
            }
            .putLong(KEY_CREATED_AT_MS, resolvedCreatedMs)
            .putLong("${KEY_CREATED_AT_MS_PREFIX}$uid", resolvedCreatedMs)
            .putLong(KEY_VERIFIED_AT_MS, System.currentTimeMillis())
            .apply()
    }

    fun hasSeenOnboarding(uid: String): Boolean {
        if (uid.isBlank()) return false
        return prefs.getBoolean("${KEY_ONBOARDING_SEEN_PREFIX}$uid", false)
    }

    fun setHasSeenOnboarding(uid: String, seen: Boolean = true) {
        if (uid.isBlank()) return
        prefs.edit().putBoolean("${KEY_ONBOARDING_SEEN_PREFIX}$uid", seen).apply()
    }

    fun hasSeenAppGuide(uid: String): Boolean {
        if (uid.isBlank()) return false
        return prefs.getBoolean("${KEY_APP_GUIDE_SEEN_PREFIX}$uid", false)
    }

    fun setHasSeenAppGuide(uid: String, seen: Boolean = true) {
        if (uid.isBlank()) return
        prefs.edit().putBoolean("${KEY_APP_GUIDE_SEEN_PREFIX}$uid", seen).apply()
    }

    fun markBrandNewUserCreated(uid: String, createdAtMillis: Long = System.currentTimeMillis()) {
        if (uid.isBlank()) return
        val alreadyDismissed = prefs.getBoolean("${KEY_NEW_USER_REF_POPUP_DISMISSED_PREFIX}$uid", false)
        prefs.edit()
            .putLong(KEY_CREATED_AT_MS, createdAtMillis)
            .putLong("${KEY_CREATED_AT_MS_PREFIX}$uid", createdAtMillis)
            .putBoolean("${KEY_NEW_USER_REF_POPUP_PENDING_PREFIX}$uid", !alreadyDismissed)
            .apply()
    }

    fun shouldShowNewUserReferralPopup(uid: String): Boolean {
        if (uid.isBlank()) return false
        val dismissed = prefs.getBoolean("${KEY_NEW_USER_REF_POPUP_DISMISSED_PREFIX}$uid", false)
        if (dismissed) return false
        return prefs.getBoolean("${KEY_NEW_USER_REF_POPUP_PENDING_PREFIX}$uid", false)
    }

    fun dismissNewUserReferralPopupPermanently(uid: String) {
        if (uid.isBlank()) return
        prefs.edit()
            .putBoolean("${KEY_NEW_USER_REF_POPUP_DISMISSED_PREFIX}$uid", true)
            .putBoolean("${KEY_NEW_USER_REF_POPUP_PENDING_PREFIX}$uid", false)
            .apply()
    }

    fun getAccountCreatedAtMillis(uid: String): Long {
        if (uid.isBlank()) return 0L
        val perUid = prefs.getLong("${KEY_CREATED_AT_MS_PREFIX}$uid", 0L)
        if (perUid > 0L) return perUid
        return prefs.getLong(KEY_CREATED_AT_MS, 0L)
    }

    fun loadVerifiedProfile(uid: String, currentDeviceId: String): UserProfile? {
        return runCatching {
            val cachedUid = prefs.getString(KEY_UID, null) ?: return@runCatching null
            if (cachedUid != uid) return@runCatching null
            val cachedDevice = prefs.getString(KEY_DEVICE_ID, null).orEmpty().ifBlank { currentDeviceId }

            val expiresMs = prefs.getLong(KEY_PLAN_EXPIRES_MS, 0L)
            val createdMs = getAccountCreatedAtMillis(cachedUid)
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
                referredByUid = prefs.getString(KEY_REFERRED_BY_UID, "").orEmpty(),
                referredByName = prefs.getString(KEY_REFERRED_BY_NAME, "").orEmpty(),
                referralBlocked = prefs.getBoolean(KEY_REFERRAL_BLOCKED, false),
                activeDeviceId = cachedDevice,
                hasCompletedOnboarding = hasSeenOnboarding(cachedUid),
                hasSeenAppGuide = hasSeenAppGuide(cachedUid),
                hasDismissedReferralPrompt = prefs.getBoolean("${KEY_NEW_USER_REF_POPUP_DISMISSED_PREFIX}$cachedUid", false),
                createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else null
            )
        }.getOrNull()
    }

    fun clear() {
        // Keep per-UID permanent popup dismissal flags and creation timestamps intact across sign-outs
        prefs.edit()
            .remove(KEY_UID)
            .remove(KEY_DEVICE_ID)
            .remove(KEY_EMAIL)
            .remove(KEY_FIRST_NAME)
            .remove(KEY_LAST_NAME)
            .remove(KEY_UNIQUE_USER_ID)
            .remove(KEY_YOUTUBE_HANDLE)
            .remove(KEY_PLAN_ID)
            .remove(KEY_PLAN_NAME)
            .remove(KEY_PLAN_EXPIRES_MS)
            .remove(KEY_REFERRAL_CODE)
            .remove(KEY_REFERRED_BY_CODE)
            .remove(KEY_REFERRED_BY_UID)
            .remove(KEY_REFERRED_BY_NAME)
            .remove(KEY_REFERRAL_BLOCKED)
            .remove(KEY_VERIFIED_AT_MS)
            .apply()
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
        private const val KEY_REFERRED_BY_UID = "referred_by_uid"
        private const val KEY_REFERRED_BY_NAME = "referred_by_name"
        private const val KEY_REFERRAL_BLOCKED = "referral_blocked"
        private const val KEY_CREATED_AT_MS = "created_at_ms"
        private const val KEY_CREATED_AT_MS_PREFIX = "created_at_ms_"
        private const val KEY_NEW_USER_REF_POPUP_PENDING_PREFIX = "new_user_ref_popup_pending_"
        private const val KEY_NEW_USER_REF_POPUP_DISMISSED_PREFIX = "new_user_ref_popup_dismissed_"
        private const val KEY_ONBOARDING_SEEN_PREFIX = "onboarding_seen_"
        private const val KEY_APP_GUIDE_SEEN_PREFIX = "app_guide_seen_"
        private const val KEY_VERIFIED_AT_MS = "verified_at_ms"
    }
}
