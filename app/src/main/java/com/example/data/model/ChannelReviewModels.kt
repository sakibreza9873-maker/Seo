package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlin.math.roundToInt

@Keep
@IgnoreExtraProperties
data class ChannelReviewPlan(
    @DocumentId val id: String = "",
    val title: String = "",
    val basePrice: Double = 0.0,
    val durationLabel: String = "",
    val bestFor: String = "",
    val deliveryType: String = "",
    val features: List<String> = emptyList(),
    val active: Boolean = true,
    val sortOrder: Int = 10
)

@Keep
@IgnoreExtraProperties
data class ChannelReviewTaxConfig(
    val gstEnabled: Boolean = false,
    val gstPercent: Double = 18.0,
    val gstOffLabel: String = "GST FREE — Special Gift From SKRIPZO!"
)

@Keep
@IgnoreExtraProperties
data class ChannelReviewOrderLockConfig(
    val acceptingOrders: Boolean = true,
    val lockReason: String = "We are currently completing existing reviews. New slots reopen soon.",
    val expectedReopenAt: String = ""
)

@Keep
@IgnoreExtraProperties
data class ChannelReviewLegalLinks(
    val termsUrl: String = "",
    val reviewPolicyUrl: String = "",
    val disclaimerUrl: String = "",
    val refundPolicyUrl: String = ""
)

