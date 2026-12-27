package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.roundToInt

enum class ThemeMode(
    val label: String,
    val isDark: Boolean,
    val tagline: String
) {
    OBSIDIAN_GLASS("Obsidian Glass", isDark = true, tagline = "Soft Glass • Teal & Blue"),
    MINT_BREEZE("Mint Breeze", isDark = false, tagline = "Fresh Emerald Air"),
    CLEAN_PAPER("Clean Paper", isDark = false, tagline = "Crisp Studio White"),
    BLUSH_STUDIO("Blush Studio", isDark = false, tagline = "Rose & Soft Pearl"),
    SKY_SLATE("Sky Slate", isDark = false, tagline = "Nordic Ice Indigo"),
    OBSIDIAN_GOLD("Obsidian Gold", isDark = true, tagline = "Matte Black & Gold"),
    NEON_NIGHT("Neon Night", isDark = true, tagline = "Cyber Midnight Cyan"),
    MIDNIGHT_ROSE("Midnight Rose", isDark = true, tagline = "Studio Dark Crimson");

    companion object {
        val DEFAULT: ThemeMode = OBSIDIAN_GLASS

        fun fromStoredName(raw: String?): ThemeMode {
            if (raw.isNullOrBlank()) return DEFAULT
            return when (raw.uppercase()) {
                "LIGHT", "SYSTEM" -> MINT_BREEZE
                "DARK" -> OBSIDIAN_GLASS
                else -> entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEFAULT
            }
        }
    }
}

enum class PlatformPreset(
    val label: String,
    val chipLabel: String = label,
    val shortSkipLabel: String = label,
    val skipsDescription: Boolean = false
) {
    ALL_PLATFORMS("All Platforms", "All\nPlatforms", "All", skipsDescription = false),
    YOUTUBE_LONG("YouTube Long", "YouTube\nLong", "YouTube Long", skipsDescription = false),
    YOUTUBE_SHORTS("YouTube Shorts", "YouTube\nShorts", "Shorts", skipsDescription = false),
    INSTAGRAM_REELS("IG Reels / Instagram", "IG Reels /\nInstagram", "IG Reels", skipsDescription = true),
    FACEBOOK("Facebook", "Facebook", "Facebook", skipsDescription = false),
    X_TWITTER("X (Twitter)", "X\n(Twitter)", "X", skipsDescription = true),
    SNAPCHAT("Snapchat", "Snapchat", "Snapchat", skipsDescription = true);

    companion object {
        val GENERAL: PlatformPreset get() = ALL_PLATFORMS

        fun fromLabel(raw: String): PlatformPreset = entries.firstOrNull {
            it.label.equals(raw, ignoreCase = true) ||
                (raw.equals("IG Reels", ignoreCase = true) && it == INSTAGRAM_REELS) ||
                (raw.equals("General", ignoreCase = true) && it == ALL_PLATFORMS) ||
                (raw.equals("X", ignoreCase = true) && it == X_TWITTER)
        } ?: ALL_PLATFORMS
    }
}

enum class EditTarget(val label: String, val shortLabel: String) {
    TITLE("Title", "Title"),
    DESCRIPTION("Description", "Desc"),
    HASHTAGS("Hashtags", "# Tags"),
    KEYWORDS("Keywords", "Keys"),
    POLL("Community Poll", "Poll"),
    COMMENT("Pinned Comment", "Comment"),
    SCRIPT("Script", "Script")
}

@Keep
@IgnoreExtraProperties
data class QueuedPlanEntry(
    val planId: String = "",
    val planName: String = "",
    val durationDays: Long = 30L,
    val dailyCredits: Long = 40L,
    val paymentId: String = "",
    val subscriptionId: String = "",
    val amountInr: Long = 0L,
    val queuedAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val age: Long = 18L,
    val uniqueUserId: String = "",
    val youtubeHandle: String = "",
    val email: String = "",
    val planId: String = "free",
    val planName: String = "Free Plan",
    val dailyPlanQuota: Long = 3L,
    val dailyFreeCredits: Long = 3L,
    val paidCredits: Long = 0L,
    val lastResetDate: String = "",
    val planExpiresAt: Timestamp? = null,
    val paidCreditsExpiresAt: Timestamp? = null,
    val queuedPlans: List<QueuedPlanEntry> = emptyList(),
    val lastPaymentId: String = "",
    val activeSubscriptionId: String = "",
    val totalPaidInr: Long = 0L,
    val successfulPaymentsCount: Long = 0L,
    val referralCode: String = "",
    val referredByCode: String = "",
    val referredByUid: String = "",
    val referredByName: String = "",
    val referralBlocked: Boolean = false,
    val teamOwnerUid: String = "",
    val teamOwnerInitials: String = "",
    val teamOwnerName: String = "",
    val teamOwnerEmail: String = "",
    val teamMembershipId: String = "",
    val teamCreditLimit: Long = 0L,
    val teamCreditsUsed: Long = 0L,
    val teamAccessActive: Boolean = false,
    val teamAccessId: String = "",
    val teamSecretCode: String = "",
    val activeDeviceId: String = "",
    val boundDeviceName: String = "",
    val primaryPhone: String = "",
    val backupPhone: String = "",
    val isBlockedFromOrders: Boolean = false,
    val blockReason: String = "",
    val isSubscribed: Boolean = false,
    val subscriptionStatus: String = "free",
    val subscriptionExpiresAt: Timestamp? = null,
    val aiCreditsRemaining: Long = 0L,
    val uploadStreakCount: Long = 0L,
    val lastUploadDoneDate: String = "",
    val blocked: Boolean = false,
    val syncEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalCredits: Int
        get() = (dailyFreeCredits + paidCredits).toInt().coerceAtLeast(0)

    val fullName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Creator" }

    val isAdsEnabled: Boolean
        get() = !hasActivePaidPlan()

    fun shouldShowAds(adsConfig: AdsConfig, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return adsConfig.adsEnabled && !hasActivePaidPlan(nowMillis)
    }

    fun hasActivePaidPlan(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (planId == "free" || planId.isBlank()) return false
        val expiresMs = planExpiresAt?.toDate()?.time ?: return false
        return expiresMs > nowMillis
    }

    fun hasBackupPlan(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return hasActivePaidPlan(nowMillis) && queuedPlans.isNotEmpty()
    }

    fun activeAndBackupPlanCount(nowMillis: Long = System.currentTimeMillis()): Int {
        val activeCount = if (hasActivePaidPlan(nowMillis)) 1 else 0
        val backupCount = if (activeCount == 1) queuedPlans.size.coerceAtMost(MAX_BACKUP_PLANS) else 0
        return activeCount + backupCount
    }

    fun hasReachedMaxPlanLimit(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return hasActivePaidPlan(nowMillis) && queuedPlans.size >= MAX_BACKUP_PLANS
    }

    fun activePlanDaysRemaining(nowMillis: Long = System.currentTimeMillis()): Int {
        val expiresMs = planExpiresAt?.toDate()?.time ?: return 0
        val diff = expiresMs - nowMillis
        if (diff <= 0L) return 0
        return ((diff + 86_399_999L) / 86_400_000L).toInt().coerceAtLeast(1)
    }

    companion object {
        const val MAX_TOTAL_PLANS_PER_ACCOUNT = 2
        const val MAX_BACKUP_PLANS = 1
        const val MAX_PLANS_LIMIT_MESSAGE =
            "Only 2 plans are allowed per account — 1 Active plan and 1 Backup plan, no more than that."
    }
}

