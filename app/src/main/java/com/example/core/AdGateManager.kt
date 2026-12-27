package com.example.core

import android.app.Activity
import com.example.data.model.AdsConfig
import com.example.data.model.UserProfile

/**
 * Centralized fail-closed Ad & Pro access gate tied strictly to the authoritative subscription state.
 * If verification state is missing, expired, or tampered, defaults safely to FREE (ads enabled, Pro locked).
 */
object AdGateManager {
    fun isServerVerifiedSubscribed(profile: UserProfile?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (profile == null) return false
        val serverExpMs = profile.subscriptionExpiresAt?.toDate()?.time
        if (profile.isSubscribed && profile.subscriptionStatus.equals("active", ignoreCase = true)) {
            if (serverExpMs != null && serverExpMs > nowMillis) return true
        }
        // Backward compatibility with existing active Firestore planExpiresAt verified records
        return profile.hasActivePaidPlan(nowMillis)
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
        if (isSubscribed || !adsConfig.adsEnabled || !adsConfig.interstitialEnabled || activity == null) {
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
