package com.example.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BillingVerificationManager
import com.example.data.model.BillingTransaction
import com.example.data.model.SubscriptionPlanConfig
import com.example.data.model.UserProfile
import com.example.ui.components.SkripzoFloatingModalBottomSheet
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuTokens
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ManageSubscriptionsSheet(
    profile: UserProfile?,
    availablePlans: List<SubscriptionPlanConfig>,
    onOpenPlans: () -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

    var isSyncing by remember { mutableStateOf(false) }
    var lastSyncNote by remember { mutableStateOf("") }

    val nowMs = System.currentTimeMillis()
    val hasActivePaid = profile?.hasActivePaidPlan(nowMs) == true
    val isAdminGift = hasActivePaid && profile?.isAdminGift == true
    val isPlaySource = !isAdminGift && (
        profile?.billingSource == BillingTransaction.GATEWAY_GOOGLE_PLAY ||
            profile?.activeGateway == BillingTransaction.GATEWAY_GOOGLE_PLAY
        )
    val isTrialActive = hasActivePaid && !isAdminGift && profile?.isTrialActive == true
    val isCancelledAtCycleEnd = hasActivePaid && !isAdminGift && profile?.cancelAtCycleEnd == true
    val isAutoPayOn = hasActivePaid && isPlaySource && !isCancelledAtCycleEnd
    val daysLeft = if (hasActivePaid) profile?.activePlanDaysRemaining(nowMs) ?: 0 else 0

    val activePlanTitle = profile?.activePlanName?.ifBlank { profile.planName }?.ifBlank { "Free Plan" } ?: "Free Plan"

    val statusText = when {
        isAdminGift -> "Gifted by Admin"
        isTrialActive -> "Trial Active"
        isCancelledAtCycleEnd -> "Cancels at Cycle End"
        isAutoPayOn -> "AutoPay ON"
        hasActivePaid -> "Active"
        profile?.subscriptionStatus.equals("failed", true) -> "Payment Failed"
        profile?.subscriptionStatus.equals("expired", true) -> "Expired"
        profile?.subscriptionStatus.equals("cancelled", true) -> "Cancelled"
        else -> "Free Plan"
    }
    val paymentMethodText = when {
        isAdminGift -> "Admin Gift (No AutoPay)"
        !hasActivePaid && profile?.billingSource.isNullOrBlank() -> "None (Free Tier)"
        isPlaySource -> "Google Play AutoPay"
        else -> "Google Play Billing"
    }
    val expiryMillis = profile?.expiresAtMillis?.takeIf { it > 0L }
        ?: profile?.subscriptionExpiresAt?.toDate()?.time
        ?: profile?.planExpiresAt?.toDate()?.time
        ?: 0L
    val expiryLabel = if (expiryMillis > 0L) {
        val dateStr = dateFmt.format(java.util.Date(expiryMillis))
        val daysSuffix = if (daysLeft > 0) " ($daysLeft ${if (daysLeft == 1) "day" else "days"} left)" else ""
        when {
            isAdminGift -> "Gifted Plan • Expires $dateStr$daysSuffix"
            isCancelledAtCycleEnd -> "Access Until: $dateStr$daysSuffix"
            isTrialActive -> "Trial Ends / Renews: $dateStr$daysSuffix"
            isAutoPayOn -> "Next Renewal: $dateStr$daysSuffix"
            else -> "Valid Until: $dateStr$daysSuffix"
        }
    } else {
        "No active renewal date"
    }

    val (badgeBg, badgeText) = when (statusText) {
        "Gifted by Admin", "Trial Active", "AutoPay ON", "Active" -> SkripzoNeuTokens.MintAccentSoft to SkripzoNeuTokens.EmeraldActive
        "Payment Failed" -> SkripzoNeuTokens.DangerSoft to SkripzoNeuTokens.Danger
        "Cancels at Cycle End", "Expired", "Cancelled" -> SkripzoNeuTokens.WarningBg to SkripzoNeuTokens.WarningInk
        else -> scheme.surfaceVariant to SkripzoNeuTokens.InkSecondary
    }

    SkripzoFloatingModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WorkspacePremium,
                        contentDescription = null,
                        tint = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Manage Subscriptions",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SkripzoNeuTokens.InkPrimary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("manage_subs_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close Manage Subscriptions",
                        tint = SkripzoNeuTokens.InkSecondary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = scheme.surfaceContainer,
                border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (hasActivePaid) activePlanTitle else "Free Plan",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = SkripzoNeuTokens.InkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = badgeBg
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp
                                ),
                                color = badgeText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = SkripzoNeuTokens.Divider)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Payment Method", style = MaterialTheme.typography.bodySmall, color = SkripzoNeuTokens.InkSecondary)
                        Text(paymentMethodText, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = SkripzoNeuTokens.InkPrimary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Schedule", style = MaterialTheme.typography.bodySmall, color = SkripzoNeuTokens.InkSecondary)
                        Text(expiryLabel, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = SkripzoNeuTokens.InkPrimary)
                    }
                    if (isAdminGift && !profile?.giftNote.isNullOrBlank()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Gift Note", style = MaterialTheme.typography.bodySmall, color = SkripzoNeuTokens.InkSecondary)
                            Text(
                                profile?.giftNote.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = SkripzoNeuTokens.EmeraldActive
                            )
                        }
                    }
                }
            }

            if (isAutoPayOn && isPlaySource && !isAdminGift) {
                SkripzoNeuButton(
                    onClick = {
                        BillingVerificationManager.openPlaySubscriptionManagement(
                            context = context,
                            productId = profile?.activeGooglePlayProductId.orEmpty()
                        )
                    },
                    isAccent = true,
                    height = 50.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.testTag("manage_subs_cancel_autopay_btn")
                ) {
                    Text(
                        text = "Manage / Cancel on Google Play",
                        fontWeight = FontWeight.Bold,
                        color = scheme.onPrimary
                    )
                }
            } else if (!isAdminGift) {
                SkripzoNeuButton(
                    onClick = {
                        onDismiss()
                        onOpenPlans()
                    },
                    isAccent = true,
                    height = 50.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.testTag("manage_subs_view_plans_btn")
                ) {
                    Text(
                        text = if (hasActivePaid) "Upgrade / View Plans" else "Explore Pro Plans",
                        fontWeight = FontWeight.Bold,
                        color = scheme.onPrimary
                    )
                }
            }

            SkripzoNeuButton(
                onClick = {
                    val uid = profile?.userId.orEmpty().ifBlank { profile?.id.orEmpty() }
                    isSyncing = true
                    scope.launch {
                        val summary = BillingVerificationManager.syncAndRecoverPurchases(
                            context = context,
                            uid = uid,
                            profile = profile,
                            availablePlans = availablePlans
                        )
                        isSyncing = false
                        lastSyncNote = summary.message
                        onToast(summary.message)
                    }
                },
                enabled = !isSyncing,
                height = 48.dp,
                cornerRadius = 14.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("manage_subs_restore_btn")
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        color = SkripzoNeuTokens.EmeraldActive,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Syncing...", fontWeight = FontWeight.SemiBold, color = SkripzoNeuTokens.EmeraldActive)
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        tint = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Restore / Sync Purchases",
                        fontWeight = FontWeight.Bold,
                        color = SkripzoNeuTokens.EmeraldActive
                    )
                }
            }

            if (lastSyncNote.isNotBlank()) {
                Text(
                    text = lastSyncNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = SkripzoNeuTokens.InkSecondary
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
