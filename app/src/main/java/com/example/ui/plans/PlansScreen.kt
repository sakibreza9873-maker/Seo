package com.example.ui.plans

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AdPlacement
import com.example.core.DeviceUtils
import com.example.data.model.PendingSubscriptionReport
import com.example.data.model.SubscriptionPlanConfig
import com.example.ui.components.MinesafBannerAd
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafGradientButton
import com.example.ui.components.MinesafSectionHeader
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafSpecularTopHighlight
import com.example.ui.theme.minesafSubtleHeaderGradient
import com.example.viewmodel.MinesafMainViewModel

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
    val isProcessing by viewModel.isProcessingCommerce.collectAsStateWithLifecycle()
    val adsConfig by viewModel.adsConfig.collectAsStateWithLifecycle()
    val isAdFree by viewModel.isAdFreeUser.collectAsStateWithLifecycle()
    val isDark = LocalMinesafDarkTheme.current

    val hasActivePaid = isAdFree
    val enabledPlans = plansConfig.plans.filter { it.enabled }

    Column(modifier = Modifier.fillMaxSize()) {
        // Edge-to-Edge Luminous Glass Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(minesafSubtleHeaderGradient(isDark))
                .statusBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Plans & Subscriptions",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (plansConfig.useRedirectCheckout) {
                                "100% Ad-Free Plans (+ ${plansConfig.gstPercent}% GST) • Hosted Razorpay Checkout"
                            } else {
                                "100% Ad-Free Plans (+ ${plansConfig.gstPercent}% GST) • Razorpay Checkout & Smart Queueing"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = if (hasActivePaid) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = profile?.planName?.ifBlank { "Free Plan" } ?: "Free Plan",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (hasActivePaid) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.75.dp)
                        .background(minesafSpecularTopHighlight(isDark))
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Active Plan & Upcoming Queued Plans Card
            item {
                val expiresMs = profile?.planExpiresAt?.toDate()?.time ?: 0L
                val queued = profile?.queuedPlans.orEmpty()

                MinesafCard(showTopAccentStrip = true) {
                    MinesafSectionHeader(
                        title = "Current Membership",
                        subtitle = if (hasActivePaid) {
                            "100% Ad-Free active until ${DeviceUtils.formatDateShort(expiresMs)} (${profile?.activePlanDaysRemaining() ?: 0}d left)"
                        } else {
                            "Free Ad-Supported Tier • Upgrade to remove all ads completely"
                        },
                        icon = Icons.Outlined.WorkspacePremium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlanMetricTile(
                            label = "Active Plan",
                            value = profile?.planName?.ifBlank { "Free Plan" } ?: "Free Plan",
                            highlight = hasActivePaid,
                            modifier = Modifier.weight(1f)
                        )
                        PlanMetricTile(
                            label = "Experience",
                            value = if (hasActivePaid) "100% Ad-Free" else "Ad-Supported",
                            highlight = hasActivePaid,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (hasActivePaid) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Smart Queueing Active: Buying any new plan below queues it automatically and activates it the moment your current plan ends.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    if (queued.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        Text(
                            text = "Upcoming Queued Plans (${queued.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        queued.forEachIndexed { index, q ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.65f else 0.78f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("queued_plan_row_$index")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "#${index + 1} • ${q.planName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${q.durationDays} days • 100% Ad-Free Unlimited SEO • Auto-starts next",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "QUEUED",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Live Admin-Configurable Subscription Plans (+ GST)
            item {
                Text(
                    text = if (hasActivePaid) "Queue Your Next Plan (+ ${plansConfig.gstPercent}% GST)" else "Choose Your Plan (+ ${plansConfig.gstPercent}% GST)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (enabledPlans.isEmpty()) {
                item {
                    MinesafCard {
                        Text(
                            text = "No paid plans are currently active. Check back soon or contact Admin support.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(enabledPlans, key = { it.id }) { plan ->
                    SubscriptionPlanCard(
                        plan = plan,
                        gstPercent = plansConfig.gstPercent,
                        isQueueMode = hasActivePaid,
                        isProcessing = isProcessing,
                        onBuy = { viewModel.launchPlanCheckout(activity, plan) }
                    )
                }
            }

            // 3. Pending / Unactivated Subscription Report Card
            item {
                MinesafCard {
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
                            .height(48.dp)
                            .testTag("report_pending_subscription_button")
                    ) {
                        Icon(Icons.Outlined.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Report Pending Subscription", style = MaterialTheme.typography.labelLarge)
                    }

                    if (pendingReports.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        Text(
                            text = "Your Submitted Reports (${pendingReports.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        pendingReports.take(5).forEach { report ->
                            PendingReportRow(report = report)
                        }
                    }
                }
            }

            // Clean Banner Ad #2 (automatically hidden for paid Ad-Free subscribers)
            item {
                MinesafBannerAd(
                    placement = AdPlacement.PLANS_FOOTER_BANNER,
                    adsConfig = adsConfig,
                    isAdFree = isAdFree
                )
            }

            item { Spacer(Modifier.navigationBarsPadding().height(8.dp)) }
        }
    }
}

@Composable
private fun SubscriptionPlanCard(
    plan: SubscriptionPlanConfig,
    gstPercent: Int,
    isQueueMode: Boolean,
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
                    style = MaterialTheme.typography.headlineSmall,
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
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.65f else 0.78f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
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

        val ctaLabel = if (isQueueMode) {
            "Queue Next Plan • ${DeviceUtils.formatInr(totalPayable)}"
        } else {
            "Subscribe via Razorpay • ${DeviceUtils.formatInr(totalPayable)}"
        }

        if (isHighlighted) {
            MinesafGradientButton(
                text = ctaLabel,
                enabled = !isProcessing,
                height = 48.dp,
                leadingIcon = if (isQueueMode) Icons.Outlined.Schedule else Icons.Outlined.Bolt,
                onClick = onBuy,
                modifier = Modifier.testTag("buy_plan_button_${plan.id}")
            )
        } else {
            Button(
                onClick = onBuy,
                enabled = !isProcessing,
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