data class SubscriptionPlanConfig(
    val id: String,
    val name: String,
    val durationDays: Int,
    val priceInr: Int,
    val gstPercent: Int = 18,
    val dailyCredits: Int = 40,
    val aiCredits: Int = 0,
    val dailyToolLimit: Int = 0, // 0 = Unlimited
    val processingTier: String = "Standard", // Standard, Priority, VIP
    val features: List<String> = emptyList(),
    val tagline: String = "",
    val badge: String = "",
    val enabled: Boolean = true
) {
    val effectiveAiCredits: Int
        get() = if (aiCredits > 0) aiCredits else (dailyCredits * durationDays).coerceAtLeast(dailyCredits)

    val effectiveFeatures: List<String>
        get() = features.filter { it.isNotBlank() }.ifEmpty {
            listOf(
                "100% Ad-Free Studio & expanded full-screen workspace",
                "$effectiveAiCredits AI credits included for this plan",
                if (dailyToolLimit <= 0) "Unlimited daily creator tool usage" else "$dailyToolLimit daily tool runs",
                "$processingTier processing queue speed"
            )
        }
    val gstAmountInr: Int
        get() = ((priceInr * gstPercent) / 100.0).roundToInt()

    val totalPayableInr: Int
        get() = priceInr + gstAmountInr

    fun gstAmountInr(gstOverride: Int): Int = ((priceInr * gstOverride.coerceIn(0, 50)) / 100.0).roundToInt()

    fun totalWithGstInr(gstOverride: Int): Int = priceInr + gstAmountInr(gstOverride)

    val durationLabel: String
        get() = when {
            durationDays >= 360 -> "1 Year / $durationDays Days"
            durationDays >= 85 -> "3 Months / $durationDays Days"
            durationDays >= 28 -> "1 Month / $durationDays Days"
            else -> "$durationDays Days"
        }
}

data class PlansConfig(
    val razorpayEnabled: Boolean = true,
    val razorpayKeyId: String = "",
    val razorpayMode: String = "test", // "test" or "live"
    val razorpayCheckoutMode: String = "sdk", // Enforced 100% In-App SDK
    val razorpayCheckoutUrl: String = "",
    val gstEnabled: Boolean = false,
    val gstPercent: Int = 0,
    val gstOffLabel: String = "GST FREE — Special Gift From SKRIPZO!",
    val plans: List<SubscriptionPlanConfig> = defaultSubscriptionPlans(0)
) {
    val effectiveGstPercent: Int
        get() = if (gstEnabled) gstPercent.coerceIn(0, 30) else 0

    val effectiveGstOffLabel: String
        get() = gstOffLabel.trim().ifBlank { "GST FREE — Special Gift From SKRIPZO!" }

    val sanitizedRazorpayKeyId: String
        get() = razorpayKeyId.replace(Regex("\\s+"), "").trim()

    val effectiveMode: String
        get() {
            val clean = sanitizedRazorpayKeyId
            return when {
                clean.startsWith("rzp_live_") -> "live"
                clean.startsWith("rzp_test_") -> "test"
                razorpayMode.equals("live", ignoreCase = true) -> "live"
                else -> "test"
            }
        }

    val hasValidRazorpayKey: Boolean
        get() {
            val clean = sanitizedRazorpayKeyId
            return Regex("^rzp_(test|live)_[A-Za-z0-9]{10,}$").matches(clean) &&
                clean != "rzp_test_MinesafAI123456"
        }

    val maskedRazorpayKeyId: String
        get() {
            val clean = sanitizedRazorpayKeyId
            if (clean.length <= 12) return clean
            return "${clean.take(10)}••••${clean.takeLast(4)}"
        }

    // In-app Razorpay SDK Checkout only — never redirect users to external checkout websites
    val useRedirectCheckout: Boolean
        get() = false
}

data class PaymentCheckoutReceipt(
    val success: Boolean,
    val subscriptionId: String,
    val paymentId: String,
    val planId: String,
    val planName: String,
    val baseAmountInr: Int,
    val gstAmountInr: Int,
    val totalAmountInr: Int,
    val queued: Boolean,
    val mode: String,
    val message: String,
    val cancelled: Boolean = false,
    val promoCode: String = "",
    val discountAmountInr: Int = 0,
    val gstEnabled: Boolean = false,
    val gstPercent: Int = 0,
    val gstOffLabel: String = "GST FREE — Special Gift From SKRIPZO!",
    val aiCreditsGranted: Int = 0,
    val durationDays: Int = 30
)

/**
 * Live Admin-configurable payment & subscription ledger record stored in `payment_records/{docId}`.
 */
@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val subscriptionId: String = "",
    val paymentId: String = "",
    val orderId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val userPhone: String = "",
    val planId: String = "",
    val planName: String = "",
    val durationDays: Long = 30L,
    val baseAmountInr: Long = 0L,
    val promoCode: String = "",
    val discountAmountInr: Long = 0L,
    val gstEnabled: Boolean = false,
    val gstPercent: Long = 0L,
    val gstOffLabel: String = "",
    val gstAmountInr: Long = 0L,
    val amountInr: Long = 0L,
    val creditsGranted: Long = 0L,
    val aiCreditsGranted: Long = 0L,
    val mode: String = "test",
    val status: String = "initiated", // initiated, pending, successful, failed
    val queued: Boolean = false,
    val signature: String = "",
    val verificationMethod: String = "razorpay_sdk",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isCancelledAttempt: Boolean
        get() = status.equals("failed", ignoreCase = true) &&
            adminNote.contains("cancel", ignoreCase = true)
}

/**
 * Live centralized Studio, Usage Limits, Hashtag Slider & App Feature Controls synced from `app_config/studio_controls`.
 */
