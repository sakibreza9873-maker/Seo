package com.example.core

import android.app.Activity
import com.example.data.model.AdsConfig
import com.example.data.model.UserProfile

/**
 * Centralized fail-closed Ad & Pro access gate tied strictly to the authoritative subscription state.
 * If verification state is missing, expired, or tampered, defaults safely to FREE (ads enabled, Pro locked).
 */
object AdGateManager {
    private val ACTIVE_SUB_STATUSES = setOf("active", "trialing", "autopay_active")
    private val INACTIVE_SUB_STATUSES = setOf("expired", "revoked", "on_hold", "paused", "halted")

    fun isServerVerifiedSubscribed(profile: UserProfile?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (profile == null) return false
        val status = profile.subscriptionStatus.trim().lowercase()
        if (status in INACTIVE_SUB_STATUSES) return false
        val serverExpMs = when {
            profile.expiresAtMillis > 0L -> profile.expiresAtMillis
            profile.subscriptionExpiresAt != null -> profile.subscriptionExpiresAt.toDate().time
            profile.planExpiresAt != null -> profile.planExpiresAt.toDate().time
            else -> 0L
        }
        if ((profile.isSubscribed || profile.isTrialActive || status in ACTIVE_SUB_STATUSES) && serverExpMs > nowMillis) {
            return true
        }
        return profile.hasActivePaidPlan(nowMillis)
    }

    fun resolveEligibility(
        profile: UserProfile?,
        cachedEntitlement: CachedEntitlement?,
        nowMillis: Long = System.currentTimeMillis()
    ): AdEligibilityState {
        if (profile != null) {
            return if (isServerVerifiedSubscribed(profile, nowMillis)) {
                AdEligibilityState.HIDE_ADS
            } else {
                AdEligibilityState.SHOW_ADS
            }
        }
        if (cachedEntitlement != null && cachedEntitlement.isEntitledNow(nowMillis)) {
            return AdEligibilityState.HIDE_ADS
        }
        return AdEligibilityState.CHECKING
    }

    fun shouldShowAds(adsConfig: AdsConfig, profile: UserProfile?, isAdFreeFallback: Boolean): Boolean {
        if (!adsConfig.adsEnabled) return false
        val verifiedSubscribed = if (profile != null) {
            isServerVerifiedSubscribed(profile)
        } else {
            isAdFreeFallback
        }
        return !verifiedSubscribed
    }

    fun canOpenToolForTier(
        accessTier: String,
        isSubscribed: Boolean
    ): Boolean {
        return when (accessTier.lowercase()) {
            "paid_only" -> isSubscribed
            else -> true
        }
    }

    fun triggerInterstitialSafely(
        activity: Activity?,
        adsConfig: AdsConfig,
        isSubscribed: Boolean,
        placement: AdPlacement = AdPlacement.TOOLS_TRANSITION_INTERSTITIAL,
        onContinue: () -> Unit
    ) {
        if (isSubscribed ||
            MinesafAdManager.adEligibilityState != AdEligibilityState.SHOW_ADS ||
            !adsConfig.adsEnabled ||
            !adsConfig.interstitialEnabled ||
            activity == null
        ) {
            onContinue()
            return
        }
        runCatching {
            MinesafAdManager.showInterstitialIfReady(
                activity = activity,
                placement = placement,
                onComplete = onContinue
            )
        }.onFailure {
            onContinue()
        }
    }
}
