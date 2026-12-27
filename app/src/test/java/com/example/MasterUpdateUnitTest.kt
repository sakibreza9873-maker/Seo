package com.example

import com.example.core.AppToolRemoteConfig
import com.example.core.PromoCodeEvaluator
import com.example.core.PromoValidationResult
import com.example.core.ToolAccessDecision
import com.example.core.ToolAccessEvaluator
import com.example.core.UploadStreakCalculator
import com.example.data.model.ChannelReviewGstCalculator
import com.example.data.model.ChannelReviewTaxConfig
import com.example.data.model.PromoCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MasterUpdateUnitTest {

    @Test
    fun toolAccessEvaluator_allowsWhenNoRemoteConfig() {
        val decision = ToolAccessEvaluator.evaluate(null, "Feed Preview", isSubscribed = false)
        assertTrue(decision is ToolAccessDecision.Allowed)
    }

    @Test
    fun toolAccessEvaluator_blocksWhenAdminDisabled() {
        val cfg = AppToolRemoteConfig(
            toolId = "hookiq",
            displayName = "HookIQ",
            isEnabled = false,
            visibilityMode = "locked",
            disabledMessage = "Upgrading HookIQ engine right now!"
        )
        val decision = ToolAccessEvaluator.evaluate(cfg, "HookIQ", isSubscribed = true)
        assertTrue(decision is ToolAccessDecision.Blocked)
        val blocked = decision as ToolAccessDecision.Blocked
        assertFalse(blocked.isPaidGate)
        assertEquals("Upgrading HookIQ engine right now!", blocked.message)
    }

    @Test
    fun toolAccessEvaluator_enforcesPaidOnlyTier() {
        val cfg = AppToolRemoteConfig(
            toolId = "rankiq",
            displayName = "RankIQ + Poll",
            isEnabled = true,
            accessTier = "paid_only"
        )
        val freeUser = ToolAccessEvaluator.evaluate(cfg, "RankIQ + Poll", isSubscribed = false)
        assertTrue(freeUser is ToolAccessDecision.Blocked)
        assertTrue((freeUser as ToolAccessDecision.Blocked).isPaidGate)

        val paidUser = ToolAccessEvaluator.evaluate(cfg, "RankIQ + Poll", isSubscribed = true)
        assertTrue(paidUser is ToolAccessDecision.Allowed)
    }

    @Test
    fun gstCalculator_returnsZeroGstWhenDisabled() {
        val breakdown = ChannelReviewGstCalculator.calculate(
            basePrice = 999.0,
            taxConfig = ChannelReviewTaxConfig(
                gstEnabled = false,
                gstPercent = 18.0,
                gstOffLabel = "GST FREE — Special Gift From SKRIPZO!"
            )
        )
        assertEquals(999, breakdown.basePrice)
        assertFalse(breakdown.gstEnabled)
        assertEquals(0, breakdown.gstAmount)
        assertEquals(999, breakdown.totalPayable)
        assertEquals("GST FREE — Special Gift From SKRIPZO!", breakdown.gstOffLabel)
    }

    @Test
    fun gstCalculator_computesGstWhenEnabled() {
        val breakdown = ChannelReviewGstCalculator.calculate(
            basePrice = 1000.0,
            taxConfig = ChannelReviewTaxConfig(gstEnabled = true, gstPercent = 18.0)
        )
        assertEquals(1000, breakdown.basePrice)
        assertTrue(breakdown.gstEnabled)
        assertEquals(180, breakdown.gstAmount)
        assertEquals(1180, breakdown.totalPayable)
    }

    @Test
    fun gstCalculator_appliesPromoDiscountBeforeGst() {
        val breakdown = ChannelReviewGstCalculator.calculate(
            basePrice = 1000.0,
            taxConfig = ChannelReviewTaxConfig(gstEnabled = true, gstPercent = 18.0),
            promoDiscountAmount = 200,
            appliedPromoCode = "SAVE200"
        )
        assertEquals(1000, breakdown.basePrice)
        assertEquals(200, breakdown.promoDiscount)
        assertEquals("SAVE200", breakdown.promoCode)
        // GST on 800 taxable = 144 -> total 944
        assertEquals(144, breakdown.gstAmount)
        assertEquals(944, breakdown.totalPayable)
    }

    @Test
    fun promoCodeEvaluator_validatesPercentAndFlatDiscounts() {
        val now = 1_700_000_000_000L
        val percentPromo = PromoCode(
            code = "SKRIPZO20",
            discountType = "percent",
            discountValue = 20.0,
            scope = PromoCodeEvaluator.SCOPE_BOTH,
            minOrderValue = 500.0,
            maxTotalUses = 100,
            maxUsesPerUser = 2,
            usedCount = 10,
            expiresAtMillis = now + 86_400_000L,
            active = true
        )
        val pRes = PromoCodeEvaluator.evaluate(percentPromo, PromoCodeEvaluator.SCOPE_CHANNEL_REVIEWS, 1000, userUsedCount = 0, nowMillis = now)
        assertTrue(pRes is PromoValidationResult.Valid)
        pRes as PromoValidationResult.Valid
        assertEquals(200, pRes.discountAmountInr)
        assertEquals(800, pRes.finalBaseInr)

        val flatPromo = percentPromo.copy(code = "FLAT150", discountType = "flat", discountValue = 150.0, scope = PromoCodeEvaluator.SCOPE_APP_SUBSCRIPTIONS)
        val fRes = PromoCodeEvaluator.evaluate(flatPromo, PromoCodeEvaluator.SCOPE_APP_SUBSCRIPTIONS, 600, userUsedCount = 1, nowMillis = now)
        assertTrue(fRes is PromoValidationResult.Valid)
        fRes as PromoValidationResult.Valid
        assertEquals(150, fRes.discountAmountInr)
        assertEquals(450, fRes.finalBaseInr)
    }

    @Test
    fun promoCodeEvaluator_rejectsInvalidScopeExpiryMinOrderAndCaps() {
        val now = 1_700_000_000_000L
        val base = PromoCode(
            code = "VIP50",
            discountType = "flat",
            discountValue = 50.0,
            scope = PromoCodeEvaluator.SCOPE_CHANNEL_REVIEWS,
            minOrderValue = 500.0,
            maxTotalUses = 5,
            maxUsesPerUser = 1,
            usedCount = 1,
            expiresAtMillis = now + 60_000L,
            active = true
        )
        assertTrue(PromoCodeEvaluator.evaluate(base, PromoCodeEvaluator.SCOPE_APP_SUBSCRIPTIONS, 999, nowMillis = now) is PromoValidationResult.Invalid)
        assertTrue(PromoCodeEvaluator.evaluate(base.copy(expiresAtMillis = now - 1), PromoCodeEvaluator.SCOPE_CHANNEL_REVIEWS, 999, nowMillis = now) is PromoValidationResult.Invalid)
        assertTrue(PromoCodeEvaluator.evaluate(base, PromoCodeEvaluator.SCOPE_CHANNEL_REVIEWS, 299, nowMillis = now) is PromoValidationResult.Invalid)
        assertTrue(PromoCodeEvaluator.evaluate(base.copy(usedCount = 5), PromoCodeEvaluator.SCOPE_CHANNEL_REVIEWS, 999, nowMillis = now) is PromoValidationResult.Invalid)
        assertTrue(PromoCodeEvaluator.evaluate(base, PromoCodeEvaluator.SCOPE_CHANNEL_REVIEWS, 999, userUsedCount = 1, nowMillis = now) is PromoValidationResult.Invalid)
        assertTrue(PromoCodeEvaluator.evaluate(base.copy(active = false), PromoCodeEvaluator.SCOPE_CHANNEL_REVIEWS, 999, nowMillis = now) is PromoValidationResult.Invalid)
    }

    @Test
    fun uploadStreakCalculator_incrementsOnConsecutiveDayAndIdempotentSameDay() {
        val first = UploadStreakCalculator.computeNextStreak(
            currentStreak = 0,
            lastDoneDate = "",
            todayDate = "2026-12-26",
            yesterdayDate = "2026-12-25"
        )
        assertEquals(1, first)

        val sameDay = UploadStreakCalculator.computeNextStreak(
            currentStreak = 3,
            lastDoneDate = "2026-12-26",
            todayDate = "2026-12-26",
            yesterdayDate = "2026-12-25"
        )
        assertEquals(3, sameDay)

        val nextDay = UploadStreakCalculator.computeNextStreak(
            currentStreak = 3,
            lastDoneDate = "2026-12-25",
            todayDate = "2026-12-26",
            yesterdayDate = "2026-12-25"
        )
        assertEquals(4, nextDay)

        val resetStreak = UploadStreakCalculator.computeNextStreak(
            currentStreak = 5,
            lastDoneDate = "2026-12-20",
            todayDate = "2026-12-26",
            yesterdayDate = "2026-12-25"
        )
        assertEquals(1, resetStreak)
    }
}
