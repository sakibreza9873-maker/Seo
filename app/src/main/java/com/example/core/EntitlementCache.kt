package com.example.core

import android.content.Context
import com.example.data.model.UserProfile

enum class AdEligibilityState {
    CHECKING,
    SHOW_ADS,
    HIDE_ADS
}

data class CachedEntitlement(
    val uid: String = "",
    val isSubscribed: Boolean = false,
    val isTrialActive: Boolean = false,
    val hasUsedTrial: Boolean = false,
    val expiresAtMillis: Long = 0L,
    val activePlanId: String = "",
    val activePlanName: String = "",
    val subscriptionStatus: String = "free"
) {
    fun isEntitledNow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (uid.isBlank()) return false
        val statusLower = subscriptionStatus.trim().lowercase()
        if (statusLower in setOf("expired", "revoked", "on_hold")) return false
        val activeFlag = isSubscribed || isTrialActive || statusLower in setOf("active", "trialing", "autopay_active")
        if (!activeFlag) return false
        return expiresAtMillis <= 0L || expiresAtMillis > nowMillis
    }
}

/**
 * Persists lightweight entitlement metadata keyed by UID so cold launch NEVER flashes ads
 * to an active subscriber or trial user while Firestore hydrates.
 * Never resolves to SHOW_ADS until a fresh UserProfile resolves for the signed-in UID.
 */
object EntitlementCache {
    private const val PREFS_NAME = "skripzo_entitlement_cache"
    private const val KEY_UID = "uid"
    private const val KEY_SUBSCRIBED = "is_subscribed"
    private const val KEY_TRIAL_ACTIVE = "is_trial_active"
    private const val KEY_USED_TRIAL = "has_used_trial"
    private const val KEY_EXPIRES_MS = "expires_at_ms"
    private const val KEY_PLAN_ID = "active_plan_id"
    private const val KEY_PLAN_NAME = "active_plan_name"
    private const val KEY_STATUS = "subscription_status"

    fun readCached(context: Context, uid: String): CachedEntitlement? {
        if (uid.isBlank()) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedUid = prefs.getString(KEY_UID, "").orEmpty()
        if (cachedUid != uid) return null
        return CachedEntitlement(
            uid = cachedUid,
            isSubscribed = prefs.getBoolean(KEY_SUBSCRIBED, false),
            isTrialActive = prefs.getBoolean(KEY_TRIAL_ACTIVE, false),
            hasUsedTrial = prefs.getBoolean(KEY_USED_TRIAL, false),
            expiresAtMillis = prefs.getLong(KEY_EXPIRES_MS, 0L),
            activePlanId = prefs.getString(KEY_PLAN_ID, "").orEmpty(),
            activePlanName = prefs.getString(KEY_PLAN_NAME, "").orEmpty(),
            subscriptionStatus = prefs.getString(KEY_STATUS, "free").orEmpty()
        )
    }

    /**
     * Synchronous startup state before network profile arrives:
     * returns HIDE_ADS immediately if cached entitlement for this UID is still active,
     * otherwise CHECKING (never SHOW_ADS on cold launch before server profile is read!).
     */
    fun initialState(context: Context, uid: String, nowMillis: Long = System.currentTimeMillis()): AdEligibilityState {
        val cached = readCached(context, uid) ?: return AdEligibilityState.CHECKING
        return if (cached.isEntitledNow(nowMillis)) AdEligibilityState.HIDE_ADS else AdEligibilityState.CHECKING
    }

    fun updateFromProfile(context: Context, uid: String, profile: UserProfile?) {
        if (uid.isBlank() || profile == null) return
        val effectiveExp = maxOf(
            profile.expiresAtMillis,
            profile.subscriptionExpiresAt?.toDate()?.time ?: 0L,
            profile.planExpiresAt?.toDate()?.time ?: 0L
        )
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_UID, uid)
            .putBoolean(KEY_SUBSCRIBED, profile.isSubscribed)
            .putBoolean(KEY_TRIAL_ACTIVE, profile.isTrialActive)
            .putBoolean(KEY_USED_TRIAL, profile.hasUsedTrial)
            .putLong(KEY_EXPIRES_MS, effectiveExp)
            .putString(KEY_PLAN_ID, profile.activePlanId.ifBlank { profile.planId })
            .putString(KEY_PLAN_NAME, profile.activePlanName.ifBlank { profile.planName })
            .putString(KEY_STATUS, profile.subscriptionStatus)
            .apply()
    }

    fun clear(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }
}