@Keep
@IgnoreExtraProperties
data class OrderDailyLog(
    @DocumentId val id: String = "",
    val dayNumber: Int = 1,
    val dayTitle: String = "",
    val notes: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialProfileLink(
    val platform: String = "YouTube", // YouTube | Instagram | Facebook
    val handle: String = "",
    val url: String = ""
)

@Keep
@IgnoreExtraProperties
data class ChannelReviewOrder(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val razorpayOrderId: String = "",
    val razorpayPaymentId: String = "",
    val userId: String = "",
    val userName: String = "",
    val email: String = "",
    val primaryPhone: String = "",
    val backupPhone: String = "",
    val socialLinks: List<SocialProfileLink> = emptyList(),
    val niche: String = "",
    val mainGoal: String = "",
    val planId: String = "",
    val planTitle: String = "",
    val basePrice: Double = 0.0,
    val promoCode: String = "",
    val promoDiscountAmount: Double = 0.0,
    val gstEnabled: Boolean = false,
    val gstPercent: Double = 0.0,
    val gstAmount: Double = 0.0,
    val gstOffLabel: String = "",
    val finalPayableAmount: Double = 0.0,
    val paymentVerified: Boolean = false,
    val paymentStatus: String = "unverified", // unverified | verified | failed
    val status: String = "pending", // pending | contacting_soon | in_review | completed | rejected
    val caseStudyAllowed: Boolean = false,
    val termsAccepted: Boolean = false,
    val adminNote: String = "",
    val rejectionReason: String = "",
    val meetingPlatform: String = "",
    val meetingUrl: String = "",
    val meetingDateTimeMillis: Long = 0L,
    val scheduledCallTime: String = "",
    val officialCallerNumber: String = "",
    val deliveryEtaText: String = "48 hours",
    val deliveryTargetMillis: Long = 0L,
    val completionMessage: String = "",
    val reportUrl: String = "",
    val humanSupportRequested: Boolean = false,
    val chatMode: String = "ai", // ai | human
    val chatUnreadForAdmin: Boolean = false,
    val chatUnreadForUser: Boolean = false,
    val lastMessagePreview: String = "",
    val lastMessageSenderRole: String = "",
    val hasSubmittedReview: Boolean = false,
    val notificationSeen: Boolean = false,
    val meetingLinkClicked: Boolean = false,
    val lastViewedByUserAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderChatMessage(
    @DocumentId val id: String = "",
    val senderRole: String = "user", // user | ai | admin
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val isEscalationNotice: Boolean = false,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VerifiedReview(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val userId: String = "",
    val userName: String = "Creator",
    val planTitle: String = "",
    val rating: Int = 5,
    val comment: String = "",
    val approved: Boolean = false,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PromoCode(
    @DocumentId val id: String = "",
    val code: String = "",
    val title: String = "",
    val discountType: String = "percent", // percent | flat
    val discountValue: Double = 0.0,
    val scope: String = "both", // channel_reviews | app_subscriptions | both
    val visibility: String = "show_live", // show_live | hidden
    val minOrderValue: Double = 0.0,
    val maxTotalUses: Int = 0, // 0 = unlimited
    val maxUsesPerUser: Int = 0, // 0 = unlimited
    val usedCount: Int = 0,
    val expiresAtMillis: Long = 0L, // 0 = no expiry
    val active: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RefundRequest(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val primaryPhone: String = "",
    val paymentId: String = "",
    val amountInr: Double = 0.0,
    val payoutMethod: String = "upi", // upi | bank
    val upiId: String = "",
    val bankAccountNumber: String = "",
    val ifscCode: String = "",
    val accountHolderName: String = "",
    val note: String = "",
    val status: String = "pending", // pending | paid | rejected
    val utrRefId: String = "",
    val rejectionReason: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class GstPriceBreakdown(
    val basePrice: Int,
    val promoCode: String = "",
    val promoDiscount: Int = 0,
    val gstEnabled: Boolean,
    val gstPercent: Double,
    val gstAmount: Int,
    val totalPayable: Int,
    val gstOffLabel: String
)

/**
 * Pure, unit-testable GST + Promo calculation engine shared across checkout UI and tests.
 */
object ChannelReviewGstCalculator {
    fun calculate(
        basePrice: Double,
        taxConfig: ChannelReviewTaxConfig,
        promoDiscountAmount: Int = 0,
        appliedPromoCode: String = ""
    ): GstPriceBreakdown {
        val safeBase = basePrice.coerceAtLeast(0.0).roundToInt()
        val safeDiscount = promoDiscountAmount.coerceIn(0, safeBase)
        val taxable = (safeBase - safeDiscount).coerceAtLeast(0)
        val safePercent = taxConfig.gstPercent.coerceIn(0.0, 50.0)
        val gstAmt = if (taxConfig.gstEnabled) ((taxable * safePercent) / 100.0).roundToInt() else 0
        return GstPriceBreakdown(
            basePrice = safeBase,
            promoCode = appliedPromoCode,
            promoDiscount = safeDiscount,
            gstEnabled = taxConfig.gstEnabled,
            gstPercent = if (taxConfig.gstEnabled) safePercent else 0.0,
            gstAmount = gstAmt,
            totalPayable = (taxable + gstAmt).coerceAtLeast(0),
            gstOffLabel = taxConfig.gstOffLabel.ifBlank { "GST FREE — Special Gift From SKRIPZO!" }
        )
    }
}

fun defaultChannelReviewPlans(): List<ChannelReviewPlan> = listOf(
    ChannelReviewPlan(
        id = "quick_audit",
        title = "Quick Audit",
        basePrice = 299.0,
        durationLabel = "1-Time Deep Audit",
        bestFor = "New creators needing fast clarity",
        deliveryType = "Video + PDF Report (48 hrs)",
        features = listOf(
            "Title, thumbnail & hook audit (last 5 videos)",
            "Channel banner, bio & niche positioning fix",
            "3 high-CTR topic ideas for your audience"
        ),
        active = true,
        sortOrder = 1
    ),
    ChannelReviewPlan(
        id = "sprint_7d",
        title = "7-Day Sprint",
        basePrice = 999.0,
        durationLabel = "7 Days Active Care",
        bestFor = "Fixing low CTR & flat views",
        deliveryType = "1 Live Call + Daily Chat Review",
        features = listOf(
            "Everything in Quick Audit",
            "1-on-1 Zoom / Google Meet strategy call (30 min)",
            "Pre-upload review for 2 titles & thumbnails",
            "Custom retention hook script template"
        ),
        active = true,
        sortOrder = 2
    ),
    ChannelReviewPlan(
        id = "growth_15d",
        title = "15-Day Growth",
        basePrice = 1999.0,
        durationLabel = "15 Days Mentorship",
        bestFor = "Scaling Shorts + Long-form together",
        deliveryType = "2 Live Calls + WhatsApp Check-ins",
        features = listOf(
            "Full channel analytics & retention breakdown",
            "2 live Zoom / Google Meet review sessions",
            "Pre-upload review for 5 videos/Shorts",
            "Posting schedule & content pillar roadmap"
        ),
        active = true,
        sortOrder = 3
    ),
    ChannelReviewPlan(
        id = "full_care_30d",
        title = "30-Day Full Care",
        basePrice = 3499.0,
        durationLabel = "30 Days Dedicated",
        bestFor = "Serious creators & brand channels",
        deliveryType = "Weekly Calls + Priority Support",
        features = listOf(
            "Weekly 1-on-1 live review calls (4 total)",
            "Unlimited title & thumbnail sanity checks",
            "Sponsor, monetization & policy safety check",
            "End-of-month growth scorecard & next 60-day plan"
        ),
        active = true,
        sortOrder = 4
    )
)
