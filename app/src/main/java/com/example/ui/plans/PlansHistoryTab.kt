package com.example.ui.plans

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.sp
import com.example.core.BillingVerificationManager
import com.example.core.SubscriptionInvoiceData
import com.example.core.SubscriptionInvoiceGenerator
import com.example.core.SupportSettingsManager
import kotlinx.coroutines.launch
import com.example.data.model.BillingTransaction
import com.example.data.model.PaymentRecord
import com.example.data.model.ReferralReward
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import java.text.SimpleDateFormat
import java.util.Locale

private enum class HistoryFilterChip(val label: String) {
    SUBSCRIPTIONS("Subscriptions"),
    REWARDS("Rewards"),
    PAYOUTS("Payouts")
}

@Composable
internal fun PlansHistoryTab(
    profile: UserProfile?,
    paymentRecords: List<PaymentRecord>,
    billingTransactions: List<BillingTransaction> = emptyList(),
    rewards: List<ReferralReward>,
    withdrawals: List<WithdrawalRequest>,
    commissionPercent: Int = 10,
    supportEmail: String = SupportSettingsManager.DEFAULT_SUPPORT_EMAIL,
    onClearSubscriptions: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val historyScope = rememberCoroutineScope()
    var activeFilter by rememberSaveable { mutableStateOf(HistoryFilterChip.SUBSCRIPTIONS) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var pendingEmailRecord by remember { mutableStateOf<Pair<PaymentRecord, String>?>(null) }
    var phonePromptText by remember { mutableStateOf("") }
    var phonePromptError by remember { mutableStateOf<String?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.ENGLISH) }

    // Deduplicate Google Play / Admin Gift transactions not already mirrored in paymentRecords
    val playOrUnifiedOnlyTx = remember(billingTransactions, paymentRecords) {
        val recIds = paymentRecords.map { it.paymentId.trim() }.filter { it.isNotBlank() }.toSet()
        billingTransactions.filter { tx ->
            tx.isAdminGift ||
                tx.gateway == BillingTransaction.GATEWAY_GOOGLE_PLAY ||
                (tx.orderId.isBlank() || tx.orderId !in recIds)
        }
    }

    val totalPaid = remember(paymentRecords, playOrUnifiedOnlyTx) {
        paymentRecords
            .filter { it.status.equals("successful", ignoreCase = true) || it.status.isBlank() }
            .sumOf { it.amountInr } +
            playOrUnifiedOnlyTx
                .filter { it.status.equals(BillingTransaction.STATUS_SUCCESS, ignoreCase = true) }
                .sumOf { it.amountInr }
    }
    val totalRewards = remember(rewards) {
        rewards.filter { !it.status.equals("cancelled", ignoreCase = true) }.sumOf { it.bonusInr }
    }
    val totalPayouts = remember(withdrawals) {
        withdrawals.filter { !it.status.equals("rejected", ignoreCase = true) }.sumOf { it.amountInr }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Filter Chips: Subscriptions | Rewards | Payouts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HistoryFilterChip.entries.forEach { chip ->
                val selected = activeFilter == chip
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) SkripzoNeuTokens.MintAccentSoft else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (selected) SkripzoNeuTokens.MintRing else SkripzoNeuTokens.Divider
                    ),
                    shadowElevation = if (selected) 1.dp else 2.dp,
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .clickable { activeFilter = chip }
                        .testTag("history_chip_${chip.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = chip.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkSecondary
                        )
                    }
                }
            }
        }

        // 2. Summary Strip + optional Clear button
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val summaryText = when (activeFilter) {
                HistoryFilterChip.SUBSCRIPTIONS -> "${paymentRecords.size + playOrUnifiedOnlyTx.size} Records • Total Paid ₹$totalPaid"
                HistoryFilterChip.REWARDS -> "${rewards.size} Records • Total Earned ₹$totalRewards"
                HistoryFilterChip.PAYOUTS -> "${withdrawals.size} Records • Total ₹$totalPayouts"
            }
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = SkripzoNeuTokens.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (activeFilter == HistoryFilterChip.SUBSCRIPTIONS && paymentRecords.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                    modifier = Modifier
                        .clickable { showClearConfirm = true }
                        .testTag("history_clear_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Clear history",
                            tint = SkripzoNeuTokens.InkSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = SkripzoNeuTokens.InkSecondary
                        )
                    }
                }
            }
        }

        // 3. Record Cards (no raw MSUB / pay_ IDs!)
        when (activeFilter) {
            HistoryFilterChip.SUBSCRIPTIONS -> {
                if (paymentRecords.isEmpty() && playOrUnifiedOnlyTx.isEmpty()) {
                    EmptyHistoryCard(
                        title = "No subscriptions yet",
                        subtitle = "Your Google Play subscriptions and gifted plans will appear here."
                    )
                } else {
                    playOrUnifiedOnlyTx.forEach { tx ->
                        val statusLabel = when (tx.status.uppercase()) {
                            BillingTransaction.STATUS_SUCCESS -> if (tx.isAdminGift) "Active" else "Success"
                            BillingTransaction.STATUS_REVOKED -> "Revoked"
                            BillingTransaction.STATUS_FAILED -> "Failed"
                            BillingTransaction.STATUS_CANCELLED -> "Cancelled"
                            else -> "Pending"
                        }
                        val gatewayBadge = if (tx.isAdminGift) {
                            buildString {
                                append("Gifted by Admin")
                                if (tx.durationDays > 0) append(" • ${tx.durationDays} days")
                            }
                        } else {
                            when {
                                tx.isTrial -> "Google Play • Trial"
                                tx.isRenewal -> "Google Play • Renewal"
                                tx.billingType == BillingTransaction.BILLING_AUTOPAY -> "Google Play • AutoPay"
                                else -> "Google Play • Subscription"
                            }
                        }
                        val dateLabel = tx.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Recent"
                        val detailNote = buildString {
                            append(gatewayBadge)
                            if (tx.isAdminGift && tx.note.isNotBlank()) {
                                append(" • ")
                                append(tx.note.take(40))
                            } else if (tx.failureReason.isNotBlank() && (statusLabel == "Failed" || statusLabel == "Cancelled")) {
                                append(" • ")
                                append(tx.failureReason.take(40))
                            }
                        }
                        val syntheticRecord = PaymentRecord(
                            id = tx.txId,
                            planId = tx.planId,
                            planName = tx.planName,
                            amountInr = tx.amountInr.toLong(),
                            status = statusLabel.lowercase(),
                            paymentId = tx.orderId.ifBlank { tx.txId },
                            createdAt = tx.createdAt
                        )
                        val isIssueStatus = !tx.isAdminGift && (statusLabel == "Pending" || statusLabel == "Failed")
                        HistoryRecordCard(
                            title = tx.planName.ifBlank { if (tx.isAdminGift) "Gifted Plan" else "SKRIPZO Plan" },
                            dateText = dateLabel,
                            amountText = if (tx.isAdminGift) "₹0 • Gift" else "₹${tx.amountInr}",
                            statusLabel = statusLabel,
                            subtitleNote = detailNote,
                            showInvoiceActions = false,
                            showCheckStatusIcon = false,
                            onCheckStatusClick = {},
                            showReportIcon = isIssueStatus,
                            onReportClick = {
                                val linkedPhone = profile?.primaryPhone?.trim().orEmpty()
                                    .ifBlank { profile?.backupPhone?.trim().orEmpty() }
                                if (linkedPhone.isNotBlank()) {
                                    SupportSettingsManager.launchPaymentSupportEmail(
                                        context = context,
                                        profile = profile,
                                        record = syntheticRecord,
                                        statusLabel = statusLabel,
                                        phoneNumber = linkedPhone,
                                        overrideEmail = supportEmail,
                                        onToast = onToast
                                    )
                                } else {
                                    phonePromptText = ""
                                    phonePromptError = null
                                    pendingEmailRecord = syntheticRecord to statusLabel
                                }
                            }
                        )
                    }

                    paymentRecords.forEach { rec ->
                        val isVerifiedPaid = rec.status.equals("successful", true) || rec.status.isBlank()
                        val statusLabel = when {
                            rec.status.equals("cancelled", true) -> "Cancelled"
                            rec.status.equals("failed", true) -> "Failed"
                            rec.status.equals("pending", true) || rec.status.equals("initiated", true) -> "Pending"
                            rec.queued -> "Queued"
                            else -> "Active"
                        }
                        val dateLabel = rec.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Recent"
                        val invoice = if (isVerifiedPaid) {
                            remember(rec, profile) { SubscriptionInvoiceData.fromPaymentRecord(rec, profile) }
                        } else null
                        val isIssueStatus = statusLabel == "Pending" || statusLabel == "Failed"
                        val badgeNote = buildString {
                            if (rec.verificationMethod.equals("admin_gift", ignoreCase = true) ||
                                rec.adminNote.contains("Gift", ignoreCase = true)
                            ) {
                                append("Gifted by Admin")
                            } else if (rec.adminNote.contains("AutoPay", ignoreCase = true) ||
                                rec.verificationMethod.startsWith("play", ignoreCase = true)
                            ) {
                                append("Google Play • AutoPay")
                            } else {
                                append("Google Play • Subscription")
                            }
                            if (isVerifiedPaid && rec.promoCode.isNotBlank()) append(" • Promo: ${rec.promoCode}")
                        }
                        HistoryRecordCard(
                            title = rec.planName.ifBlank { "SKRIPZO Plan" },
                            dateText = dateLabel,
                            amountText = if (rec.verificationMethod.equals("admin_gift", ignoreCase = true)) "₹0 • Gift" else "₹${rec.amountInr}",
                            statusLabel = statusLabel,
                            subtitleNote = badgeNote,
                            showInvoiceActions = isVerifiedPaid && !rec.verificationMethod.equals("admin_gift", ignoreCase = true),
                            showCheckStatusIcon = false,
                            onCheckStatusClick = {},
                            showReportIcon = isIssueStatus,
                            onReportClick = {
                                val linkedPhone = profile?.primaryPhone?.trim().orEmpty()
                                    .ifBlank { profile?.backupPhone?.trim().orEmpty() }
                                if (linkedPhone.isNotBlank()) {
                                    SupportSettingsManager.launchPaymentSupportEmail(
                                        context = context,
                                        profile = profile,
                                        record = rec,
                                        statusLabel = statusLabel,
                                        phoneNumber = linkedPhone,
                                        overrideEmail = supportEmail,
                                        onToast = onToast
                                    )
                                } else {
                                    phonePromptText = ""
                                    phonePromptError = null
                                    pendingEmailRecord = rec to statusLabel
                                }
                            },
                            onDownloadPdf = {
                                if (invoice != null) {
                                    SubscriptionInvoiceGenerator.generateAndSharePdf(context, invoice)
                                        .onFailure { onToast(it.localizedMessage ?: "Unable to export PDF invoice.") }
                                }
                            },
                            onSavePng = {
                                if (invoice != null) {
                                    SubscriptionInvoiceGenerator.saveAsPngImage(context, invoice)
                                        .onSuccess { msg -> onToast(msg) }
                                        .onFailure { onToast(it.localizedMessage ?: "Unable to save PNG invoice.") }
                                }
                            }
                        )
                    }
                }
            }

            HistoryFilterChip.REWARDS -> {
                if (rewards.isEmpty()) {
                    EmptyHistoryCard(
                        title = "No referral rewards yet",
                        subtitle = "Share your code to earn $commissionPercent% on base plan price (excl. GST)."
                    )
                } else {
                    rewards.forEach { rew ->
                        val statusLabel = when {
                            rew.status.equals("unlocked", true) -> "Paid"
                            rew.status.equals("cancelled", true) -> "Cancelled"
                            else -> "Pending"
                        }
                        val dateLabel = rew.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Recent"
                        val baseAmt = if (rew.commissionBaseAmount > 0L) rew.commissionBaseAmount else rew.paidAmountInr
                        val commNote = if (baseAmt > 0L && rew.bonusInr > 0L) {
                            "${rew.commissionPercent}% of ₹$baseAmt base (excl. GST)"
                        } else ""
                        HistoryRecordCard(
                            title = rew.refereeName.ifBlank { "Friend Referral" },
                            dateText = dateLabel,
                            amountText = "+₹${rew.bonusInr}",
                            statusLabel = statusLabel,
                            subtitleNote = commNote
                        )
                    }
                }
            }

            HistoryFilterChip.PAYOUTS -> {
                if (withdrawals.isEmpty()) {
                    EmptyHistoryCard(
                        title = "No payout requests yet",
                        subtitle = "Your voucher, UPI, and bank withdrawals will show here."
                    )
                } else {
                    withdrawals.forEach { wd ->
                        val label = when {
                            wd.type.equals("voucher", true) -> "${wd.voucherBrand.ifBlank { "Gift" }} Voucher"
                            wd.type.equals("upi", true) -> "UPI Withdrawal"
                            else -> "Bank Transfer"
                        }
                        val statusLabel = when {
                            wd.status.equals("successful", true) -> "Paid"
                            wd.status.equals("rejected", true) -> "Rejected"
                            else -> "Pending"
                        }
                        val dateLabel = wd.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Recent"
                        HistoryRecordCard(
                            title = label,
                            dateText = dateLabel,
                            amountText = "₹${wd.amountInr}",
                            statusLabel = statusLabel
                        )
                    }
                }
            }
        }
    }

    pendingEmailRecord?.let { (rec, statusLabel) ->
        AlertDialog(
            onDismissRequest = { pendingEmailRecord = null },
            containerColor = SkripzoNeuTokens.CardSurface,
            titleContentColor = SkripzoNeuTokens.InkPrimary,
            textContentColor = SkripzoNeuTokens.InkSecondary,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Quick Payment Support",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your mobile number for quick support",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SkripzoNeuTokens.InkSecondary
                    )
                    OutlinedTextField(
                        value = phonePromptText,
                        onValueChange = { input ->
                            phonePromptText = input.filter { it.isDigit() || it == '+' || it == ' ' }.take(15)
                            phonePromptError = null
                        },
                        label = { Text("Mobile Number") },
                        placeholder = { Text("e.g. 9876543210") },
                        singleLine = true,
                        isError = phonePromptError != null,
                        supportingText = phonePromptError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_report_phone_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val digitsOnly = phonePromptText.filter { it.isDigit() }
                        if (digitsOnly.length < 10) {
                            phonePromptError = "Please enter a valid 10-digit mobile number."
                            return@Button
                        }
                        val cleanPhone = phonePromptText.trim()
                        pendingEmailRecord = null
                        SupportSettingsManager.launchPaymentSupportEmail(
                            context = context,
                            profile = profile,
                            record = rec,
                            statusLabel = statusLabel,
                            phoneNumber = cleanPhone,
                            overrideEmail = supportEmail,
                            onToast = onToast
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SkripzoNeuTokens.EmeraldActive),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("history_report_continue_email_btn")
                ) {
                    Text(
                        text = "Continue to Email",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingEmailRecord = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = SkripzoNeuTokens.InkSecondary)
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = com.example.ui.components.SkripzoNeuTokens.CardSurface,
            titleContentColor = SkripzoNeuTokens.InkPrimary,
            textContentColor = SkripzoNeuTokens.InkSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Clear History?", fontWeight = FontWeight.Bold) },
            text = { Text("Hide these subscription entries from this view? Your active plan stays unaffected.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearSubscriptions()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SkripzoNeuTokens.EmeraldActive),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel", color = SkripzoNeuTokens.InkSecondary)
                }
            }
        )
    }
}

