package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * Remote global billing control config synced live from Firestore `app_config/billing_config`.
 * Enforces dynamic visibility for Google Play Billing (AutoPay subscriptions),
 * plus Test Mode isolation to allowlisted test users ONLY.
 */
@Keep
@IgnoreExtraProperties
data class BillingEnvironmentConfig(
    val googlePlayEnabled: Boolean = true,
    val environmentMode: String = "live", // "live" | "test"
    val taxMode: String = "add_gst", // "inclusive" | "add_gst"
    val testUserAllowlist: List<String> = emptyList()
) {
    @get:Exclude
    val isGlobalTestMode: Boolean
        get() = environmentMode.equals("test", ignoreCase = true)

    fun isAllowlistedTestUser(uid: String, email: String): Boolean {
        if (testUserAllowlist.isEmpty()) return false
        val cleanUid = uid.trim().lowercase()
        val cleanEmail = email.trim().lowercase()
        return testUserAllowlist.any { raw ->
            val entry = raw.trim().lowercase()
            entry.isNotEmpty() && (entry == cleanUid || (cleanEmail.isNotEmpty() && entry == cleanEmail))
        }
    }

    /**
     * In Test Mode, only allowlisted test users can execute real sandbox/test transactions;
     * non-allowlisted users never receive fake unlocks or bypasses.
     */
    fun canUserTransact(uid: String, email: String): Boolean {
        return if (isGlobalTestMode) isAllowlistedTestUser(uid, email) else true
    }

    fun isTargetAudienceAllowed(
        targetAudience: String,
        allowedUsers: List<String>,
        uid: String,
        email: String
    ): Boolean {
        if (!targetAudience.equals("selected", ignoreCase = true)) return true
        val cleanUid = uid.trim().lowercase()
        val cleanEmail = email.trim().lowercase()
        return allowedUsers.any { raw ->
            val entry = raw.trim().lowercase()
            entry.isNotEmpty() && (entry == cleanUid || (cleanEmail.isNotEmpty() && entry == cleanEmail))
        }
    }
}

/**
 * Strict transaction state machine record stored at `users/{uid}/transactions/{txId}`.
 * Valid states: PENDING -> SUCCESS | FAILED | CANCELLED. Never grants access on PENDING, FAILED, or CANCELLED.
 */
@Keep
@IgnoreExtraProperties
data class BillingTransaction(
    @DocumentId val txId: String = "",
    val type: String = TYPE_SUBSCRIPTION, // "subscription" | "GIFT"
    val gateway: String = GATEWAY_GOOGLE_PLAY, // "google_play" | "ADMIN_GIFT"
    val planId: String = "",
    val planName: String = "",
    val productId: String = "",
    val basePlanId: String = "",
    val billingType: String = BILLING_AUTOPAY, // "autopay" | "gift"
    val amountInr: Int = 0,
    val status: String = STATUS_PENDING, // PENDING | SUCCESS | FAILED | CANCELLED | REVOKED
    val purchaseToken: String = "",
    val isTrial: Boolean = false,
    val trialFeeInr: Int = 0,
    val recurringAmountInr: Int = 0,
    val durationDays: Int = 0,
    val aiCreditsGranted: Int = 0,
    val note: String = "",
    val giftedBy: String = "",
    val orderDocId: String = "",
    val orderId: String = "",
    val promoCode: String = "",
    val failureReason: String = "",
    val isRenewal: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val isAdminGift: Boolean
        get() = gateway.equals(GATEWAY_ADMIN_GIFT, ignoreCase = true) ||
            type.equals(TYPE_GIFT, ignoreCase = true) ||
            billingType.equals(BILLING_GIFT, ignoreCase = true)

    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_SUCCESS = "SUCCESS"
        const val STATUS_FAILED = "FAILED"
        const val STATUS_CANCELLED = "CANCELLED"
        const val STATUS_REVOKED = "REVOKED"
        const val TYPE_SUBSCRIPTION = "subscription"
        const val TYPE_GIFT = "GIFT"
        const val GATEWAY_GOOGLE_PLAY = "google_play"
        const val GATEWAY_ADMIN_GIFT = "ADMIN_GIFT"
        const val BILLING_AUTOPAY = "autopay"
        const val BILLING_GIFT = "gift"
    }
}

data class TrialEligibilityState(
    val loading: Boolean = false,
    val checked: Boolean = false,
    val eligible: Boolean = false,
    val hasUsedTrial: Boolean = false,
    val reason: String = ""
)

data class PlayOfferPricingInfo(
    val baseFormattedPrice: String = "",
    val trialFormattedPrice: String = "",
    val hasIntroTrialOffer: Boolean = false
)

data class BillingLaunchResult(
    val launched: Boolean,
    val message: String,
    val txId: String = ""
)

data class BillingSyncSummary(
    val recoveredSubscriptions: Int = 0,
    val expiredOrFailedRenewals: Int = 0,
    val message: String = ""
)

@Keep
@IgnoreExtraProperties
data class PromoCode(
    @DocumentId val id: String = "",
    val code: String = "",
    val discountType: String = "percent", // "percent" | "flat"
    val discountValue: Double = 0.0,
    val scope: String = "both", // "app_subscriptions" | "both"
    val minOrderValue: Double = 0.0,
    val maxTotalUses: Int = 0,
    val maxUsesPerUser: Int = 1,
    val usedCount: Int = 0,
    val expiresAtMillis: Long = 0L,
    val active: Boolean = true,
    val visibility: String = "public",
    val notes: String = ""
)

