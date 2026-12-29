package com.example.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.example.R
import com.example.data.model.PaymentRecord
import com.example.data.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Dynamic Support / Report Email controller synced live from Firestore `app_config/support_settings`
 * (falling back to `app_config/support` and default `support@minesaf.in`).
 *
 * Also launches pre-filled direct email intents (`ACTION_SENDTO` / `mailto:`) for payment support
 * with ZERO Firestore ticket storage.
 */
object SupportSettingsManager {

    private const val TAG = "SupportSettingsManager"
    const val DEFAULT_SUPPORT_EMAIL = "support@minesaf.in"

    private val _supportEmail = MutableStateFlow(DEFAULT_SUPPORT_EMAIL)
    val supportEmail: StateFlow<String> = _supportEmail.asStateFlow()

    private var settingsListener: ListenerRegistration? = null
    private var legacyListener: ListenerRegistration? = null
    private var hasExplicitSettingsEmail = false

    fun startSync(context: Context) {
        if (settingsListener != null || !isFirebaseInitialized(context)) return
        runCatching {
            val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))

            settingsListener = db.collection("app_config").document("support_settings")
                .addSnapshotListener { snap, error ->
                    if (error != null) {
                        Log.w(TAG, "support_settings listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    val payload = snap?.get("payload") as? Map<*, *>
                    val email = (payload?.get("supportEmail") as? String)?.trim().orEmpty()
                    if (isValidEmail(email)) {
                        hasExplicitSettingsEmail = true
                        _supportEmail.value = email
                    }
                }

            legacyListener = db.collection("app_config").document("support")
                .addSnapshotListener { snap, _ ->
                    if (hasExplicitSettingsEmail) return@addSnapshotListener
                    val payload = snap?.get("payload") as? Map<*, *>
                    val email = (payload?.get("supportEmail") as? String)?.trim().orEmpty()
                    if (isValidEmail(email)) {
                        _supportEmail.value = email
                    }
                }
        }.onFailure { err ->
            Log.w(TAG, "Failed starting support email sync: ${err.message}")
        }
    }

    fun stopSync() {
        settingsListener?.remove()
        settingsListener = null
        legacyListener?.remove()
        legacyListener = null
        hasExplicitSettingsEmail = false
    }

    fun resolveDeviceLabel(context: Context): String {
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { "Unavailable" }
        val model = listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { !it.isNullOrBlank() }
            .joinToString(" ")
            .ifBlank { "Android Device" }
        return "$androidId ($model)"
    }

    fun buildPaymentSupportBody(
        context: Context,
        profile: UserProfile?,
        record: PaymentRecord,
        statusLabel: String,
        phoneNumber: String
    ): String {
        val userName = profile?.fullName?.ifBlank { record.userName }?.ifBlank { "SKRIPZO User" } ?: "SKRIPZO User"
        val handleName = profile?.youtubeHandle?.trim().orEmpty().ifBlank { "Not set" }
        val uid = profile?.userId?.ifBlank { profile.id }?.ifBlank { record.userId }.orEmpty().ifBlank { "Unavailable" }
        val userEmail = profile?.email?.ifBlank { record.userEmail }.orEmpty().ifBlank { "Unavailable" }
        val deviceInfo = resolveDeviceLabel(context)
        val planName = record.planName.ifBlank { "SKRIPZO Plan" }
        val orderId = record.orderId.ifBlank { record.paymentId }.ifBlank { record.subscriptionId }.ifBlank { record.id }.ifBlank { "N/A" }

        return buildString {
            appendLine("Hello SKRIPZO Support Team,")
            appendLine()
            appendLine("I need help with my subscription payment. Details are below:")
            appendLine()
            appendLine("User Name: $userName")
            appendLine("Handle Name: $handleName")
            appendLine("User ID (uid): $uid")
            appendLine("User Email: $userEmail")
            appendLine("Phone Number: ${phoneNumber.trim()}")
            appendLine("Device ID: $deviceInfo")
            appendLine("Subscription Plan Name: $planName")
            appendLine("Order ID: $orderId")
            appendLine("Payment Status: $statusLabel")
            appendLine()
            appendLine("Please check and activate or resolve this payment. Thank you!")
        }.trim()
    }

    /**
     * Opens the user's Email app via `ACTION_SENDTO` (`mailto:`) pre-addressed to Admin's live support email.
     * Creates ZERO Firestore tickets.
     */
    fun launchPaymentSupportEmail(
        context: Context,
        profile: UserProfile?,
        record: PaymentRecord,
        statusLabel: String,
        phoneNumber: String,
        overrideEmail: String = "",
        onToast: (String) -> Unit
    ) {
        val recipient = overrideEmail.trim().takeIf { isValidEmail(it) }
            ?: _supportEmail.value.takeIf { isValidEmail(it) }
            ?: DEFAULT_SUPPORT_EMAIL

        val planName = record.planName.ifBlank { "SKRIPZO Plan" }
        val subject = "SKRIPZO Payment Support — $planName"
        val body = buildPaymentSupportBody(
            context = context,
            profile = profile,
            record = record,
            statusLabel = statusLabel,
            phoneNumber = phoneNumber
        )

        val mailtoUri = Uri.parse(
            "mailto:${Uri.encode(recipient)}" +
                "?subject=${Uri.encode(subject)}" +
                "&body=${Uri.encode(body)}"
        )
        val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Send Support Email"))
        } catch (_: ActivityNotFoundException) {
            onToast("No email app found. Please write to $recipient")
        } catch (_: Exception) {
            onToast("Unable to open email app. Please email $recipient")
        }
    }

    private fun isValidEmail(value: String): Boolean {
        val clean = value.trim()
        return clean.length in 5..120 &&
            clean.contains("@") &&
            clean.substringAfter("@").contains(".") &&
            !clean.contains(" ")
    }
}
