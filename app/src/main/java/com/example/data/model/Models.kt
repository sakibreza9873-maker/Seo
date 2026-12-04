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
    CLEAN_PAPER("Clean Paper", isDark = false, tagline = "Crisp Studio White"),
    BLUSH_STUDIO("Blush Studio", isDark = false, tagline = "Rose & Soft Pearl"),
    MINT_BREEZE("Mint Breeze", isDark = false, tagline = "Fresh Emerald Air"),
    SKY_SLATE("Sky Slate", isDark = false, tagline = "Nordic Ice Indigo"),
    OBSIDIAN_GOLD("Obsidian Gold", isDark = true, tagline = "Matte Black & Gold"),
    NEON_NIGHT("Neon Night", isDark = true, tagline = "Cyber Midnight Cyan"),
    MIDNIGHT_ROSE("Midnight Rose", isDark = true, tagline = "Studio Dark Crimson");

    companion object {
        val DEFAULT: ThemeMode = CLEAN_PAPER

        fun fromStoredName(raw: String?): ThemeMode {
            if (raw.isNullOrBlank()) return DEFAULT
            return when (raw.uppercase()) {
                "LIGHT", "SYSTEM" -> CLEAN_PAPER
                "DARK" -> MIDNIGHT_ROSE
                else -> entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEFAULT
            }
        }
    }
}

enum class PlatformPreset(val label: String) {
    YOUTUBE_LONG("YouTube Long"),
    YOUTUBE_SHORTS("YouTube Shorts"),
    INSTAGRAM_REELS("IG Reels"),
    GENERAL("General")
}

enum class EditTarget(val label: String, val shortLabel: String) {
    TITLE("Title", "Title"),
    DESCRIPTION("Description", "Desc"),
    HASHTAGS("Hashtags", "Tags"),
    KEYWORDS("Keywords", "Keys"),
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

    fun activePlanDaysRemaining(nowMillis: Long = System.currentTimeMillis()): Int {
        val expiresMs = planExpiresAt?.toDate()?.time ?: return 0
        val diff = expiresMs - nowMillis
        if (diff <= 0L) return 0
        return ((diff + 86_399_999L) / 86_400_000L).toInt().coerceAtLeast(1)
    }
}