data class StudioControlsConfig(
    val dailyLimitEnabled: Boolean = false,
    val dailyFreeLimit: Int = 10,
    val dailyPaidLimit: Int = 100,
    val aiRequestsPerMinute: Int = 5,
    val midnightResetEnabled: Boolean = true,
    val minHashtags: Int = CoreEngineConstants.HASHTAGS_MIN_COUNT,
    val maxHashtags: Int = CoreEngineConstants.HASHTAGS_MAX_COUNT,
    val defaultHashtags: Int = CoreEngineConstants.HASHTAGS_MAX_COUNT,
    val allowTitleOutput: Boolean = true,
    val allowDescriptionOutput: Boolean = true,
    val allowKeywordsOutput: Boolean = true,
    val allowHashtagsOutput: Boolean = true,
    val allowPollOutput: Boolean = true,
    val pasteLinkEnabled: Boolean = true,
    val uploadVideoEnabled: Boolean = true,
    val plansSectionEnabled: Boolean = true,
    val referralSectionEnabled: Boolean = true,
    val toolsSectionEnabled: Boolean = true,
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "SKRIPZO Studio is undergoing quick maintenance. We will be right back shortly.",
    val announcementBanner: String = "",
    val announcementUrl: String = ""
) {
    val safeMinHashtags: Int get() = minHashtags.coerceIn(1, 50)
    val safeMaxHashtags: Int get() = maxHashtags.coerceIn(safeMinHashtags, 50)
    val safeDefaultHashtags: Int get() = defaultHashtags.coerceIn(safeMinHashtags, safeMaxHashtags)

    // Core Engine 1.0 enforces 3–5 clean topic hashtags to prevent tag stuffing;
    // keep slider range, active counter badge, and generation cap strictly synchronized.
    val safeCoreMinHashtags: Int
        get() = safeMinHashtags.coerceIn(CoreEngineConstants.HASHTAGS_MIN_COUNT, CoreEngineConstants.HASHTAGS_MAX_COUNT)
    val safeCoreMaxHashtags: Int
        get() = safeMaxHashtags.coerceIn(safeCoreMinHashtags, CoreEngineConstants.HASHTAGS_MAX_COUNT)
    val safeCoreDefaultHashtags: Int
        get() = safeDefaultHashtags.coerceIn(safeCoreMinHashtags, safeCoreMaxHashtags)
}

/**
 * Live Admin-configurable AdMob settings synced from `app_config/ads`.
 * Ships pre-configured with Google Mobile Ads official Android Test Ad Unit IDs.
 */
data class AdsConfig(
    val adsEnabled: Boolean = true,
    val appOpenEnabled: Boolean = true,
    val rewardedEnabled: Boolean = true,
    val bannerEnabled: Boolean = true,
    val nativeEnabled: Boolean = true,
    val interstitialEnabled: Boolean = true,
    val appOpenAdUnitId: String = TEST_APP_OPEN_AD_UNIT_ID,
    val rewardedAdUnitId: String = TEST_REWARDED_AD_UNIT_ID,
    val bannerAdUnitId: String = TEST_BANNER_AD_UNIT_ID,
    val nativeAdUnitId: String = TEST_NATIVE_AD_UNIT_ID,
    val interstitialAdUnitId: String = TEST_INTERSTITIAL_AD_UNIT_ID,
    val nativeInterval: Int = 4,
    val interstitialCooldownSec: Int = 90,
    val appOpenCooldownSec: Int = 120
) {
    companion object {
        const val TEST_APP_OPEN_AD_UNIT_ID = "ca-app-pub-3940256099942544/9257395921"
        const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
        const val TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
        const val TEST_NATIVE_AD_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"
        const val TEST_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    }
}

fun defaultSubscriptionPlans(gstPercent: Int = 0): List<SubscriptionPlanConfig> = listOf(
    SubscriptionPlanConfig(
        id = "plan_15d",
        name = "15-Day Ad-Free Starter",
        durationDays = 15,
        priceInr = 49,
        gstPercent = gstPercent,
        dailyCredits = 20,
        aiCredits = 150,
        dailyToolLimit = 0,
        processingTier = "Standard",
        features = listOf(
            "100% Ad-Free Studio & expanded workspace",
            "150 AI credits valid for 15 days",
            "Unlimited daily offline creator tools",
            "Standard AI processing speed"
        ),
        tagline = "Zero ads • Full creator tools • 15 days",
        badge = "Starter",
        enabled = true
    ),
    SubscriptionPlanConfig(
        id = "plan_1m",
        name = "1-Month Ad-Free Creator",
        durationDays = 30,
        priceInr = 149,
        gstPercent = gstPercent,
        dailyCredits = 40,
        aiCredits = 400,
        dailyToolLimit = 0,
        processingTier = "Priority",
        features = listOf(
            "100% Ad-Free Studio & full-screen workspace",
            "400 AI credits for scripts, hooks & SEO",
            "Unlimited daily creator tool usage",
            "Priority AI processing queue"
        ),
        tagline = "Zero ads • Full creator tools • 30 days",
        badge = "MOST POPULAR",
        enabled = true
    ),
    SubscriptionPlanConfig(
        id = "plan_3m",
        name = "3-Month Ad-Free Pro",
        durationDays = 90,
        priceInr = 299,
        gstPercent = gstPercent,
        dailyCredits = 80,
        aiCredits = 1500,
        dailyToolLimit = 0,
        processingTier = "Priority",
        features = listOf(
            "100% Ad-Free Studio & full-screen workspace",
            "1,500 AI credits across 90 days",
            "Unlimited daily creator tool usage",
            "Priority AI processing & instant export"
        ),
        tagline = "Zero ads • Best value quarterly pack • 90 days",
        badge = "BEST VALUE",
        enabled = true
    ),
    SubscriptionPlanConfig(
        id = "plan_1y",
        name = "1-Year Ad-Free Studio",
        durationDays = 365,
        priceInr = 899,
        gstPercent = gstPercent,
        dailyCredits = 200,
        aiCredits = 8000,
        dailyToolLimit = 0,
        processingTier = "VIP",
        features = listOf(
            "100% Ad-Free Studio for a full year",
            "8,000 AI credits across 365 days",
            "Unlimited daily creator tool usage",
            "VIP fastest AI processing queue"
        ),
        tagline = "Zero ads • Full year creator studio • 365 days",
        badge = "YEARLY VIP",
        enabled = true
    )
)

