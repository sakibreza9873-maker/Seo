package com.example.ui.plans

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AdPlacement
import com.example.core.DeviceUtils
import com.example.data.model.PaymentCheckoutReceipt
import com.example.data.model.PaymentRecord
import com.example.data.model.PendingSubscriptionReport
import com.example.data.model.PlansConfig
import com.example.data.model.SubscriptionPlanConfig
import com.example.ui.components.MinesafBannerAd
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafGradientButton
import com.example.ui.components.MinesafKpiItem
import com.example.ui.components.MinesafKpiStrip
import com.example.ui.components.MinesafSectionHeader
import com.example.ui.components.MinesafStudioTopBar
import com.example.ui.components.MinesafTabSpec
import com.example.ui.components.MinesafUnderlineTabBar
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.viewmodel.MinesafMainViewModel

private enum class PlansSectionTab(val label: String) {
    PLANS("Plans"),
    HISTORY("History"),
    SUPPORT("Support")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansScreen(
    viewModel: MinesafMainViewModel,
    onOpenPendingReport: () -> Unit
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val plansConfig by viewModel.plansConfig.collectAsStateWithLifecycle()
    val pendingReports by viewModel.pendingReports.collectAsStateWithLifecycle()
    val visiblePaymentRecords by viewModel.visiblePaymentRecords.collectAsStateWithLifecycle()
    val lifetimeSpendInr by viewModel.lifetimeSpendInr.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessingCommerce.collectAsStateWithLifecycle()
    val checkoutStatusLabel by viewModel.checkoutStatusLabel.collectAsStateWithLifecycle()
    val lastReceipt by viewModel.lastPaymentReceipt.collectAsStateWithLifecycle()
    val apiProviders by viewModel.apiProvidersConfig.collectAsStateWithLifecycle()
    val adsConfig by viewModel.adsConfig.collectAsStateWithLifecycle()
    val isAdFree by viewModel.isAdFreeUser.collectAsStateWithLifecycle()
    val isDark = LocalMinesafDarkTheme.current

    var activeSectionTab by remember { mutableStateOf(PlansSectionTab.PLANS) }
    var checkoutPlan by remember { mutableStateOf<SubscriptionPlanConfig?>(null) }
    var showAllPaymentsSheet by remember { mutableStateOf(false) }
    var showAllPendingReports by remember { mutableStateOf(false) }
    var paymentPendingDelete by remember { mutableStateOf<PaymentRecord?>(null) }
    var showClearPaymentHistoryConfirm by remember { mutableStateOf(false) }

    val hasActivePaid = isAdFree
    val enabledPlans = remember(plansConfig.plans) { plansConfig.plans.filter { it.enabled } }
    var selectedPlanId by remember { mutableStateOf("") }
    LaunchedEffect(enabledPlans) {
        if (enabledPlans.isNotEmpty() && enabledPlans.none { it.id == selectedPlanId }) {
            selectedPlanId = (enabledPlans.firstOrNull { it.id == "plan_3m" || it.id == "plan_1y" } ?: enabledPlans.first()).id
        }
    }
    val selectedPlan = enabledPlans.firstOrNull { it.id == selectedPlanId } ?: enabledPlans.firstOrNull()
    val effectiveGst = plansConfig.effectiveGstPercent
    val gatewayReady = plansConfig.razorpayEnabled && plansConfig.hasValidRazorpayKey

    val expiresMs = profile?.planExpiresAt?.toDate()?.time ?: 0L
    val daysLeft = profile?.activePlanDaysRemaining() ?: 0
    val activePlanName = profile?.planName?.ifBlank { "Free Plan" } ?: "Free Plan"
    val activeSubId = profile?.activeSubscriptionId.orEmpty().trim()
    val queued = profile?.queuedPlans.orEmpty()
    var showAllQueued by remember { mutableStateOf(false) }

    val sectionTabs = remember(enabledPlans.size, visiblePaymentRecords.size, pendingReports.size) {
        listOf(
            MinesafTabSpec(PlansSectionTab.PLANS.name, "Plans (${enabledPlans.size})", "plans_tab_plans"),
            MinesafTabSpec(
                PlansSectionTab.HISTORY.name,
                if (visiblePaymentRecords.isNotEmpty()) "History (${visiblePaymentRecords.size})" else "History",
                "plans_tab_history"
            ),
            MinesafTabSpec(
                PlansSectionTab.SUPPORT.name,
                if (pendingReports.isNotEmpty()) "Support (${pendingReports.size})" else "Support",
                "plans_tab_support"
            )
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Crisp Google / YouTube Studio Top App Bar
        MinesafStudioTopBar(
            title = "Plans & Billing",
            subtitle = "100% Ad-Free (+$effectiveGst% GST) • Razorpay",
            actions = {
                Surface(
                    color = if (hasActivePaid) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (hasActivePaid) "AD-FREE" else "FREE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (hasActivePaid) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        )

        // 2. Compact Current Membership & Queued Plans Summary Strip (always visible & uncluttered)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("current_membership_summary_card"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MinesafKpiStrip(
                items = listOf(
                    MinesafKpiItem(
                        label = "Active Plan",
                        value = activePlanName,
                        caption = if (hasActivePaid) "Ad-Free" else "Ad-Supported",
                        highlight = hasActivePaid
                    ),
                    MinesafKpiItem(
                        label = "Expiry / Left",
                        value = if (hasActivePaid) "${daysLeft}d left" else "No expiry",
                        caption = if (hasActivePaid && expiresMs > 0L) DeviceUtils.formatDateShort(expiresMs) else "Upgrade anytime",
                        highlight = hasActivePaid
                    ),
                    MinesafKpiItem(
                        label = "Total Paid",
                        value = DeviceUtils.formatInr(lifetimeSpendInr.toInt()),
                        caption = "Lifetime",
                        highlight = lifetimeSpendInr > 0L
                    )
                )
            )

            if (queued.isNotEmpty() || activeSubId.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = queued.isNotEmpty()) { showAllQueued = !showAllQueued }
                        .testTag("toggle_queued_plans_button")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (queued.isNotEmpty()) {
                                        "Queued Plans (${queued.size}): ${queued.first().planName} auto-starts on expiry"
                                    } else {
                                        "Sub ID: $activeSubId • Smart Queueing ready"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (queued.isNotEmpty()) {
                                Text(
                                    text = if (showAllQueued) "Hide" else "View",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (showAllQueued && queued.isNotEmpty()) {
                            queued.forEachIndexed { index, q ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp)
                                        .testTag("queued_plan_row_$index"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#${index + 1} • ${q.planName} (${q.durationDays}d)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "QUEUED",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Crisp Google / YouTube Underline Tab Bar (Plans | History | Support)
        MinesafUnderlineTabBar(
            tabs = sectionTabs,
            selectedKey = activeSectionTab.name,
            onSelect = { key ->
                PlansSectionTab.entries.firstOrNull { it.name == key }?.let { activeSectionTab = it }
            }
        )

        // 4. Focused Zero-Long-Scroll Viewport Pane
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            when (activeSectionTab) {
                PlansSectionTab.PLANS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!plansConfig.razorpayEnabled) {
                            MinesafCard(
                                borderColor = MaterialTheme.colorScheme.error,
                                contentPadding = 12.dp
                            ) {
                                Text(
                                    text = "Razorpay Checkout Temporarily Paused",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "New subscription purchases are temporarily paused by Admin. Active and queued plans continue working normally.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (!plansConfig.hasValidRazorpayKey) {
                            MinesafCard(
                                borderColor = MaterialTheme.colorScheme.error,
                                contentPadding = 12.dp
                            ) {
                                Text(
                                    text = "Razorpay Gateway Setup Pending",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "Admin needs to connect a valid Razorpay Key ID (rzp_test_... or rzp_live_...) in the Admin Panel before checkout can launch.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (!checkoutStatusLabel.isNullOrBlank()) {
                            MinesafCard(
                                borderColor = MaterialTheme.colorScheme.primary,
                                contentPadding = 12.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = checkoutStatusLabel.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        if (enabledPlans.isEmpty() || selectedPlan == null) {
                            MinesafCard {
                                Text(
                                    text = "No paid plans are currently active. Check back soon or contact Admin support.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            // Horizontal Duration Tier Selector Pills (Google One style)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                enabledPlans.forEach { plan ->
                                    val isSelected = plan.id == selectedPlan.id
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 74.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { selectedPlanId = plan.id }
                                            .testTag("plan_tier_chip_${plan.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = when {
                                                    plan.durationDays >= 360 -> "1 Year"
                                                    plan.durationDays >= 85 -> "3 Months"
                                                    plan.durationDays >= 28 -> "1 Month"
                                                    else -> "${plan.durationDays}d"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Text(
                                                text = DeviceUtils.formatInr(plan.priceInr),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                            if (plan.badge.isNotBlank()) {
                                                Text(
                                                    text = plan.badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Focused Selected Plan Checkout Card (+18% GST & Razorpay CTA)
                            SubscriptionPlanCard(
                                plan = selectedPlan,
                                gstPercent = effectiveGst,
                                isQueueMode = hasActivePaid,
                                checkoutEnabled = gatewayReady,
                                gatewayKeyMissing = plansConfig.razorpayEnabled && !plansConfig.hasValidRazorpayKey,
                                isProcessing = isProcessing,
                                onBuy = { checkoutPlan = selectedPlan }
                            )
                        }

                        if (!isAdFree && adsConfig.adsEnabled && adsConfig.bannerEnabled) {
                            MinesafBannerAd(
                                placement = AdPlacement.PLANS_FOOTER_BANNER,
                                adsConfig = adsConfig,
                                isAdFree = isAdFree
                            )
                        }
                    }
                }

                PlansSectionTab.HISTORY -> {
                    val previewRecords = remember(visiblePaymentRecords) { visiblePaymentRecords.take(4) }
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 8.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("payment_history_card")
                    ) {
                        MinesafSectionHeader(
                            title = "Payment & Subscription History",
                            subtitle = if (visiblePaymentRecords.isEmpty()) {
                                "Total Paid: ${DeviceUtils.formatInr(lifetimeSpendInr.toInt())} • Verified records"
                            } else {
                                "Recent ${previewRecords.size} of ${visiblePaymentRecords.size} • Total Paid ${DeviceUtils.formatInr(lifetimeSpendInr.toInt())}"
                            },
                            icon = Icons.Outlined.Verified
                        )

                        if (previewRecords.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No subscription payment records yet. Every purchase generates a trackable Subscription ID (MSUB-...) right here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                previewRecords.forEach { record ->
                                    PaymentHistoryRow(
                                        record = record,
                                        onDeleteClick = { paymentPendingDelete = record }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showAllPaymentsSheet = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("view_all_payment_history_button")
                            ) {
                                Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (visiblePaymentRecords.size > previewRecords.size) {
                                        "View All (${visiblePaymentRecords.size})"
                                    } else {
                                        "View All"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (visiblePaymentRecords.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showClearPaymentHistoryConfirm = true },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier
                                        .height(46.dp)
                                        .testTag("clear_payment_history_button")
                                ) {
                                    Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Clear", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }

                PlansSectionTab.SUPPORT -> {
                    val visibleReports = if (showAllPendingReports) pendingReports else pendingReports.take(3)
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 10.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MinesafSectionHeader(
                            title = "Payment Pending or Not Activated?",
                            subtitle = "If Razorpay deducted money and your plan has not activated yet, report it directly to Admin.",
                            icon = Icons.Outlined.ReportProblem,
                            iconContainerColor = MaterialTheme.colorScheme.errorContainer,
                            iconTint = MaterialTheme.colorScheme.error
                        )
                        OutlinedButton(
                            onClick = onOpenPendingReport,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("report_pending_subscription_button")
                        ) {
                            Icon(Icons.Outlined.ReportProblem, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Report Pending Subscription", style = MaterialTheme.typography.labelLarge)
                        }

                        if (pendingReports.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Submitted Reports (${pendingReports.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (pendingReports.size > 3) {
                                    TextButton(
                                        onClick = { showAllPendingReports = !showAllPendingReports },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text(
                                            text = if (showAllPendingReports) "Show fewer" else "View all (${pendingReports.size})",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                visibleReports.forEach { report ->
                                    PendingReportRow(report = report)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    checkoutPlan?.let { selected ->
        InAppRazorpayCheckoutSheet(
            plan = selected,
            plansConfig = plansConfig,
            hasServerOrderBackend = apiProviders.hasValidHttpsBackend,
            isQueueMode = hasActivePaid,
            isProcessing = isProcessing,
            checkoutStatusLabel = checkoutStatusLabel,
            onConfirmPay = {
                checkoutPlan = null
                viewModel.launchPlanCheckout(activity, selected)
            },
            onDismiss = { checkoutPlan = null }
        )
    }

    lastReceipt?.let { receipt ->
        PaymentCheckoutReceiptDialog(
            receipt = receipt,
            onRetry = {
                val retryPlan = plansConfig.plans.firstOrNull { it.id == receipt.planId }
                viewModel.dismissPaymentReceipt()
                if (retryPlan != null) {
                    checkoutPlan = retryPlan
                }
            },
            onReportIssue = {
                viewModel.dismissPaymentReceipt()
                onOpenPendingReport()
            },
            onDismiss = { viewModel.dismissPaymentReceipt() }
        )
    }

    if (showAllPaymentsSheet) {
        PaymentHistoryBottomSheet(
            records = visiblePaymentRecords,
            lifetimeSpendInr = lifetimeSpendInr,
            onDeleteItem = { paymentPendingDelete = it },
            onClearAll = { showClearPaymentHistoryConfirm = true },
            onDismiss = { showAllPaymentsSheet = false }
        )
    }

    paymentPendingDelete?.let { pendingRecord ->
        AlertDialog(
            onDismissRequest = { paymentPendingDelete = null },
            title = { Text("Delete Payment Record?") },
            text = {
                Text(
                    "Remove \"${pendingRecord.planName.ifBlank { pendingRecord.planId }} • ${DeviceUtils.formatInr(pendingRecord.amountInr.toInt())}\" from your payment history list? Your active plans and lifetime total remain preserved."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePaymentHistoryItem(pendingRecord)
                        paymentPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_payment_record_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { paymentPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearPaymentHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearPaymentHistoryConfirm = false },
            title = { Text("Clear Payment History?") },
            text = {
                Text(
                    "This will clear all ${visiblePaymentRecords.size} entries from your visible payment & subscription history. Your active/queued plans and lifetime total remain preserved."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearPaymentHistoryConfirm = false
                        viewModel.clearPaymentHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_clear_payment_history_button")
                ) {
                    Text("Clear History")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearPaymentHistoryConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SubscriptionPlanCard(
    plan: SubscriptionPlanConfig,
    gstPercent: Int,
    isQueueMode: Boolean,
    checkoutEnabled: Boolean,
    gatewayKeyMissing: Boolean,
    isProcessing: Boolean,
    onBuy: () -> Unit
) {
    val isDark = LocalMinesafDarkTheme.current
    val gstAmount = plan.gstAmountInr(gstPercent)
    val totalPayable = plan.totalWithGstInr(gstPercent)
    val isHighlighted = plan.id == "plan_3m" || plan.id == "plan_1y"

    MinesafCard(
        borderColor = if (isHighlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else Color.Unspecified,
        borderWidth = if (isHighlighted) 1.1.dp else 0.65.dp,
        contentPadding = 12.dp,
        contentSpacing = 8.dp,
        modifier = Modifier.testTag("subscription_plan_card_${plan.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = plan.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (plan.badge.isNotBlank()) {
                        Surface(
                            color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = plan.badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isHighlighted) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${plan.durationLabel} • 100% Ad-Free",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = DeviceUtils.formatInr(plan.priceInr),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "+ $gstPercent% GST",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        if (plan.tagline.isNotBlank()) {
            Text(
                text = plan.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.65f else 0.78f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Base ${DeviceUtils.formatInr(plan.priceInr)} + GST ($gstPercent%) ${DeviceUtils.formatInr(gstAmount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Total ${DeviceUtils.formatInr(totalPayable)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }

        val ctaLabel = when {
            gatewayKeyMissing -> "Razorpay Setup Pending"
            !checkoutEnabled -> "Checkout Paused by Admin"
            isQueueMode -> "Queue Next Plan • ${DeviceUtils.formatInr(totalPayable)}"
            else -> "Subscribe via Razorpay • ${DeviceUtils.formatInr(totalPayable)}"
        }

        if (isHighlighted) {
            MinesafGradientButton(
                text = ctaLabel,
                enabled = checkoutEnabled && !isProcessing,
                height = 48.dp,
                leadingIcon = if (isQueueMode) Icons.Outlined.Schedule else Icons.Outlined.Bolt,
                onClick = onBuy,
                modifier = Modifier.testTag("buy_plan_button_${plan.id}")
            )
        } else {
            Button(
                onClick = onBuy,
                enabled = checkoutEnabled && !isProcessing,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("buy_plan_button_${plan.id}")
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = if (isQueueMode) Icons.Outlined.Schedule else Icons.Outlined.Verified,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(ctaLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentHistoryBottomSheet(
    records: List<PaymentRecord>,
    lifetimeSpendInr: Long,
    onDeleteItem: (PaymentRecord) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Payment & Subscription History",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${records.size} records • Total Paid: ${DeviceUtils.formatInr(lifetimeSpendInr.toInt())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (records.isNotEmpty()) {
                        TextButton(
                            onClick = onClearAll,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("sheet_clear_payment_history_button")
                        ) {
                            Text("Clear All")
                        }
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_payment_history_sheet_button")
                    ) {
                        Text("Close")
                    }
                }
            }

            if (records.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No subscription payment records yet. Every purchase generates a trackable Subscription ID (MSUB-...) right here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .testTag("full_payment_history_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = records,
                        key = { index, item ->
                            item.id.ifBlank { "${index}_${item.subscriptionId}_${item.paymentId}" }
                        }
                    ) { _, record ->
                        PaymentHistoryRow(
                            record = record,
                            onDeleteClick = { onDeleteItem(record) }
                        )
                    }
                }
            }
        }
    }
}

private fun sanitizePaymentAdminNote(note: String): String {
    val trimmed = note.trim()
    if (trimmed.isBlank()) return ""
    val stripped = trimmed
        .replace(Regex("^Note:\\s*", RegexOption.IGNORE_CASE), "")
        .trim()
    return when (stripped.lowercase()) {
        "", "undefined", "null", "n/a", "none" -> ""
        else -> stripped
    }
}

private fun sanitizePaymentField(value: String): String {
    val trimmed = value.trim()
    return when (trimmed.lowercase()) {
        "", "undefined", "null" -> ""
        else -> trimmed
    }
}

@Composable
private fun PaymentHistoryRow(
    record: PaymentRecord,
    onDeleteClick: (() -> Unit)? = null
) {
    val normalized = record.status.lowercase()
    val isCancelled = record.isCancelledAttempt
    val statusLabel = when {
        normalized == "successful" -> "SUCCESSFUL"
        isCancelled -> "CANCELLED"
        normalized == "failed" -> "FAILED"
        else -> normalized.uppercase()
    }
    val badgeBg = when {
        normalized == "successful" -> MaterialTheme.colorScheme.secondaryContainer
        normalized == "failed" -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = when {
        normalized == "successful" -> MaterialTheme.colorScheme.onSecondaryContainer
        normalized == "failed" -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val cleanSubId = remember(record.subscriptionId) { sanitizePaymentField(record.subscriptionId) }
    val cleanPaymentId = remember(record.paymentId) { sanitizePaymentField(record.paymentId) }
    val cleanNote = remember(record.adminNote) { sanitizePaymentAdminNote(record.adminNote) }
    val ts = record.createdAt?.toDate()?.time ?: 0L
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_history_row_${cleanSubId.ifBlank { record.id }}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${record.planName.ifBlank { record.planId }} • ${DeviceUtils.formatInr(record.amountInr.toInt())}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (onDeleteClick != null) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_payment_record_${cleanSubId.ifBlank { record.id }}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete payment record",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Text(
                text = buildString {
                    if (cleanSubId.isNotBlank()) append("Sub ID: $cleanSubId")
                    if (cleanPaymentId.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(cleanPaymentId)
                    }
                    if (record.queued) {
                        if (isNotEmpty()) append(" • ")
                        append("Queued")
                    }
                }.ifBlank { "Checkout initiated" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = buildString {
                    append("Base ₹${record.baseAmountInr} + GST ₹${record.gstAmountInr}")
                    if (ts > 0L) {
                        append(" • ")
                        append(DeviceUtils.formatTimestamp(ts))
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (cleanNote.isNotBlank()) {
                Text(
                    text = "Note: $cleanNote",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (normalized == "failed") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun PendingReportRow(report: PendingSubscriptionReport) {
    val badgeBg = when (report.status.lowercase()) {
        "approved", "resolved" -> MaterialTheme.colorScheme.secondaryContainer
        "rejected" -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = when (report.status.lowercase()) {
        "approved", "resolved" -> MaterialTheme.colorScheme.onSecondaryContainer
        "rejected" -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${report.planName.ifBlank { report.planId }} • ${DeviceUtils.formatInr(report.amountPaidInr)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = report.status.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "Ref: ${report.paymentReference}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (report.adminNote.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Admin: ${report.adminNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanMetricTile(
    label: String,
    value: String,
    highlight: Boolean,
    supportingText: String? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalMinesafDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (highlight) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.65f else 0.78f)
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!supportingText.isNullOrBlank()) {
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (highlight) {
                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InAppRazorpayCheckoutSheet(
    plan: SubscriptionPlanConfig,
    plansConfig: PlansConfig,
    hasServerOrderBackend: Boolean,
    isQueueMode: Boolean,
    isProcessing: Boolean,
    checkoutStatusLabel: String?,
    onConfirmPay: () -> Unit,
    onDismiss: () -> Unit
) {
    val effectiveGst = plansConfig.effectiveGstPercent
    val gstAmt = plan.gstAmountInr(effectiveGst)
    val totalAmt = plan.totalWithGstInr(effectiveGst)
    val gatewayReady = plansConfig.razorpayEnabled && plansConfig.hasValidRazorpayKey

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "In-App Razorpay Checkout",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = plansConfig.effectiveMode.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = plan.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${plan.durationLabel} • 100% Ad-Free Studio • ${if (isQueueMode) "Auto-Queued after active plan" else "Activates Immediately"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    CheckoutPriceRow("Base Plan Price", DeviceUtils.formatInr(plan.priceInr))
                    CheckoutPriceRow(
                        if (effectiveGst > 0) "GST ($effectiveGst%)" else "GST",
                        DeviceUtils.formatInr(gstAmt)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Payable",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = DeviceUtils.formatInr(totalAmt),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "UPI • Cards • Netbanking • Wallets (100% Inside App)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = if (plansConfig.hasValidRazorpayKey) {
                            buildString {
                                append("Gateway Key: ${plansConfig.maskedRazorpayKeyId} • ")
                                append(
                                    if (hasServerOrderBackend) {
                                        "Server Order ID + HMAC Verification Active"
                                    } else {
                                        "Direct In-App SDK (${plansConfig.effectiveMode.uppercase()} Mode)"
                                    }
                                )
                            }
                        } else {
                            "Razorpay API Key ID is not connected in Admin Panel yet."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            MinesafGradientButton(
                text = checkoutStatusLabel ?: if (isProcessing) "Opening Razorpay..." else "Pay ${DeviceUtils.formatInr(totalAmt)} Securely",
                enabled = gatewayReady && !isProcessing,
                height = 50.dp,
                leadingIcon = Icons.Outlined.Verified,
                onClick = onConfirmPay,
                modifier = Modifier.testTag("confirm_in_app_razorpay_pay")
            )

            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Cancel")
            }
        }
    }
}

@Composable
private fun CheckoutPriceRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PaymentCheckoutReceiptDialog(
    receipt: PaymentCheckoutReceipt,
    onRetry: () -> Unit,
    onReportIssue: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (receipt.success) Icons.Outlined.Verified else Icons.Outlined.ReportProblem,
                contentDescription = null,
                tint = if (receipt.success) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Text(
                text = when {
                    receipt.success && receipt.queued -> "Plan Queued Successfully"
                    receipt.success -> "Subscription Activated!"
                    receipt.cancelled -> "Payment Cancelled"
                    else -> "Payment Not Completed"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = receipt.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CheckoutPriceRow("Plan", receipt.planName)
                        if (receipt.subscriptionId.isNotBlank()) {
                            CheckoutPriceRow("Subscription ID", receipt.subscriptionId)
                        }
                        if (receipt.paymentId.isNotBlank()) {
                            CheckoutPriceRow("Razorpay ID", receipt.paymentId)
                        }
                        CheckoutPriceRow("Base + GST", "${DeviceUtils.formatInr(receipt.baseAmountInr)} + ${DeviceUtils.formatInr(receipt.gstAmountInr)}")
                        CheckoutPriceRow("Total", DeviceUtils.formatInr(receipt.totalAmountInr))
                    }
                }
            }
        },
        confirmButton = {
            if (receipt.success) {
                Button(onClick = onDismiss) {
                    Text("Done")
                }
            } else {
                Button(onClick = onRetry) {
                    Text("Retry Payment")
                }
            }
        },
        dismissButton = {
            if (!receipt.success) {
                TextButton(onClick = onReportIssue) {
                    Text("Report Pending")
                }
            }
        }
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