@Composable
private fun HistoryRecordCard(
    title: String,
    dateText: String,
    amountText: String,
    statusLabel: String,
    subtitleNote: String = "",
    showInvoiceActions: Boolean = false,
    showCheckStatusIcon: Boolean = false,
    onCheckStatusClick: () -> Unit = {},
    showReportIcon: Boolean = false,
    onReportClick: () -> Unit = {},
    onDownloadPdf: () -> Unit = {},
    onSavePng: () -> Unit = {}
) {
    val (pillBg, pillText) = when (statusLabel) {
        "Active", "Paid", "Success" -> SkripzoNeuTokens.EmeraldActive to MaterialTheme.colorScheme.onPrimary
        "Queued" -> SkripzoNeuTokens.MintAccentSoft to SkripzoNeuTokens.EmeraldDeep
        "Pending" -> SkripzoNeuTokens.WarningBg to SkripzoNeuTokens.WarningInk
        "Cancelled" -> MaterialTheme.colorScheme.surfaceVariant to SkripzoNeuTokens.InkSecondary
        else -> SkripzoNeuTokens.DangerSoft to SkripzoNeuTokens.Danger
    }

    SkripzoNeuCard(
        cornerRadius = 20.dp,
        darkBlurPx = 26f,
        darkOffsetYPx = 9f,
        darkAlpha = 0.42f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SkripzoNeuTokens.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = SkripzoNeuTokens.InkSecondary
                    )
                    if (subtitleNote.isNotBlank()) {
                        Text(
                            text = subtitleNote,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = SkripzoNeuTokens.EmeraldActive,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (showCheckStatusIcon) {
                        IconButton(
                            onClick = onCheckStatusClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("history_item_check_status_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Check Payment Status",
                                tint = SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (showReportIcon) {
                        IconButton(
                            onClick = onReportClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("history_item_report_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = "Report $statusLabel payment via email",
                                tint = SkripzoNeuTokens.InkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = pillBg
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = pillText,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = amountText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SkripzoNeuTokens.InkPrimary
                        )
                    }
                }
            }

            if (showInvoiceActions) {
                HorizontalDivider(color = SkripzoNeuTokens.Divider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SkripzoNeuTokens.MintAccentSoft,
                        border = BorderStroke(1.dp, SkripzoNeuTokens.MintRing),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onDownloadPdf)
                            .testTag("history_download_pdf_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDownload,
                                contentDescription = "Download PDF Invoice",
                                tint = SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Download PDF Invoice",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = SkripzoNeuTokens.EmeraldActive,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onSavePng)
                            .testTag("history_save_png_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.IosShare,
                                contentDescription = "Save as Image PNG",
                                tint = SkripzoNeuTokens.InkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Save as Image",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = SkripzoNeuTokens.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard(
    title: String,
    subtitle: String
) {
    SkripzoNeuCard(
        cornerRadius = 22.dp,
        darkBlurPx = 24f,
        darkOffsetYPx = 8f,
        darkAlpha = 0.36f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = SkripzoNeuTokens.InkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SkripzoNeuTokens.InkSecondary
            )
        }
    }
}
