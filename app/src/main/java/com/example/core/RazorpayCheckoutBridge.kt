package com.example.core

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.razorpay.Checkout
import com.razorpay.PaymentData
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONObject

sealed class RazorpayCheckoutEvent {
    data class Success(
        val paymentId: String,
        val orderId: String,
        val signature: String,
        val planId: String,
        val planName: String,
        val baseAmountInr: Int,
        val gstAmountInr: Int,
        val totalAmountInr: Int,
        val isQueuedPurchase: Boolean
    ) : RazorpayCheckoutEvent()

    data class Failure(
        val code: Int,
        val message: String,
        val planId: String,
        val planName: String,
        val totalAmountInr: Int
    ) : RazorpayCheckoutEvent()
}

data class PendingCheckoutMeta(
    val planId: String,
    val planName: String,
    val baseAmountInr: Int,
    val gstAmountInr: Int,
    val totalAmountInr: Int,
    val isQueuedPurchase: Boolean
)

/**
 * Clean bridge between Compose UI and MainActivity's Razorpay PaymentResultWithDataListener.
 * Supports both:
 * 1) In-App Razorpay SDK Checkout using the public Razorpay Key ID (rzp_test_... / rzp_live_...)
 * 2) Hosted / Server Razorpay Checkout Redirect flow when configured in the Admin Panel
 */
object RazorpayCheckoutBridge {
    private const val TAG = "RazorpayBridge"

    private val _events = MutableSharedFlow<RazorpayCheckoutEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<RazorpayCheckoutEvent> = _events.asSharedFlow()

    @Volatile
    private var pendingMeta: PendingCheckoutMeta? = null

    @Volatile
    var isCheckoutActive: Boolean = false
        private set

    fun preload(activity: Activity) {
        runCatching { Checkout.preload(activity.applicationContext) }
            .onFailure { Log.w(TAG, "Razorpay preload skipped: ${it.localizedMessage}") }
    }

    fun launchSubscriptionCheckout(
        activity: Activity,
        razorpayKeyId: String,
        planId: String,
        planName: String,
        baseAmountInr: Int,
        gstAmountInr: Int,
        totalAmountInr: Int,
        userEmail: String,
        userName: String,
        isQueuedPurchase: Boolean
    ): Result<Unit> {
        val cleanKey = razorpayKeyId.trim()
        if (cleanKey.isBlank() || (!cleanKey.startsWith("rzp_test_") && !cleanKey.startsWith("rzp_live_"))) {
            return Result.failure(
                IllegalStateException("Razorpay Key ID is not configured yet in Admin Panel. Configure a valid rzp_test_ or rzp_live_ Key ID (or enable Redirect Checkout URL).")
            )
        }
        return runCatching {
            pendingMeta = PendingCheckoutMeta(
                planId = planId,
                planName = planName,
                baseAmountInr = baseAmountInr,
                gstAmountInr = gstAmountInr,
                totalAmountInr = totalAmountInr,
                isQueuedPurchase = isQueuedPurchase
            )
            isCheckoutActive = true

            val checkout = Checkout()
            checkout.setKeyID(cleanKey)

            val options = JSONObject().apply {
                put("name", "Minesaf AI")
                put(
                    "description",
                    if (isQueuedPurchase) {
                        "Queue Ad-Free Plan: $planName (Base ₹$baseAmountInr + GST ₹$gstAmountInr)"
                    } else {
                        "$planName Ad-Free Plan (Base ₹$baseAmountInr + GST ₹$gstAmountInr)"
                    }
                )
                put("currency", "INR")
                put("amount", totalAmountInr * 100) // paise
                put("send_sms_hash", true)
                put(
                    "prefill",
                    JSONObject().apply {
                        if (userEmail.isNotBlank()) put("email", userEmail)
                    }
                )
                put(
                    "notes",
                    JSONObject().apply {
                        put("plan_id", planId)
                        put("plan_name", planName)
                        put("queued", isQueuedPurchase.toString())
                        put("user_name", userName.take(60))
                    }
                )
                put(
                    "theme",
                    JSONObject().apply {
                        put("color", "#1E3A5F")
                    }
                )
            }
            checkout.open(activity, options)
        }.onFailure { err ->
            pendingMeta = null
            isCheckoutActive = false
            Log.e(TAG, "Failed to launch Razorpay checkout", err)
        }
    }

