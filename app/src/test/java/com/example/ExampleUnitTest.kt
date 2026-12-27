package com.example

import com.example.core.PendingCheckoutMeta
import com.example.core.RazorpayCheckoutBridge
import com.example.core.RazorpayCheckoutEvent
import com.example.data.model.PaymentRecord
import com.example.data.model.PlansConfig
import com.example.data.model.SubscriptionPlanConfig
import com.razorpay.Checkout
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun razorpayKeyValidation_trimsWhitespaceAndMatchesMode() {
        assertFalse(RazorpayCheckoutBridge.isValidKeyId(""))
        assertFalse(RazorpayCheckoutBridge.isValidKeyId("rzp_test_MinesafAI123456"))
        assertFalse(RazorpayCheckoutBridge.isValidKeyId("rzp_test_short"))
        assertFalse(RazorpayCheckoutBridge.isValidKeyId("rzp_invalid_AbCdEfGhIjKlMn"))
        assertTrue(RazorpayCheckoutBridge.isValidKeyId("  rzp_test_1DP5mmOlF5G5ag  "))
        assertTrue(RazorpayCheckoutBridge.isValidKeyId("rzp_live_AbCd Ef12345678"))
        assertEquals("live", RazorpayCheckoutBridge.resolveModeForKey("rzp_live_AbCdEf12345678", "test"))
        assertEquals("test", RazorpayCheckoutBridge.resolveModeForKey("rzp_test_1DP5mmOlF5G5ag", "live"))
    }

    @Test
    fun razorpayPaymentIdValidation_rejectsMockAndBlankIds() {
        assertFalse(RazorpayCheckoutBridge.isValidPaymentId(null))
        assertFalse(RazorpayCheckoutBridge.isValidPaymentId(""))
        assertFalse(RazorpayCheckoutBridge.isValidPaymentId("   "))
        assertFalse(RazorpayCheckoutBridge.isValidPaymentId("PAY_RZP_TEST_F53C62359291"))
        assertFalse(RazorpayCheckoutBridge.isValidPaymentId("pay_short"))
        assertFalse(RazorpayCheckoutBridge.isValidPaymentId("{\"error\":\"cancelled\"}"))
        assertTrue(RazorpayCheckoutBridge.isValidPaymentId("pay_Q1a2B3c4D5e6F7"))
    }

    @Test
    fun razorpaySuccessCallback_withBlankOrMockPaymentId_emitsFailureNeverSuccess() = runTest {
        RazorpayCheckoutBridge.setPendingMetaForTest(
            PendingCheckoutMeta(
                subscriptionId = "MSUB-TEST01",
                paymentRecordDocId = "payrec_msub_test01",
                planId = "plan_1m",
                planName = "1-Month Ad-Free Creator",
                baseAmountInr = 149,
                gstAmountInr = 27,
                totalAmountInr = 176,
                isQueuedPurchase = false
            )
        )
        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) { RazorpayCheckoutBridge.events.first() }
        RazorpayCheckoutBridge.onPaymentSuccess("PAY_RZP_TEST_FAKE12345", null)
        val event = eventDeferred.await()
        assertTrue("Expected Failure for synthetic/mock payment ID", event is RazorpayCheckoutEvent.Failure)
        val fail = event as RazorpayCheckoutEvent.Failure
        assertTrue(fail.isCancelled)
        assertEquals("MSUB-TEST01", fail.subscriptionId)
        assertFalse(RazorpayCheckoutBridge.isCheckoutActive)
    }

    @Test
    fun razorpaySuccessCallback_withMissingOrderSignature_emitsFailureNeverSuccess() = runTest {
        RazorpayCheckoutBridge.setPendingMetaForTest(
            PendingCheckoutMeta(
                subscriptionId = "MSUB-TEST02",
                paymentRecordDocId = "payrec_msub_test02",
                planId = "plan_3m",
                planName = "3-Month Ad-Free Pro",
                baseAmountInr = 299,
                gstAmountInr = 54,
                totalAmountInr = 353,
                isQueuedPurchase = false,
                expectedOrderId = "order_AbCdEf12345678"
            )
        )
        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) { RazorpayCheckoutBridge.events.first() }
        RazorpayCheckoutBridge.onPaymentSuccess("pay_Q1a2B3c4D5e6F7", null)
        val event = eventDeferred.await()
        assertTrue("Expected Failure when order_id was required but signature is missing", event is RazorpayCheckoutEvent.Failure)
        assertFalse(RazorpayCheckoutBridge.isCheckoutActive)
    }

    @Test
    fun razorpaySuccessCallback_withValidPaymentId_emitsSuccess() = runTest {
        RazorpayCheckoutBridge.setPendingMetaForTest(
            PendingCheckoutMeta(
                subscriptionId = "MSUB-TEST03",
                paymentRecordDocId = "payrec_msub_test03",
                planId = "plan_1m",
                planName = "1-Month Ad-Free Creator",
                baseAmountInr = 149,
                gstAmountInr = 27,
                totalAmountInr = 176,
                isQueuedPurchase = false
            )
        )
        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) { RazorpayCheckoutBridge.events.first() }
        RazorpayCheckoutBridge.onPaymentSuccess("pay_Q1a2B3c4D5e6F7", null)
        val event = eventDeferred.await()
        assertTrue(event is RazorpayCheckoutEvent.Success)
        val success = event as RazorpayCheckoutEvent.Success
        assertEquals("pay_Q1a2B3c4D5e6F7", success.paymentId)
        assertEquals("MSUB-TEST03", success.subscriptionId)
        assertFalse(RazorpayCheckoutBridge.isCheckoutActive)
    }

    @Test
    fun razorpayErrorCallback_paymentCancelled_emitsCancelledFailureNeverSuccess() = runTest {
        RazorpayCheckoutBridge.setPendingMetaForTest(
            PendingCheckoutMeta(
                subscriptionId = "MSUB-CANCEL01",
                paymentRecordDocId = "payrec_msub_cancel01",
                planId = "plan_15d",
                planName = "15-Day Ad-Free Starter",
                baseAmountInr = 99,
                gstAmountInr = 18,
                totalAmountInr = 117,
                isQueuedPurchase = false
            )
        )
        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) { RazorpayCheckoutBridge.events.first() }
        RazorpayCheckoutBridge.onPaymentError(Checkout.PAYMENT_CANCELED, "Payment cancelled by user", null)
        val event = eventDeferred.await()
        assertTrue(event is RazorpayCheckoutEvent.Failure)
        val fail = event as RazorpayCheckoutEvent.Failure
        assertTrue(fail.isCancelled)
        assertEquals("MSUB-CANCEL01", fail.subscriptionId)
        assertFalse(RazorpayCheckoutBridge.isCheckoutActive)
    }

    @Test
    fun razorpayPreflight_rejectsMalformedKeyLocally() = runTest {
        val result = RazorpayCheckoutBridge.preflightCheck("bad_key", 106100L)
        assertFalse(result.ok)
        assertTrue(result.errorMessage.contains("Key ID", ignoreCase = true))
    }

    @Test
    fun plansConfig_gstMathAndEffectiveModeAreAccurate() {
        val plan = SubscriptionPlanConfig(
            id = "plan_1y",
            name = "1-Year Ad-Free Studio",
            durationDays = 365,
            priceInr = 899,
            gstPercent = 18
        )
        assertEquals(162, plan.gstAmountInr(18))
        assertEquals(1061, plan.totalWithGstInr(18))

        val cfg = PlansConfig(
            razorpayKeyId = "  rzp_live_AbCdEf12345678  ",
            razorpayMode = "test",
            razorpayEnabled = true
        )
        assertTrue(cfg.hasValidRazorpayKey)
        assertEquals("live", cfg.effectiveMode)

        val cancelledRecord = PaymentRecord(
            status = "failed",
            adminNote = "Cancelled by user before completion."
        )
        assertTrue(cancelledRecord.isCancelledAttempt)
    }
}