data class ReferralConfig(
    val globalEnabled: Boolean = true,
    val codePrefix: String = "fsqnov",
    val downloadPageUrl: String = "https://minesaf.in/download",
    val commissionPercent: Int = 10,
    val firstSubRewardInr: Int = 30,
    val bonus15DayInr: Int = 0,
    val bonus1MonthInr: Int = 29,
    val bonus3MonthInr: Int = 99,
    val bonus1YearInr: Int = 189,
    val holdDays: Int = 0,
    val minVoucherInr: Int = 51,
    val minBankUpiInr: Int = 100,
    val maxBankUpiInr: Int = 50000,
    val withdrawWindowEnabled: Boolean = true,
    val withdrawStartDay: Int = 25,
    val withdrawEndDay: Int = 29,
    val withdrawAllowedDaysCsv: String = ""
) {
    val effectiveCommissionPercent: Int
        get() = commissionPercent.coerceIn(1, 90)

    val effectiveFirstSubRewardInr: Int
        get() = firstSubRewardInr.coerceAtLeast(1)

    fun calculateCommissionInr(paidAmountInr: Int, fallbackPlanPriceInr: Int = 149): Int {
        val base = when {
            paidAmountInr > 0 -> paidAmountInr
            fallbackPlanPriceInr > 0 -> fallbackPlanPriceInr
            else -> 149
        }
        return ((base * effectiveCommissionPercent) / 100.0).roundToInt().coerceAtLeast(1)
    }

    fun bonusForPlan(planId: String, planDurationDays: Int = 30, paidAmountInr: Int = 0): Int {
        if (paidAmountInr > 0) {
            return calculateCommissionInr(paidAmountInr, paidAmountInr)
        }
        val estimatedPriceInr = when {
            planId == "plan_1y" || planDurationDays >= 300 -> 899
            planId == "plan_3m" || planDurationDays in 60..299 -> 299
            planId == "plan_1m" || planDurationDays in 25..59 -> 149
            planId == "plan_15d" || planDurationDays in 1..24 -> 49
            else -> 299
        }
        return calculateCommissionInr(estimatedPriceInr, estimatedPriceInr)
    }

    fun allowedWithdrawalDaysSet(): Set<Int> {
        val customDays = withdrawAllowedDaysCsv
            .split(",", " ", ";")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..31 }
            .toSet()
        if (customDays.isNotEmpty()) return customDays
        val start = withdrawStartDay.coerceIn(1, 31)
        val end = withdrawEndDay.coerceIn(1, 31)
        return if (start <= end) {
            (start..end).toSet()
        } else {
            ((start..31) + (1..end)).toSet()
        }
    }

    fun currentDayOfMonth(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Kolkata"))
        cal.timeInMillis = nowMillis
        return cal.get(java.util.Calendar.DAY_OF_MONTH)
    }

    fun isWithdrawalOpenToday(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!withdrawWindowEnabled) return true
        val today = currentDayOfMonth(nowMillis)
        return today in allowedWithdrawalDaysSet()
    }

    fun withdrawalWindowLabel(): String {
        if (!withdrawWindowEnabled) return "Open all month"
        val customDays = withdrawAllowedDaysCsv
            .split(",", " ", ";")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..31 }
            .distinct()
            .sorted()
        if (customDays.isNotEmpty()) {
            return if (customDays.size > 1 && customDays.last() - customDays.first() == customDays.size - 1) {
                "${ordinalDay(customDays.first())} to ${ordinalDay(customDays.last())} of every month"
            } else {
                customDays.joinToString(", ") { ordinalDay(it) } + " of every month"
            }
        }
        val start = withdrawStartDay.coerceIn(1, 31)
        val end = withdrawEndDay.coerceIn(1, 31)
        return "${ordinalDay(start)} to ${ordinalDay(end)} of every month"
    }

    fun lockedWindowBeforeStartLabel(): String {
        val start = withdrawStartDay.coerceIn(1, 31)
        return if (start > 1) {
            "1st to ${ordinalDay(start - 1)}"
        } else {
            "outside allowed dates"
        }
    }

    private fun ordinalDay(day: Int): String {
        val suffix = when {
            day in 11..13 -> "th"
            day % 10 == 1 -> "st"
            day % 10 == 2 -> "nd"
            day % 10 == 3 -> "rd"
            else -> "th"
        }
        return "$day$suffix"
    }

    fun buildShareLink(code: String): String {
        val base = downloadPageUrl.trim().ifBlank { "https://minesaf.in/download" }
        val sep = if (base.contains("?")) "&" else "?"
        return "$base${sep}ref=$code"
    }
}

@Keep
@IgnoreExtraProperties
data class ReferralReward(
    @DocumentId val id: String = "",
    val referrerUid: String = "",
    val referrerCode: String = "",
    val referrerName: String = "",
    val refereeUid: String = "",
    val refereeName: String = "",
    val planId: String = "",
    val planName: String = "",
    val paymentId: String = "",
    val paymentRecordDocId: String = "",
    val bonusInr: Long = 0L,
    val paidAmountInr: Long = 0L,
    val commissionBaseAmount: Long = 0L,
    val commissionPercent: Int = 10,
    val commissionCredited: Double = 0.0,
    val seqNumber: Long = 0L,
    val prevTxHash: String = "",
    val txHash: String = "",
    val status: String = "in_progress", // in_progress, pending_hold, unlocked, cancelled
    val unlocksAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isUnlockedNow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (status == "cancelled" || status == "in_progress") return false
        return status == "unlocked" || (status == "pending_hold" && unlocksAtMillis > 0L && nowMillis >= unlocksAtMillis)
    }

    fun daysRemainingToUnlock(nowMillis: Long = System.currentTimeMillis()): Int {
        if (isUnlockedNow(nowMillis) || status == "in_progress") return 0
        val diff = unlocksAtMillis - nowMillis
        return ((diff + 86_399_999L) / 86_400_000L).toInt().coerceAtLeast(1)
    }
}

@Keep
@IgnoreExtraProperties
data class WithdrawalRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val referralCode: String = "",
    val type: String = "voucher", // voucher, upi, bank
    val amountInr: Long = 0L,
    val voucherBrand: String = "",
    val upiId: String = "",
    val bankAccountNumber: String = "",
    val ifscCode: String = "",
    val accountHolderName: String = "",
    val seqNumber: Long = 0L,
    val prevTxHash: String = "",
    val txHash: String = "",
    val verifiedUnlockedInr: Long = 0L,
    val verifiedReservedInr: Long = 0L,
    val status: String = "pending", // pending, processing, successful, rejected
    val voucherCode: String = "",
    val utrNumber: String = "",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletLedgerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val seqNumber: Long = 1L,
    val txType: String = "commission_credit", // referral_link, commission_credit, commission_reversal, commission_restore, withdrawal_request, withdrawal_refund, subscription_activate
    val deltaInr: Long = 0L,
    val balanceAfterInr: Long = 0L,
    val refId: String = "",
    val actorUid: String = "",
    val prevTxHash: String = "",
    val txHash: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SecurityTamperAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val category: String = "withdrawal_balance_tamper",
    val severity: String = "high", // warning, high, critical
    val summary: String = "",
    val details: String = "",
    val deviceId: String = "",
    val status: String = "flagged", // flagged, reviewed, blocked_user
    @ServerTimestamp val createdAt: Timestamp? = null
)

val VOUCHER_BRANDS = listOf("Flipkart", "Amazon", "Zomato", "Swiggy", "PhonePe")

@Keep
@IgnoreExtraProperties
data class PendingSubscriptionReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val whatsappNumber: String = "",
    val paymentStatus: String = "pending", // pending, failed
    val subscriptionId: String = "",
    val planId: String = "plan_1m",
    val planName: String = "",
    val amountPaidInr: Long = 0L,
    val paymentReference: String = "",
    val issueNote: String = "",
    val status: String = "pending", // pending, resolved, rejected
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun normalizeReportWhatsappNumber(raw: String): String {
    val trimmed = raw.trim()
    val digitsOnly = trimmed.filter { it.isDigit() }
    return when {
        digitsOnly.isEmpty() -> ""
        trimmed.startsWith("+") -> "+$digitsOnly"
        digitsOnly.length == 10 -> "+91 $digitsOnly"
        else -> "+$digitsOnly"
    }
}

/**
 * Returns null if the WhatsApp number is valid, or an exact user-facing inline validation error message explaining why it is invalid.
 */