data class SubscriptionPlanConfig(
    val id: String,
    val name: String,
    val durationDays: Int,
    val priceInr: Int,
    val gstPercent: Int = 18,
    val dailyCredits: Int = 40,
    val tagline: String = "",
    val badge: String = "",
    val enabled: Boolean = true
) {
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
    val gstEnabled: Boolean = true,
    val gstPercent: Int = 18,
    val plans: List<SubscriptionPlanConfig> = defaultSubscriptionPlans()
) {
    val effectiveGstPercent: Int
        get() = if (gstEnabled) gstPercent.coerceIn(0, 30) else 0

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
    val cancelled: Boolean = false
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
    val planId: String = "",
    val planName: String = "",
    val durationDays: Long = 30L,
    val baseAmountInr: Long = 0L,
    val gstAmountInr: Long = 0L,
    val amountInr: Long = 0L,
    val creditsGranted: Long = 0L,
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
    val midnightResetEnabled: Boolean = true,
    val minHashtags: Int = 1,
    val maxHashtags: Int = 50,
    val defaultHashtags: Int = 15,
    val allowTitleOutput: Boolean = true,
    val allowDescriptionOutput: Boolean = true,
    val allowKeywordsOutput: Boolean = true,
    val allowHashtagsOutput: Boolean = true,
    val pasteLinkEnabled: Boolean = true,
    val uploadVideoEnabled: Boolean = true,
    val plansSectionEnabled: Boolean = true,
    val referralSectionEnabled: Boolean = true,
    val toolsSectionEnabled: Boolean = true,
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "Minesaf AI Studio is undergoing quick maintenance. We will be right back shortly.",
    val announcementBanner: String = "",
    val announcementUrl: String = ""
) {
    val safeMinHashtags: Int get() = minHashtags.coerceIn(1, 50)
    val safeMaxHashtags: Int get() = maxHashtags.coerceIn(safeMinHashtags, 50)
    val safeDefaultHashtags: Int get() = defaultHashtags.coerceIn(safeMinHashtags, safeMaxHashtags)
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

fun defaultSubscriptionPlans(gstPercent: Int = 18): List<SubscriptionPlanConfig> = listOf(
    SubscriptionPlanConfig(
        id = "plan_15d",
        name = "15-Day Ad-Free Starter",
        durationDays = 15,
        priceInr = 99,
        gstPercent = gstPercent,
        dailyCredits = 20,
        tagline = "100% Ad-Free unlimited SEO generation • All 4 MSR models • 15 days",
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
        tagline = "100% Ad-Free instant generation • Priority creator tools • 30 days",
        badge = "Popular",
        enabled = true
    ),
    SubscriptionPlanConfig(
        id = "plan_3m",
        name = "3-Month Ad-Free Pro",
        durationDays = 90,
        priceInr = 299,
        gstPercent = gstPercent,
        dailyCredits = 80,
        tagline = "Zero ads across all screens • Best value quarterly pack • 90 days",
        badge = "Best Value",
        enabled = true
    ),
    SubscriptionPlanConfig(
        id = "plan_1y",
        name = "1-Year Ad-Free Studio",
        durationDays = 365,
        priceInr = 899,
        gstPercent = gstPercent,
        dailyCredits = 200,
        tagline = "Full year 100% Ad-Free Studio & instant SEO generation • 365 days",
        badge = "Yearly",
        enabled = true
    )
)

data class ReferralConfig(
    val globalEnabled: Boolean = true,
    val codePrefix: String = "fsqnov",
    val downloadPageUrl: String = "https://minesaf.in/download",
    val firstSubRewardInr: Int = 30,
    val bonus15DayInr: Int = 0,
    val bonus1MonthInr: Int = 29,
    val bonus3MonthInr: Int = 99,
    val bonus1YearInr: Int = 189,
    val holdDays: Int = 0,
    val minVoucherInr: Int = 51,
    val minBankUpiInr: Int = 100,
    val maxBankUpiInr: Int = 50000
) {
    val effectiveFirstSubRewardInr: Int
        get() = firstSubRewardInr.coerceAtLeast(1)

    fun bonusForPlan(planId: String): Int = when (planId) {
        "plan_15d", "plan_1m", "plan_3m", "plan_1y" -> effectiveFirstSubRewardInr
        else -> if (planId.isNotBlank()) effectiveFirstSubRewardInr else 0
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
    val bonusInr: Long = 0L,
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
    val status: String = "pending", // pending, processing, successful, rejected
    val voucherCode: String = "",
    val utrNumber: String = "",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

val VOUCHER_BRANDS = listOf("Flipkart", "Amazon", "Zomato", "Swiggy", "PhonePe")

@Keep
@IgnoreExtraProperties
data class PendingSubscriptionReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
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
    val aiEngine: String = "MSR SEO",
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
    val disabledReason: String = ""
) {
    val effectiveDisabledReason: String
        get() = disabledReason.trim().ifBlank { "Disabled by Admin • Select an enabled model" }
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
            "Paste Link script extraction is currently locked by Admin. Use Write / Paste Script or Upload Video below to continue."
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
    val title: String = "Minesaf AI Update 2.2",
    val subtitle: String = "Local Script-to-SEO engines, GST-transparent subscription queueing, and Referral Rewards.",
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

data class StudioGenerationResult(
    val projectId: String = "",
    val titles: List<String> = emptyList(),
    val favoriteTitleIndex: Int = -1,
    val description: String = "",
    val hashtags: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val qualityAlignmentScore: Int = 0,
    val seoSyncNote: String = "",
    val outputLanguage: String = "English",
    val aiEngineName: String = "MSR SEO",
    val versionNumber: Int = 1
)

data class ScriptAnalysisResult(
    val hookStrengthScore: Int,
    val clarityScore: Int,
    val estimatedRuntimeSeconds: Int,
    val searchIntent: String,
    val keyTopics: List<String>,
    val suggestions: List<String>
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
        id = "msr_seo",
        displayName = "MSR SEO",
        badge = "SEO",
        description = "Search-ranked titles, structured descriptions & long-tail tags",
        textModelId = "local-msr-seo",
        creditCost = 1,
        enabled = true
    ),
    AiEngineConfig(
        id = "msr_hook",
        displayName = "MSR HOOK",
        badge = "Hook",
        description = "Value-first curiosity hooks & high-retention structure",
        textModelId = "local-msr-hook",
        creditCost = 2,
        enabled = true
    ),
    AiEngineConfig(
        id = "msr_shorts",
        displayName = "MSR Shorts",
        badge = "Shorts",
        description = "Punchy vertical Reels, Shorts & fast-paced SEO packs",
        textModelId = "local-msr-shorts",
        creditCost = 1,
        enabled = true
    ),
    AiEngineConfig(
        id = "msr_verify",
        displayName = "MSR Verify",
        badge = "Verify",
        description = "Script-grounded, clean policy-safe metadata alignment",
        textModelId = "local-msr-verify",
        creditCost = 2,
        enabled = true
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
        val canonicalId = legacyIdMap[entry.id.lowercase()] ?: entry.id.lowercase()
        val defaultMatch = defaults.firstOrNull { it.id == canonicalId } ?: continue
        val isLegacyId = entry.id.lowercase() in legacyIdMap
        byCanonicalId[canonicalId] = defaultMatch.copy(
            displayName = defaultMatch.displayName,
            badge = if (isLegacyId || entry.badge.isBlank()) defaultMatch.badge else entry.badge,
            description = if (isLegacyId || entry.description.isBlank()) defaultMatch.description else entry.description,
            textModelId = defaultMatch.textModelId,
            creditCost = entry.creditCost.coerceIn(1, 20),
            enabled = entry.enabled,
            disabledReason = entry.disabledReason.trim().take(120)
        )
    }

    return defaults.map { def -> byCanonicalId[def.id] ?: def }
}

val SUPPORTED_LANGUAGES = listOf(
    "English", "Hindi", "Hinglish", "Bengali", "Spanish", "Arabic", "French",
    "German", "Portuguese", "Indonesian", "Japanese", "Korean", "Tamil",
    "Telugu", "Marathi", "Urdu", "Turkish", "Russian", "Italian", "Vietnamese"
)

fun defaultAboutUs() = """
Minesaf AI (minesaf.in) is a creator-focused Video SEO Studio built for YouTube, Shorts, and Instagram Reels creators.

Powered by on-device MSR SEO, MSR HOOK, MSR Shorts, and MSR Verify engines that transform scripts into clean titles, structured descriptions, focused hashtags, and deduplicated keywords without external text AI API keys.
""".trimIndent()

fun defaultTerms() = """
1. Free creators can generate unlimited SEO packs by watching short rewarded ads; paid subscribers enjoy a 100% Ad-Free Studio experience. Daily account activity and queued plan status sync at 12:00 AM midnight.
2. Paid plans (+ 18% GST via Razorpay) can be queued ahead of time; queued plans activate automatically once the active plan ends.
3. Referral bonuses unlock after a 30-day hold period. Gift Card Vouchers require a ₹200 minimum; UPI & Bank transfers unlock at ₹1,000 wallet balance (₹1,000–₹50,000 per transaction).
4. Activity and subscription history logs are automatically retained for 30 days.
""".trimIndent()

fun defaultPrivacy() = """
Minesaf AI stores your SEO projects locally first and optionally syncs structured metadata to your authenticated cloud workspace when Sync is enabled.

Script-to-SEO metadata generation runs 100% locally on your device. Referral payout details (UPI ID or Bank + IFSC) are stored strictly in your private withdrawal record accessible only to you and verified Minesaf Admins for payout fulfillment.
""".trimIndent()

fun defaultDisclaimer() = """
Minesaf AI generates titles, descriptions, hashtags, and keywords directly from the script or context you supply. Creators remain responsible for reviewing all outputs against YouTube and Instagram community guidelines before publishing.
""".trimIndent()

fun defaultContactUs() = """
Need help with a pending subscription, referral payout, or account support?

Website: https://minesaf.in
Email: support@minesaf.in
Use the Help section or 'Report Pending Subscription' inside the app for live assistance.
""".trimIndent()

fun defaultFaq() = """
Q: Can I buy my next plan before my current plan expires?
A: Yes! Your new plan is automatically queued and begins the moment your current active plan finishes.

Q: When do Referral Rewards unlock for withdrawal?
A: Each qualifying referral bonus unlocks 30 days after your friend's subscription purchase. Once unlocked, you can redeem Gift Card Vouchers from ₹200+ (Flipkart, Amazon, Zomato, Swiggy, PhonePe) or withdraw via UPI/Bank Transfer once your wallet reaches ₹1,000 (₹1,000–₹50,000 per request).

Q: What if my Razorpay payment went through but my plan is still pending?
A: Tap 'Report Pending Subscription' on the Plans screen or in the Help section to send your payment reference directly to Admin for quick activation.

Q: Does SEO metadata generation require external text AI API keys?
A: No. Titles, structured Descriptions, Hashtags, and Keywords run 100% locally on your device using Minesaf's N-gram SEO engine.
""".trimIndent()

fun defaultRefundPolicy() = """
Minesaf AI Subscription Refund & Cancellation Policy:

1. Subscription payments processed via Razorpay (+18% GST) activate immediately or queue automatically behind your active plan with a unique Subscription ID (MSUB-...).
2. If a payment was debited from your UPI/bank account but your plan did not activate, submit a Pending Subscription Report from the Plans screen with your Subscription ID or Razorpay Payment ID for priority manual verification.
3. Duplicate charges or verified billing errors are eligible for review and refund within 7 business days after Admin verification. Once approved or reversed by Admin, your payment status and subscription access update automatically in real time.
4. For billing assistance, contact support@minesaf.in with your Subscription ID and registered email address.
""".trimIndent()
