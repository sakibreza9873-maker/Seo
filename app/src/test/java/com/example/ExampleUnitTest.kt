package com.example

import com.example.core.DeviceUtils
import com.example.data.model.PaymentRecord
import com.example.data.model.PlansConfig
import com.example.data.model.SubscriptionPlanConfig
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.Exclude
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun plansConfig_gstMathAndDefaultsAreAccurate() {
        val plan = SubscriptionPlanConfig(
            id = "plan_1y",
            name = "1-Year Ad-Free Studio",
            durationDays = 365,
            priceInr = 899,
            gstPercent = 18
        )
        assertEquals(162, plan.gstAmountInr(18))
        assertEquals(1061, plan.totalWithGstInr(18))

        val emptyCfg = PlansConfig()
        assertTrue(emptyCfg.plans.isEmpty())

        val cancelledRecord = PaymentRecord(
            status = "failed",
            adminNote = "Cancelled by user before completion."
        )
        assertTrue(cancelledRecord.isCancelledAttempt)
    }

    @Test
    fun subscriptionPlanConfig_googlePlayAutoPayAndTrialFlags() {
        val trialPlan = SubscriptionPlanConfig(
            id = "plan_pro",
            name = "Pro Monthly",
            durationDays = 30,
            priceInr = 149,
            recurringPriceInr = 149,
            googlePlayProductId = "skripzo_pro_sub",
            autoPayBasePlanId = "monthly-autopay",
            googlePlayTrialOfferId = "intro-trial-offer",
            trialEnabled = true,
            trialFeeInr = 9,
            trialDays = 7,
            endTrialImmediatelyOnCancel = true
        )
        assertTrue(trialPlan.isAutoPayAllowed)
        assertTrue(trialPlan.hasValidIntroTrial)
        assertEquals(149, trialPlan.effectiveRecurringPriceInr)
        assertEquals(30, trialPlan.durationDays)
        assertEquals(9, trialPlan.trialFeeInr)
        assertEquals(7, trialPlan.trialDays)
    }

    @Test
    fun userProfile_hasSingleUnambiguousBlockedGetterAndOnboardingDefaults() {
        val profile = UserProfile(id = "u1", userId = "u1", blocked = true)
        assertTrue(profile.isAccountBlocked())
        assertFalse(profile.hasCompletedOnboarding)
        assertFalse(profile.hasSeenAppGuide)
        assertFalse(profile.hasDismissedReferralPrompt)

        val publicGetters = UserProfile::class.java.methods
            .filter { !it.isAnnotationPresent(Exclude::class.java) }
            .map { it.name }
        assertTrue(publicGetters.contains("getBlocked"))
        assertFalse(publicGetters.contains("isBlocked"))
        assertFalse(publicGetters.contains("getIsBlocked"))
    }

    @Test
    fun userProfile_adminGiftAndExact30DayValidityCalculation() {
        val nowMs = 1_700_000_000_000L
        val thirtyDaysLaterMs = nowMs + (30L * 86_400_000L)
        val gifted = UserProfile(
            id = "u_gift",
            userId = "u_gift",
            planId = "skripzo_pro",
            planName = "SKRIPZO Pro",
            activeGateway = "ADMIN_GIFT",
            billingSource = "ADMIN_GIFT",
            giftNote = "Creator partner gift",
            planValidityDays = 30,
            expiresAtMillis = thirtyDaysLaterMs,
            planExpiresAt = Timestamp(Date(thirtyDaysLaterMs))
        )
        assertTrue(gifted.isAdminGift)
        assertEquals(30, gifted.activePlanDaysRemaining(nowMillis = nowMs))
        assertEquals(30, gifted.activePlanDaysRemaining(nowMillis = nowMs + 1_000L))
        assertEquals(29, gifted.activePlanDaysRemaining(nowMillis = nowMs + 86_400_000L))
        assertEquals(0, gifted.activePlanDaysRemaining(nowMillis = thirtyDaysLaterMs + 1_000L))
    }

    @Test
    fun deviceUtils_generatesNormalizesAndValidatesSkrAndLegacyReferralCodes() {
        val generated = DeviceUtils.generateReferralCode(uid = "uid_test_123")
        assertTrue("Expected SKR + 6 uppercase chars, got $generated", Regex("^SKR[A-Z0-9]{6}$").matches(generated))
        assertTrue(DeviceUtils.isValidReferralCodeFormat(generated))
        assertEquals(generated, DeviceUtils.normalizeReferralCode("  ${generated.lowercase()}  "))

        val legacy = DeviceUtils.generateReferralCode(uid = "uid_test_123", prefix = "msr")
        assertTrue("Expected msr + 4 digits, got $legacy", Regex("^msr[0-9]{4}$").matches(legacy))
        assertTrue(DeviceUtils.isValidReferralCodeFormat(legacy))
        assertEquals(legacy, DeviceUtils.normalizeReferralCode(legacy.uppercase()))

        assertFalse(DeviceUtils.isValidReferralCodeFormat("SKR12"))
        assertFalse(DeviceUtils.isValidReferralCodeFormat("INVALID99"))
    }

    @Test
    fun subscriptionPlanConfig_isTaxInclusiveInheritsOrOverridesGlobalMode() {
        val inheritedPlan = SubscriptionPlanConfig(id = "p1", priceInr = 149, taxMode = "")
        assertTrue(inheritedPlan.isTaxInclusive("inclusive"))
        assertFalse(inheritedPlan.isTaxInclusive("add_gst"))

        val inclusiveOverride = SubscriptionPlanConfig(id = "p2", priceInr = 149, taxMode = "inclusive")
        assertTrue(inclusiveOverride.isTaxInclusive("add_gst"))

        val addGstOverride = SubscriptionPlanConfig(id = "p3", priceInr = 149, taxMode = "add_gst")
        assertFalse(addGstOverride.isTaxInclusive("inclusive"))
    }
}