fun validateReportWhatsappNumber(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) {
        return "WhatsApp number is required so Admin can verify your payment and contact you."
    }
    if (!trimmed.all { it.isDigit() || it == '+' || it == ' ' || it == '-' || it == '(' || it == ')' }) {
        return "Invalid characters — enter only digits (and optional + country code) for your WhatsApp number."
    }
    val digits = trimmed.filter { it.isDigit() }
    if (digits.isEmpty()) {
        return "WhatsApp number is required — please enter your 10-digit WhatsApp number."
    }
    if (digits.length < 10) {
        return "Too short (${digits.length} digits entered) — enter a valid 10-digit WhatsApp number (or 10–15 digits with country code)."
    }
    if (digits.length > 15) {
        return "Too long (${digits.length} digits entered) — WhatsApp number must be between 10 and 15 digits."
    }
    if (digits.toSet().size <= 1) {
        return "Please enter a real active WhatsApp number, not repeated digits."
    }
    if (digits.length == 10 && digits[0] !in '6'..'9') {
        return "10-digit Indian WhatsApp number must start with 6, 7, 8, or 9 (or prefix with your +country code)."
    }
    if (digits.length == 12 && digits.startsWith("91") && digits[2] !in '6'..'9') {
        return "Indian WhatsApp number (+91) must have a 10-digit mobile number starting with 6, 7, 8, or 9."
    }
    return null
}

fun isValidReportWhatsappNumber(raw: String): Boolean =
    validateReportWhatsappNumber(raw) == null

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "general", // general, subscription, referral, withdrawal, alert
    val actionUrl: String = "",
    val read: Boolean = false,
    val isBroadcast: Boolean = false,
    val targetPlan: String = "all", // "all", "free", "paid"
    val sentBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CreditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "usage", // usage, reset, plan_upgrade, plan_queued, admin_adjust
    val delta: Long = 0L,
    val title: String = "",
    val modelUsed: String = "",
    val amountInr: Long = 0L,
    val paymentId: String = "",
    val expiresAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectBackup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val platform: String = PlatformPreset.YOUTUBE_LONG.label,
    val inputLanguage: String = "Auto-Detect",
    val outputLanguage: String = "English",
    val aiEngine: String = "RankIQ",
    val scriptText: String = "",
    val titles: List<String> = emptyList(),
    val description: String = "",
    val hashtags: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val qualityNote: String = "",
    val aspectRatio: String = "SEO",
    val favorite: Boolean = false,
    val versionNumber: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AiEngineConfig(
    val id: String,
    val displayName: String,
    val badge: String,
    val description: String,
    val textModelId: String,
    val creditCost: Int = 1,
    val enabled: Boolean = true,
    val requiresSubscription: Boolean = false,
    val disabledReason: String = ""
) {
    val effectiveDisabledReason: String
        get() = disabledReason.trim().ifBlank { "Disabled by Admin • Select an enabled model" }

    /**
     * Returns true if this module requires an active subscription and the user is currently on the Free plan.
     * Note: When [hasActiveSubscription] is true, ALL 4 modules are automatically unlocked.
     */
    fun isLockedForUser(hasActiveSubscription: Boolean): Boolean {
        return requiresSubscription && !hasActiveSubscription
    }
}

data class ApiProvidersConfig(
    val backendBaseUrl: String = "",
    val textProvider: String = "gemini",
    val textModel: String = "gemini-2.5-flash",
    val useServerTextApi: Boolean = false,
    val extractionProvider: String = "gemini",
    val extractionEndpoint: String = "",
    val useServerExtractionApi: Boolean = false,
    val pasteLinkEnabled: Boolean = true,
    val pasteLinkLockMessage: String = ""
) {
    val hasValidHttpsBackend: Boolean
        get() = backendBaseUrl.trim().startsWith("https://")

    val hasCustomExtractionEndpoint: Boolean
        get() = extractionEndpoint.trim().startsWith("https://")

    val effectivePasteLinkLockMessage: String
        get() = pasteLinkLockMessage.trim().ifBlank {
            "Use VoxIQ media upload (up to 1 GB), Mic, or Write Script below to continue."
        }
}