    /**
     * Launches a server/hosted Razorpay Checkout URL configured in the standalone Admin Panel.
     * Appends plan, GST breakdown, and creator identity query parameters cleanly to HTTPS URLs.
     */
    fun launchRedirectCheckout(
        activity: Activity,
        checkoutBaseUrl: String,
        razorpayKeyId: String,
        razorpayMode: String,
        userId: String,
        userEmail: String,
        userName: String,
        planId: String,
        planName: String,
        baseAmountInr: Int,
        gstAmountInr: Int,
        totalAmountInr: Int,
        isQueuedPurchase: Boolean
    ): Result<Unit> {
        val trimmedUrl = checkoutBaseUrl.trim()
        if (!trimmedUrl.startsWith("https://", ignoreCase = true)) {
            return Result.failure(
                IllegalStateException("Razorpay Checkout Redirect URL must start with https:// in the Admin Panel.")
            )
        }
        return runCatching {
            val uriBuilder = Uri.parse(trimmedUrl).buildUpon()
                .appendQueryParameter("plan_id", planId)
                .appendQueryParameter("plan_name", planName)
                .appendQueryParameter("amount", totalAmountInr.toString())
                .appendQueryParameter("base_amount", baseAmountInr.toString())
                .appendQueryParameter("gst_amount", gstAmountInr.toString())
                .appendQueryParameter("currency", "INR")
                .appendQueryParameter("queued", isQueuedPurchase.toString())
                .appendQueryParameter("mode", razorpayMode.ifBlank { "test" })
                .appendQueryParameter("uid", userId)
            if (userEmail.isNotBlank()) uriBuilder.appendQueryParameter("email", userEmail)
            if (userName.isNotBlank()) uriBuilder.appendQueryParameter("name", userName.take(60))
            if (razorpayKeyId.isNotBlank()) uriBuilder.appendQueryParameter("key_id", razorpayKeyId.trim())

            val intent = Intent(Intent.ACTION_VIEW, uriBuilder.build()).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(intent)
        }.onFailure { err ->
            Log.e(TAG, "Failed to launch Razorpay redirect checkout", err)
        }
    }

    fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        val meta = pendingMeta ?: return
        pendingMeta = null
        isCheckoutActive = false
        val payId = razorpayPaymentId?.trim().orEmpty().ifBlank { paymentData?.paymentId?.trim().orEmpty() }
        val orderId = paymentData?.orderId?.trim().orEmpty()
        val signature = paymentData?.signature?.trim().orEmpty()
        _events.tryEmit(
            RazorpayCheckoutEvent.Success(
                paymentId = payId,
                orderId = orderId,
                signature = signature,
                planId = meta.planId,
                planName = meta.planName,
                baseAmountInr = meta.baseAmountInr,
                gstAmountInr = meta.gstAmountInr,
                totalAmountInr = meta.totalAmountInr,
                isQueuedPurchase = meta.isQueuedPurchase
            )
        )
    }

    fun onPaymentError(code: Int, response: String?, @Suppress("UNUSED_PARAMETER") paymentData: PaymentData?) {
        val meta = pendingMeta
        pendingMeta = null
        isCheckoutActive = false
        val cleanMsg = parseRazorpayErrorMessage(response)
        _events.tryEmit(
            RazorpayCheckoutEvent.Failure(
                code = code,
                message = cleanMsg,
                planId = meta?.planId.orEmpty(),
                planName = meta?.planName.orEmpty(),
                totalAmountInr = meta?.totalAmountInr ?: 0
            )
        )
    }

    private fun parseRazorpayErrorMessage(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return "Payment was cancelled or could not be completed."
        return runCatching {
            val json = JSONObject(trimmed)
            val err = json.optJSONObject("error")
            err?.optString("description")?.takeIf { it.isNotBlank() }
                ?: json.optString("description").takeIf { it.isNotBlank() }
                ?: trimmed
        }.getOrDefault(trimmed)
    }
}