@Keep
@IgnoreExtraProperties
data class AiProviderAdminSecrets(
    val secretType: String = "ai_providers",
    val textProvider: String = "gemini",
    val textApiKey: String = "",
    val thumbnailProvider: String = "",
    val thumbnailApiKey: String = "",
    val extractionProvider: String = "gemini",
    val extractionEndpoint: String = "",
    val extractionApiKey: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val action: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val mode: String = "test",
    val keyIdMasked: String = "",
    val hasKeySecret: Boolean = false,
    val hasWebhookSecret: Boolean = false,
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class PromoConfig(
    val enabled: Boolean = false,
    val title: String = "SKRIPZO Studio",
    val subtitle: String = "VoxIQ media extraction, RankIQ script intelligence, and creator rewards.",
    val imageUrl: String = "",
    val actionLabel: String = "Learn More",
    val redirectUrl: String = "https://minesaf.in",
    val audience: String = "all"
)

data class SupportConfig(
    val helpUrl: String = "https://minesaf.in/help",
    val helpLabel: String = "Open Help Center",
    val supportUrl: String = "https://minesaf.in/support",
    val supportEmail: String = "support@minesaf.in",
    val supportLabel: String = "Contact Support"
) {
    val effectiveHelpUrl: String
        get() = helpUrl.trim().ifBlank { supportUrl.trim().ifBlank { "https://minesaf.in/help" } }
}

data class CmsConfig(
    val aboutUs: String = defaultAboutUs(),
    val terms: String = defaultTerms(),
    val privacy: String = defaultPrivacy(),
    val refundPolicy: String = defaultRefundPolicy(),
    val disclaimer: String = defaultDisclaimer(),
    val contactUs: String = defaultContactUs(),
    val faq: String = defaultFaq()
)

data class PolicyViolationAlert(
    val detectedToken: String,
    val canonicalCategory: String,
    val severityLabel: String = "YouTube Policy Violation / Monetization Risk",
    val reasonExplanation: String,
    val safeAlternatives: List<String>,
    val isObfuscatedBypass: Boolean = false
)

data class KeywordCategoryGroup(
    val categoryTitle: String,
    val items: List<String>
)

data class UserActivityTrendPoint(
    val dateKey: String,
    val shortLabel: String,
    val dailyActiveCount: Int,
    val authSessionsCount: Int,
    val generationEventsCount: Int
)

data class DailyRevenueTrendPoint(
    val dateKey: String,
    val shortLabel: String,
    val revenueInr: Long,
    val transactionCount: Int
)

data class StudioGenerationResult(
    val projectId: String = "",
    val titles: List<String> = emptyList(),
    val pairedTitlesWithHashtag: List<String> = emptyList(),
    val titleScores: List<TitleScoreDetail> = emptyList(),
    val bestRecommendedTitleIndex: Int = 0,
    val favoriteTitleIndex: Int = -1,
    val description: String = "",
    val hashtags: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val keywordCategoryGroups: List<KeywordCategoryGroup> = emptyList(),
    val policyAlerts: List<PolicyViolationAlert> = emptyList(),
    val qualityAlignmentScore: Int = 0,
    val seoSyncNote: String = "",
    val outputLanguage: String = "English",
    val aiEngineName: String = "RankIQ",
    val versionNumber: Int = 1,
    val contextV1: CoreContextV1 = CoreContextV1(),
    val trendsUrl: String = "",
    val trendsWorldwideUrl: String = "",
    val estimateLabel: String = CoreEngineConstants.ESTIMATE_LABEL,
    val agencyPackAngles: List<AgencyAngleDraft> = emptyList(),
    val agencyPackBundle: AgencyPackBundle = AgencyPackBundle(),
    val agencyPackUnlocked: Boolean = false,
    val hookIqOpeningHooks: List<String> = emptyList(),
    val cutIqShortsBeats: List<String> = emptyList(),
    val communityPoll: CommunityPollDraft? = null,
    val scanIqResult: ScanIqVerificationResult? = null,
    val exportBundleJson: String = "",
    val fromTasteCache: Boolean = false,
    val chunkCount: Int = 1,
    val timestampsPreserved: Boolean = false,
    val pinnedComment: String = ""
)

data class ScriptAnalysisResult(
    val hookStrengthScore: Int,
    val clarityScore: Int,
    val estimatedRuntimeSeconds: Int,
    val searchIntent: String,
    val keyTopics: List<String>,
    val suggestions: List<String>,
    val policyAlerts: List<PolicyViolationAlert> = emptyList(),
    val problemStatement: String = "",
    val benefitStatement: String = "",
    val feelingArc: List<String> = emptyList(),
    val psychologyScores: PsychologyScores = PsychologyScores(),
    val estimateLabel: String = CoreEngineConstants.ESTIMATE_LABEL
)

data class ChatEditMessage(
    val id: String,
    val fromUser: Boolean,
    val target: EditTarget,
    val text: String,
    val previewHeadline: String = "",
    val previewBody: String = "",
    val proposedItems: List<String> = emptyList(),
    val applyKind: String = "replace_target",
    val sourceInstruction: String = "",
    val applied: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

fun defaultAiEngines(): List<AiEngineConfig> = listOf(
    AiEngineConfig(
        id = "msr_hook",
        displayName = "HookIQ",
        badge = "Hook",
        description = "Value-first curiosity hooks & high-retention opening structure",
        textModelId = "local-msr-hook",
        creditCost = 2,
        enabled = true,
        requiresSubscription = false
    ),
    AiEngineConfig(
        id = "msr_shorts",
        displayName = "CutIQ",
        badge = "Shorts",
        description = "Punchy vertical Reels, Shorts & fast-paced short-form scripts",
        textModelId = "local-msr-shorts",
        creditCost = 1,
        enabled = true,
        requiresSubscription = false
    ),
    AiEngineConfig(
        id = "msr_seo",
        displayName = "RankIQ",
        badge = "SEO",
        description = "Search-ranked titles, structured descriptions & long-tail tags",
        textModelId = "local-msr-seo",
        creditCost = 1,
        enabled = true,
        requiresSubscription = true
    ),
    AiEngineConfig(
        id = "msr_verify",
        displayName = "ScanIQ",
        badge = "Verify",
        description = "Script-grounded risk, quality & policy-safe alignment",
        textModelId = "local-msr-verify",
        creditCost = 2,
        enabled = true,
        requiresSubscription = true
    )
)

fun normalizeAiEngines(raw: List<AiEngineConfig>): List<AiEngineConfig> {
    val defaults = defaultAiEngines()
    if (raw.isEmpty()) return defaults

    val legacyIdMap = mapOf(
        "msr_flash" to "msr_seo",
        "msr_pro" to "msr_hook",
        "msr_smart" to "msr_shorts",
        "msr_vip" to "msr_verify"
    )
    val byCanonicalId = linkedMapOf<String, AiEngineConfig>()

    for (entry in raw) {
        val rawLower = entry.id.lowercase()
        if (rawLower == "voxiq") continue // Hidden core engine must never appear to end users
        val canonicalId = legacyIdMap[rawLower] ?: rawLower
        val defaultMatch = defaults.firstOrNull { it.id == canonicalId }
        val isLegacyId = rawLower in legacyIdMap
        val cleanDesc = normalizeSkripzoBrandText(entry.description)
        if (defaultMatch != null) {
            val cleanName = entry.displayName.trim().takeIf {
                it.isNotBlank() && !it.contains("voxiq", ignoreCase = true)
            } ?: defaultMatch.displayName
            byCanonicalId[canonicalId] = defaultMatch.copy(
                displayName = if (isLegacyId) defaultMatch.displayName else cleanName,
                badge = if (isLegacyId || entry.badge.isBlank()) defaultMatch.badge else entry.badge,
                description = if (isLegacyId || cleanDesc.isBlank()) defaultMatch.description else cleanDesc,
                textModelId = defaultMatch.textModelId,
                creditCost = entry.creditCost.coerceIn(1, 20),
                enabled = entry.enabled,
                requiresSubscription = entry.requiresSubscription,
                disabledReason = normalizeSkripzoBrandText(entry.disabledReason).trim().take(120)
            )
        } else if (!entry.displayName.contains("voxiq", ignoreCase = true)) {
            byCanonicalId[canonicalId] = entry.copy(
                id = canonicalId,
                displayName = entry.displayName.trim().ifBlank { canonicalId },
                description = cleanDesc,
                textModelId = "skripzo-managed",
                creditCost = entry.creditCost.coerceIn(1, 20),
                disabledReason = normalizeSkripzoBrandText(entry.disabledReason).trim().take(120)
            )
        }
    }

    val coreResult = defaults.map { def -> byCanonicalId[def.id] ?: def }
    val coreIds = defaults.map { it.id }.toSet()
    val customDynamic = byCanonicalId.values.filter { it.id !in coreIds }
    return coreResult + customDynamic
}

fun normalizeSkripzoBrandText(raw: String): String {
    if (raw.isBlank()) return raw
    return raw
        .replace(Regex("KriptCheck\\s*Studio\\s*2\\.[0-9]+", RegexOption.IGNORE_CASE), "SKRIPZO Studio")
        .replace(Regex("KriptCheck", RegexOption.IGNORE_CASE), "SKRIPZO")
        .replace(Regex("MSR\\s*HOOK", RegexOption.IGNORE_CASE), "HookIQ")
        .replace(Regex("MSR\\s*Shorts", RegexOption.IGNORE_CASE), "CutIQ")
        .replace(Regex("MSR\\s*SEO", RegexOption.IGNORE_CASE), "RankIQ")
        .replace(Regex("MSR\\s*Verify", RegexOption.IGNORE_CASE), "ScanIQ")
        .replace(Regex("All\\s*4\\s*MSR", RegexOption.IGNORE_CASE), "All 4 AI")
        .replace(Regex("Script\\s*Check", RegexOption.IGNORE_CASE), "RankIQ")
}

val SUPPORTED_LANGUAGES = listOf(
    "English", "Hindi", "Hinglish", "Bengali", "Spanish", "Arabic", "French",
    "German", "Portuguese", "Indonesian", "Japanese", "Korean", "Tamil",
    "Telugu", "Marathi", "Urdu", "Turkish", "Russian", "Italian", "Vietnamese"
)

fun defaultAboutUs() = """
SKRIPZO — A minesaf.in Studio.

SKRIPZO is a creator-focused Video SEO & Script Intelligence Studio built for YouTube, Shorts, and Instagram Reels creators. Powered by VoxIQ (up to 1 GB media-to-script), HookIQ, CutIQ, RankIQ, and ScanIQ engines, SKRIPZO transforms scripts into clean titles, structured descriptions, focused hashtags, and deduplicated keywords without external paid AI API keys.
""".trimIndent()

fun defaultTerms() = """
1. Free creators can generate unlimited SEO packs by watching short rewarded ads; paid subscribers enjoy a 100% Ad-Free Studio experience. Daily account activity and queued plan status sync at 12:00 AM midnight.
2. Paid plans (+ 18% GST via Razorpay) support at most 2 plans per account: 1 Active plan and 1 Backup plan that activates automatically once the active plan ends.
3. Referral commissions credit immediately on qualifying subscription purchases. Gift Card Vouchers require a ₹51 minimum; UPI & Bank transfers require a ₹100 minimum during the monthly withdrawal window (25th–29th IST).
4. Activity and subscription history logs are automatically retained for 30 days.
""".trimIndent()

fun defaultPrivacy() = """
SKRIPZO (A minesaf.in Studio) stores your SEO projects locally first and optionally syncs structured metadata to your authenticated cloud workspace when Sync is enabled.

Script-to-SEO metadata generation runs 100% locally on your device. Referral payout details (UPI ID or Bank + IFSC) are stored strictly in your private withdrawal record accessible only to you and verified minesaf.in Studio Admins for payout fulfillment.
""".trimIndent()

fun defaultDisclaimer() = """
SKRIPZO generates script intelligence insights, titles, descriptions, hashtags, and keywords directly from the script or media context you supply. Creators remain responsible for reviewing all outputs against YouTube and Instagram community guidelines before publishing.
""".trimIndent()

fun defaultContactUs() = """
SKRIPZO Customer Care • A minesaf.in Studio

Need help with a pending subscription, referral payout, or account support?
Website: https://minesaf.in
Support Portal: https://minesaf.in/support
Email: support@minesaf.in

Use 'Report Pending Subscription' inside the Plans or Account section for direct assistance.
""".trimIndent()

fun defaultFaq() = """
Q: How many subscription plans can I hold at once?
A: Up to 2 plans per account — 1 Active plan and 1 Backup plan. Your Backup plan starts automatically as soon as your Active plan expires.

Q: How do Referral Commissions & Withdrawals work?
A: When a creator applies your referral code and purchases a subscription, your percentage commission credits immediately to your Referral Wallet. Withdrawals open monthly from the 25th to the 29th (IST) with a ₹51 minimum for Gift Vouchers and ₹100 minimum for UPI/Bank transfers.

Q: What if my Razorpay payment went through but my plan is still pending?
A: Tap 'Report Pending Subscription' on the Plans screen or in Account > Help & Legal to send your payment reference directly to Customer Care for quick activation.

Q: Does SEO metadata generation require external text AI API keys?
A: No. VoxIQ media extraction, RankIQ analysis, Titles, structured Descriptions, Hashtags, and Keywords run locally using SKRIPZO's on-device N-gram engine.
""".trimIndent()

fun defaultRefundPolicy() = """
SKRIPZO Subscription Refund & Cancellation Policy (A minesaf.in Studio):

1. Subscription payments processed via Razorpay (in INR, plus applicable GST) activate immediately or save as your 1 Backup plan behind your active plan.
2. If a payment was debited from your UPI/bank account but your plan did not activate, submit a Pending Subscription Report from the Plans screen with your Subscription ID or Razorpay Payment ID for priority verification.
3. Duplicate charges or verified billing errors are eligible for review and refund within 7 business days after Admin verification. Once approved or reversed by Admin, your payment status and subscription access update automatically in real time.
4. For billing assistance, contact support@minesaf.in with your Subscription ID and registered email address.
""".trimIndent()

// =============================================================================
// Core Engine Update 1.0 Models (SKRIPZO — A minesaf.in Studio)
// =============================================================================

object CoreEngineConstants {
    const val ENGINE_NAME = "Core Engine Update 1.0"
    const val SCHEMA_VERSION = "1.0"
    const val CONTEXT_KEY = "context_v1"
    const val TASTE_CACHE_STORE_KEY = "taste_cache_v1"
    const val ESTIMATE_LABEL = "Script-based estimate (not live Google traffic)"
    const val SCANIQ_DISCLAIMER = "Automated pre-publish risk check; not legal or SEBI-registered advice."
    const val SOURCE_TAG_SPOKEN = "spoken_script"
    const val SOURCE_TAG_ESTIMATED = "estimated"
    const val CHUNK_THRESHOLD_CHARS = 4500
    const val MAX_CHUNKS = 6
    const val COOLDOWN_SECONDS = 5
    const val CACHE_MAX_ENTRIES = 100
    const val MIN_SPOKEN_MENTIONS = 2
    const val TITLE_MIN_CHARS = 38
    const val TITLE_MAX_CHARS = 62
    const val HASHTAGS_MIN_COUNT = 3
    const val HASHTAGS_MAX_COUNT = 5
    const val EXPLOIT_RATIO = 0.75
    const val EXPLORE_RATIO = 0.25
    const val TITLE_WEIGHT_TOPIC = 0.35
    const val TITLE_WEIGHT_FEELING = 0.25
    const val TITLE_WEIGHT_PSYCH = 0.20
    const val TITLE_WEIGHT_TASTE = 0.20

    val PRESERVED_LOCAL_TERMS = listOf("UPI", "KYC", "SEBI", "IRCTC", "CBSE", "GST")

    val NOISE_BLACKLIST_UNLESS_SPOKEN = listOf(
        "mp4", "mkv", "mov", "avi", "m4a", "audio", "video",
        "clip", "file", "free script", "transcript", "extracted"
    )

    val ANTI_AI_BLACKLIST = listOf(
        "in today's fast-paced digital world",
        "unlock the power of",
        "dive deep into",
        "game-changer",
        "delve",
        "aaj ke is daur mein",
        "ultimate guide to"
    )

    val HARD_BLOCK_PUBLIC_SEO_CATEGORIES = setOf(
        "adult_explicit",
        "impersonation_defamation",
        "securities_pump_tip"
    )
}

data class CoreEngineMeta(
    val app: String = "SKRIPZO",
    val studio: String = "minesaf.in",
    val engine: String = CoreEngineConstants.ENGINE_NAME,
    val schemaVersion: String = CoreEngineConstants.SCHEMA_VERSION,
    val theme: String = "Mint Breeze • Light",
    val preservePackageName: Boolean = true,
    val removed: List<String> = listOf("paste_link"),
    val appSidePercent: Int = 82,
    val serverSidePercent: Int = 18
)

data class SourceMeta(
    val origin: String? = null,
    val fileName: String? = null,
    val rawLabelHidden: Boolean = true,
    val quarantinedTokens: List<String> = emptyList()
)

data class ToneSegment(
    val timestamp: String,
    val toneTag: String, // "funny" or "serious"
    val summary: String
)

data class PsychologyScores(
    val curiosityGap: Int = 0,
    val lossAversion: Int = 0,
    val selfRelevance: Int = 0,
    val effortToReward: Int = 0
)

data class CoreContextV1(
    val key: String = CoreEngineConstants.CONTEXT_KEY,
    val sourceMeta: SourceMeta = SourceMeta(),
    val cleanScript: String = "",
    val language: String = "hinglish",
    val languageLocked: Boolean = true,
    val format: String = "long",
    val topic: String = "",
    val problem: String = "",
    val benefit: String = "",
    val hiddenCatch: String = "",
    val toneSegments: List<ToneSegment> = emptyList(),
    val feelingArc: List<String> = emptyList(),
    val psychologyScores: PsychologyScores = PsychologyScores(),
    val regionalContextTerms: List<String> = emptyList(),
    val sourceAttribution: Map<String, String> = emptyMap()
)

data class NoiseQuarantineResult(
    val sourceMeta: SourceMeta,
    val cleanScript: String,
    val removedTokens: List<String>
)

data class LengthBudgetResult(
    val chunks: List<String>,
    val timestampsPreserved: Boolean,
    val totalChars: Int,
    val wasChunked: Boolean,
    val cooldownRemainingSec: Int = 0
)

data class FourStageAnalysisResult(
    val sanitizedText: String,
    val topic: String,
    val secondaryTopic: String,
    val problem: String,
    val benefit: String,
    val hiddenCatch: String,
    val toneSegments: List<ToneSegment>,
    val feelingArc: List<String>,
    val psychologyScores: PsychologyScores,
    val intentType: String,
    val contentCategory: String,
    val targetAudience: String,
    val detectedLanguage: String,
    val regionalLockIN: Boolean = true,
    val regionalContextTerms: List<String> = emptyList(),
    val stagesCompleted: List<String> = listOf(
        "sanitize_and_segment",
        "topic_and_entity_extraction",
        "value_and_benefit_mapping",
        "tone_and_feeling_arc"
    )
)

data class TitleScoreDetail(
    val title: String,
    val slot: String, // best_match, curiosity_gap, loss_aversion_or_intent, exploration_slot_1, exploration_slot_2
    val score: Double,
    val topicMatch: Double,
    val feelingArcFit: Double,
    val psychLever: Double,
    val tasteBias: Double
)

enum class PreferenceAction(val key: String, val weight: Int) {
    COPY_TITLE("copyTitle", 2),
    EDIT_COPY_TITLE("editCopyTitle", 3),
    COPY_DESC("copyDesc", 2),
    SAVE_DRAFT("saveDraft", 2),
    OPEN_TRENDS("openTrends", 1),
    SKIP_REGEN("skipRegen", -1)
}

enum class StyleAngle(val label: String) {
    SEARCH_FOCUSED("Search-First Intent"),
    MISTAKE_CONTRAST("Mistake & Fix Contrast"),
    CURIOSITY_GAP("Curiosity & Why Angle"),
    BENEFIT_HOWTO("Step-by-Step Benefit")
}

data class StyleBiasRecommendation(
    val styleBias: StyleAngle,
    val explorationSlot: StyleAngle,
    val exploitRatio: Double = CoreEngineConstants.EXPLOIT_RATIO,
    val exploreRatio: Double = CoreEngineConstants.EXPLORE_RATIO,
    val topicPreferenceScore: Int = 0,
    val weightsByAngle: Map<String, Int> = emptyMap()
)

data class ModuleRoutingItem(
    val name: String,
    val role: String,
    val active: Boolean,
    val maxFileGb: Int? = null,
    val outputs: List<String> = emptyList(),
    val unlockModes: List<String> = emptyList()
)

data class ModuleRoutingPlan(
    val activePrimaryModule: String = "RankIQ",
    val modules: List<ModuleRoutingItem> = emptyList(),
    val agencyPackUnlocked: Boolean = false
)

data class AgencyAngleDraft(
    val angleTitle: String,
    val headline: String,
    val hookLine: String,
    val seoNote: String
)

data class AgencyPackBundle(
    val chapteredDescription: String = "",
    val funnelKeywordMap: Map<String, List<String>> = emptyMap(),
    val creatorVoicePresets: List<String> = emptyList(),
    val exportBundleJson: String = ""
)

enum class ScanIqVerdict(val label: String) {
    PASSED("Verified Clean"),
    REVIEW_REQUIRED("Review Recommended"),
    BLOCKED_PUBLIC_SEO("Public SEO Hard-Blocked"),
    SELF_VERIFIED("Self-Verified (Skipped)")
}

enum class ScanIqPopupAction(val label: String) {
    FIX_NOW("Fix Now"),
    APPLY_ALL_FIXES("Apply All Fixes"),
    SKIP("Skip"),
    EDIT_MANUALLY("Edit Manually")
}

data class ScanIqFinding(
    val ruleId: String = "",
    val categoryId: String,
    val categoryTitle: String,
    val severity: String = "WARN_REQUIRE_DISCLAIMER",
    val matchedToken: String,
    val evidenceSnippet: String = "",
    val confidenceScore: Int = 90,
    val impactNote: String = "",
    val isHardBlock: Boolean,
    val explanation: String,
    val safeRewrite: String = "",
    val safeAlternatives: List<String>
)

data class CommunityPollDraft(
    val question: String = "",
    val pollType: String = "choice", // "choice" (2–4 context options) or "yes_no"
    val options: List<String> = emptyList(),
    val includeOtherReplySlot: Boolean = true,
    val otherReplySlotLabel: String = "Other (Reply below in comments)",
    val language: String = "hinglish",
    val groundedInCatch: String = ""
) {
    fun toFormattedCopyText(): String {
        if (question.isBlank() && options.isEmpty()) return ""
        return buildString {
            appendLine("Poll: $question")
            options.forEachIndexed { idx, opt ->
                appendLine("${idx + 1}. $opt")
            }
            if (includeOtherReplySlot && otherReplySlotLabel.isNotBlank()) {
                appendLine("${options.size + 1}. $otherReplySlotLabel")
            }
        }.trim()
    }
}

data class PublicSeoSafeBundle(
    val titles: List<String> = emptyList(),
    val description: String = "",
    val hashtags: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val communityPoll: CommunityPollDraft? = null,
    val blockedNotice: String = ""
)

data class ScanIqAuditEntry(
    val id: String,
    val timestampMillis: Long,
    val verdict: String,
    val actionTaken: String,
    val hardBlocked: Boolean,
    val categories: List<String>,
    val selfVerified: Boolean,
    val topic: String
)

data class ScanIqVerificationResult(
    val verdict: ScanIqVerdict,
    val hardBlocked: Boolean,
    val findings: List<ScanIqFinding>,
    val selfVerified: Boolean = false,
    val canDirectCopyExport: Boolean = true,
    val disclaimer: String = CoreEngineConstants.SCANIQ_DISCLAIMER,
    val publicSeoSafeBundle: PublicSeoSafeBundle,
    val auditEntry: ScanIqAuditEntry
)


