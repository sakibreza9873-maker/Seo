package com.example.ui.referral

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DeviceUtils
import com.example.data.model.ReferralReward
import com.example.data.model.VOUCHER_BRANDS
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafGradientButton
import com.example.ui.components.MinesafKpiItem
import com.example.ui.components.MinesafKpiStrip
import com.example.ui.components.MinesafSectionHeader
import com.example.ui.components.MinesafStudioTopBar
import com.example.ui.components.MinesafTabSpec
import com.example.ui.components.MinesafUnderlineTabBar
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.viewmodel.MinesafMainViewModel

private enum class WithdrawMethod(val key: String, val label: String) {
    VOUCHER("voucher", "Gift Voucher"),
    UPI("upi", "UPI"),
    BANK("bank", "Bank")
}

private enum class ReferralSectionTab(val key: String, val label: String) {
    INVITE("invite", "Invite & Tiers"),
    WITHDRAW("withdraw", "Withdraw"),
    HISTORY("history", "History")
}

private enum class ReferralHistorySubTab(val label: String) {
    REWARDS("Rewards"),
    WITHDRAWALS("Withdrawals")
}

@Composable
fun ReferralScreen(
    viewModel: MinesafMainViewModel
) {
    ReferralHubContent(viewModel = viewModel, showTopBar = true)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReferralHubContent(
    viewModel: MinesafMainViewModel,
    showTopBar: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val config by viewModel.referralConfig.collectAsStateWithLifecycle()
    val rewards by viewModel.referralRewards.collectAsStateWithLifecycle()
    val withdrawals by viewModel.withdrawalRequests.collectAsStateWithLifecycle()
    val summary by viewModel.referralWalletSummary.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessingCommerce.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(ReferralSectionTab.INVITE) }
    var historySubTab by remember { mutableStateOf(ReferralHistorySubTab.REWARDS) }
    var manualCodeInput by remember { mutableStateOf("") }
    var withdrawMethod by remember { mutableStateOf(WithdrawMethod.VOUCHER) }
    var selectedBrand by remember { mutableStateOf(VOUCHER_BRANDS.first()) }
    var amountInput by remember { mutableStateOf("") }
    var upiIdInput by remember { mutableStateOf("") }
    var accountHolderInput by remember { mutableStateOf("") }
    var bankAccountInput by remember { mutableStateOf("") }
    var ifscInput by remember { mutableStateOf("") }
    var showAllRewards by remember { mutableStateOf(false) }
    var showAllWithdrawals by remember { mutableStateOf(false) }

    val isSectionBlocked = !config.globalEnabled || profile?.referralBlocked == true
    val myCode = profile?.referralCode?.ifBlank { "Pending" } ?: "Pending"
    val myShareLink = config.buildShareLink(myCode)
    val upiBankUnlocked = summary.availableToWithdrawInr >= config.minBankUpiInr
    val totalHistoryCount = rewards.size + withdrawals.size
    val isWithdrawOpenToday = config.isWithdrawalOpenToday()
    val commissionPct = config.effectiveCommissionPercent
    val example100Commission = config.calculateCommissionInr(100, 100)

    val glassInputColors = minesafGlassTextFieldColors()

    Column(modifier = modifier.fillMaxSize()) {
        if (showTopBar) {
            MinesafStudioTopBar(
                title = "Refer & Earn",
                subtitle = "Earn $commissionPct% recurring commission on every subscription (e.g. ${DeviceUtils.formatInr(example100Commission)} on ₹100) • Instant wallet credit",
                actions = {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${DeviceUtils.formatInr(summary.availableToWithdrawInr)} Ready",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            )
        }

        if (isSectionBlocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                MinesafCard(
                    borderColor = MaterialTheme.colorScheme.error,
                    borderWidth = 1.5.dp,
                    modifier = Modifier.testTag("referral_blocked_card")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Block,
                            contentDescription = "Referral Disabled",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Referral Section Unavailable",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (!config.globalEnabled) {
                                "The Referral Program is currently paused by the Minesaf Admin. Please check back later."
                            } else {
                                "Referral access for your account has been restricted by Admin. Contact support via the Help section for details."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            return
        }

        // Fixed Non-Scrolling Hero: Referral Code Strip + Inline Wallet KPI Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MinesafCard(
                contentPadding = 12.dp,
                contentSpacing = 8.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "YOUR REFERRAL CODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = myCode,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("my_referral_code_text")
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "Referral Code", myCode)
                                viewModel.showToast("Referral code '$myCode' copied!")
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("copy_referral_code_button")
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "SKRIPZO Referral Link", myShareLink)
                                viewModel.showToast("Referral download link copied!")
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("copy_referral_link_button")
                        ) {
                            Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Link", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = {
                                val shareMsg = "Try SKRIPZO (A minesaf.in Studio) for VoxIQ media extraction, RankIQ & Video SEO! Download: $myShareLink and use my referral code: $myCode"
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareMsg)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "Share SKRIPZO Referral"))
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("share_referral_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            MinesafKpiStrip(
                items = listOf(
                    MinesafKpiItem(
                        label = "In Progress",
                        value = "${summary.inProgressCount}",
                        caption = "${summary.totalReferrals} total referrals"
                    ),
                    MinesafKpiItem(
                        label = "Available",
                        value = DeviceUtils.formatInr(summary.availableToWithdrawInr),
                        caption = if (summary.creditedRewardsCount > 0) "${summary.creditedRewardsCount} payments ($commissionPct%)" else "Ready to withdraw",
                        highlight = summary.availableToWithdrawInr > 0
                    ),
                    MinesafKpiItem(
                        label = "Withdrawn",
                        value = DeviceUtils.formatInr(summary.reservedOrPaidInr),
                        caption = if (summary.totalReferrals > 0) "${summary.totalReferrals} joined" else "Payout total"
                    )
                )
            )
        }

        // Crisp Google / YouTube Underline Tabs
        MinesafUnderlineTabBar(
            tabs = ReferralSectionTab.entries.map { tab ->
                val labelText = if (tab == ReferralSectionTab.HISTORY && totalHistoryCount > 0) {
                    "${tab.label} ($totalHistoryCount)"
                } else {
                    tab.label
                }
                MinesafTabSpec(
                    key = tab.key,
                    label = labelText,
                    testTag = "referral_tab_${tab.name.lowercase()}"
                )
            },
            selectedKey = activeTab.key,
            onSelect = { key ->
                activeTab = ReferralSectionTab.entries.first { it.key == key }
            }
        )

        // Focused Viewport Content Area (No Outer Page Scrolling)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            when (activeTab) {
                ReferralSectionTab.INVITE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Percentage Commission Card
                        MinesafCard(contentPadding = 12.dp, contentSpacing = 10.dp) {
                            MinesafSectionHeader(
                                title = "$commissionPct% Recurring Subscription Commission",
                                subtitle = "Credited immediately to your wallet on every paid subscription purchase (adjusted if refunded)",
                                icon = Icons.Outlined.Schedule
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BonusTierChip("Commission Rate", "$commissionPct% of Paid", Modifier.weight(1f))
                                BonusTierChip("Example ₹100 Sub", "+${DeviceUtils.formatInr(example100Commission)}", Modifier.weight(1f))
                                BonusTierChip("Example ₹500 Sub", "+${DeviceUtils.formatInr(config.calculateCommissionInr(500, 500))}", Modifier.weight(1f))
                            }
                        }

                        // Friend Referral Code Card (silently auto-hidden after 7 days if unused)
                        val linkedCode = profile?.referredByCode.orEmpty()
                        val linkedName = profile?.referredByName.orEmpty()
                        val hasPurchasedSub = (profile?.successfulPaymentsCount ?: 0L) > 0L || profile?.hasActivePaidPlan() == true
                        val canShowManualReferralInput = viewModel.isWithinSevenDaysOfAccountCreation(profile)
                        if (linkedCode.isNotBlank()) {
                            MinesafCard(contentPadding = 12.dp, contentSpacing = 8.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = "Referral Code Locked",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Referral Code Applied & Locked",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Surface(
                                                color = if (hasPurchasedSub) {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.tertiaryContainer
                                                },
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = if (hasPurchasedSub) "ACTIVE • LINKED" else "LINKED",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (hasPurchasedSub) {
                                                        MaterialTheme.colorScheme.onSecondaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onTertiaryContainer
                                                    },
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Applied Code: $linkedCode • Owned by ${linkedName.ifBlank { "Creator" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Text(
                                            text = if (hasPurchasedSub) {
                                                "Status: Active Recurring Link • Every subscription you purchase immediately credits $commissionPct% of your final paid amount to ${linkedName.ifBlank { "your referrer" }}'s wallet."
                                            } else {
                                                "Status: In Progress • Immediately credits $commissionPct% of the final paid amount to ${linkedName.ifBlank { "your referrer" }}'s wallet every time you buy a subscription. Only 1 referral code is allowed per account (locked permanently)."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else if (canShowManualReferralInput) {
                            MinesafCard(contentPadding = 12.dp, contentSpacing = 8.dp) {
                                Text(
                                    text = "Have a Friend's Referral Code?",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Apply 1 referral code once — it marks your link In Progress, locks permanently, blocks reverse referrals, and credits $commissionPct% commission to your referrer on every subscription purchase.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = manualCodeInput,
                                        onValueChange = { manualCodeInput = it.trim().lowercase().take(12) },
                                        placeholder = { Text("Enter friend's code") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = glassInputColors,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("manual_referral_code_input")
                                    )
                                    Button(
                                        onClick = {
                                            val entered = manualCodeInput.trim().lowercase()
                                            if (entered.equals(myCode, ignoreCase = true)) {
                                                manualCodeInput = ""
                                                viewModel.showToast("Please enter a friend's code — you cannot apply your own referral code.")
                                            } else {
                                                viewModel.claimReferralCodeManually(entered) {
                                                    manualCodeInput = ""
                                                }
                                            }
                                        },
                                        enabled = !isProcessing && manualCodeInput.length >= 4,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .height(52.dp)
                                            .testTag("apply_referral_code_button")
                                    ) {
                                        Text("Apply", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Live Referral Activity & Recurring Subscription Rewards Card
                        if (rewards.isNotEmpty()) {
                            MinesafCard(contentPadding = 12.dp, contentSpacing = 8.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Your Referrals & Recurring Commissions (${rewards.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (rewards.size > 3) {
                                        TextButton(
                                            onClick = {
                                                activeTab = ReferralSectionTab.HISTORY
                                                historySubTab = ReferralHistorySubTab.REWARDS
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                        ) {
                                            Text("View All", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                rewards.take(3).forEachIndexed { idx, reward ->
                                    ReferralRewardRow(reward)
                                    if (idx < minOf(2, rewards.lastIndex)) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                    }
                                }
                            }
                        }
                    }
                }

                ReferralSectionTab.WITHDRAW -> {
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        MinesafSectionHeader(
                            title = "Withdraw Wallet Earnings",
                            subtitle = "Gift Vouchers ${DeviceUtils.formatInr(config.minVoucherInr)}+ • UPI & Bank ${DeviceUtils.formatInr(config.minBankUpiInr)}–${DeviceUtils.formatInr(config.maxBankUpiInr)}",
                            icon = Icons.Outlined.Payments
                        )

                        // Monthly Withdrawal Window Status Banner (IST)
                        Surface(
                            color = if (isWithdrawOpenToday) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isWithdrawOpenToday) MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("withdrawal_window_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isWithdrawOpenToday) Icons.Outlined.CheckCircle else Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = if (isWithdrawOpenToday) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isWithdrawOpenToday) {
                                            "Withdrawal Window Open (${config.withdrawalWindowLabel()} IST)"
                                        } else {
                                            "Withdrawals Locked (${config.lockedWindowBeforeStartLabel()} IST)"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isWithdrawOpenToday) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        }
                                    )
                                    Text(
                                        text = if (isWithdrawOpenToday) {
                                            "Requests deduct immediately from your wallet and show live step-by-step approval progress in History."
                                        } else {
                                            "Monthly payout window opens ${config.withdrawalWindowLabel()} (IST). Commissions continue crediting immediately on every subscription."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isWithdrawOpenToday) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WithdrawMethod.entries.forEach { method ->
                                val selected = withdrawMethod == method
                                val weight = if (method == WithdrawMethod.VOUCHER) 1.35f else 0.85f
                                FilterChip(
                                    selected = selected,
                                    onClick = { withdrawMethod = method },
                                    label = {
                                        Text(
                                            text = method.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier
                                        .weight(weight)
                                        .testTag("withdraw_method_${method.key}")
                                )
                            }
                        }

                        when (withdrawMethod) {
                            WithdrawMethod.VOUCHER -> {
                                Text(
                                    text = "Select Gift Card Brand (Min ${DeviceUtils.formatInr(config.minVoucherInr)})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    VOUCHER_BRANDS.forEach { brand ->
                                        FilterChip(
                                            selected = selectedBrand == brand,
                                            onClick = { selectedBrand = brand },
                                            label = { Text(brand) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            ),
                                            modifier = Modifier.testTag("voucher_brand_${brand.lowercase()}")
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = amountInput,
                                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 6) amountInput = it },
                                    label = { Text("Voucher Amount (${DeviceUtils.formatInr(config.minVoucherInr)}+)") },
                                    placeholder = { Text("e.g., ${config.minVoucherInr}") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = glassInputColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("withdraw_amount_input")
                                )
                                MinesafGradientButton(
                                    text = if (isWithdrawOpenToday) {
                                        "Request $selectedBrand Gift Voucher"
                                    } else {
                                        "Opens ${config.withdrawalWindowLabel()}"
                                    },
                                    enabled = !isProcessing && isWithdrawOpenToday && summary.availableToWithdrawInr >= config.minVoucherInr,
                                    height = 48.dp,
                                    onClick = {
                                        val amt = amountInput.toIntOrNull() ?: 0
                                        viewModel.submitWithdrawalRequest(
                                            type = "voucher",
                                            amountInr = amt,
                                            voucherBrand = selectedBrand
                                        ) {
                                            amountInput = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("submit_withdraw_voucher_button")
                                )
                            }

                            WithdrawMethod.UPI -> {
                                if (!upiBankUnlocked) {
                                    LockedThresholdBanner(
                                        currentInr = summary.availableToWithdrawInr,
                                        targetInr = config.minBankUpiInr,
                                        minVoucherInr = config.minVoucherInr,
                                        methodName = "UPI Transfer"
                                    )
                                } else {
                                    OutlinedTextField(
                                        value = upiIdInput,
                                        onValueChange = { upiIdInput = it.trim() },
                                        label = { Text("UPI ID") },
                                        placeholder = { Text("yourname@upi / yourname@okicici") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = glassInputColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("withdraw_upi_input")
                                    )
                                    OutlinedTextField(
                                        value = amountInput,
                                        onValueChange = { if (it.all(Char::isDigit) && it.length <= 6) amountInput = it },
                                        label = { Text("Amount (${DeviceUtils.formatInr(config.minBankUpiInr)} – ${DeviceUtils.formatInr(config.maxBankUpiInr)})") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = glassInputColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("withdraw_amount_input")
                                    )
                                    MinesafGradientButton(
                                        text = if (isWithdrawOpenToday) "Request UPI Payout" else "Opens ${config.withdrawalWindowLabel()}",
                                        enabled = !isProcessing && isWithdrawOpenToday,
                                        height = 48.dp,
                                        onClick = {
                                            val amt = amountInput.toIntOrNull() ?: 0
                                            viewModel.submitWithdrawalRequest(
                                                type = "upi",
                                                amountInr = amt,
                                                upiId = upiIdInput
                                            ) {
                                                amountInput = ""
                                                upiIdInput = ""
                                            }
                                        },
                                        modifier = Modifier.testTag("submit_withdraw_upi_button")
                                    )
                                }
                            }

                            WithdrawMethod.BANK -> {
                                if (!upiBankUnlocked) {
                                    LockedThresholdBanner(
                                        currentInr = summary.availableToWithdrawInr,
                                        targetInr = config.minBankUpiInr,
                                        minVoucherInr = config.minVoucherInr,
                                        methodName = "Bank Transfer"
                                    )
                                } else {
                                    OutlinedTextField(
                                        value = accountHolderInput,
                                        onValueChange = { accountHolderInput = it },
                                        label = { Text("Account Holder Name") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = glassInputColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("withdraw_holder_input")
                                    )
                                    OutlinedTextField(
                                        value = bankAccountInput,
                                        onValueChange = { if (it.all(Char::isDigit) && it.length <= 18) bankAccountInput = it },
                                        label = { Text("Bank Account Number") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = glassInputColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("withdraw_bank_account_input")
                                    )
                                    OutlinedTextField(
                                        value = ifscInput,
                                        onValueChange = { ifscInput = it.trim().uppercase().take(11) },
                                        label = { Text("IFSC Code (11 characters)") },
                                        placeholder = { Text("SBIN0001234") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = glassInputColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("withdraw_ifsc_input")
                                    )
                                    OutlinedTextField(
                                        value = amountInput,
                                        onValueChange = { if (it.all(Char::isDigit) && it.length <= 6) amountInput = it },
                                        label = { Text("Amount (${DeviceUtils.formatInr(config.minBankUpiInr)} – ${DeviceUtils.formatInr(config.maxBankUpiInr)})") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = glassInputColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("withdraw_amount_input")
                                    )
                                    MinesafGradientButton(
                                        text = if (isWithdrawOpenToday) "Request Bank Transfer" else "Opens ${config.withdrawalWindowLabel()}",
                                        enabled = !isProcessing && isWithdrawOpenToday,
                                        height = 48.dp,
                                        leadingIcon = Icons.Outlined.AccountBalance,
                                        onClick = {
                                            val amt = amountInput.toIntOrNull() ?: 0
                                            viewModel.submitWithdrawalRequest(
                                                type = "bank",
                                                amountInr = amt,
                                                bankAccountNumber = bankAccountInput,
                                                ifscCode = ifscInput,
                                                accountHolderName = accountHolderInput
                                            ) {
                                                amountInput = ""
                                                bankAccountInput = ""
                                                ifscInput = ""
                                                accountHolderInput = ""
                                            }
                                        },
                                        modifier = Modifier.testTag("submit_withdraw_bank_button")
                                    )
                                }
                            }
                        }
                    }
                }

                ReferralSectionTab.HISTORY -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Clean 2-pill inline toggle so Rewards & Withdrawals never stack vertically
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ReferralHistorySubTab.entries.forEach { sub ->
                                val selected = historySubTab == sub
                                val count = if (sub == ReferralHistorySubTab.REWARDS) rewards.size else withdrawals.size
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { historySubTab = sub }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${sub.label} ($count)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        MinesafCard(
                            contentPadding = 12.dp,
                            contentSpacing = 8.dp,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            if (historySubTab == ReferralHistorySubTab.REWARDS) {
                                val displayedRewards = if (showAllRewards) rewards else rewards.take(5)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Referral Commissions & Links (${rewards.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (rewards.size > 5) {
                                        TextButton(
                                            onClick = { showAllRewards = !showAllRewards },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.testTag("toggle_all_rewards_button")
                                        ) {
                                            Text(
                                                text = if (showAllRewards) "Show Fewer" else "View All (${rewards.size})",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }
                                if (rewards.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "No referral rewards yet. Share your code '$myCode' to earn $commissionPct% recurring commission on every subscription!",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        itemsIndexed(displayedRewards) { idx, reward ->
                                            ReferralRewardRow(reward)
                                            if (idx < displayedRewards.lastIndex) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                            }
                                        }
                                    }
                                }
                            } else {
                                val displayedWithdrawals = if (showAllWithdrawals) withdrawals else withdrawals.take(5)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Withdrawal Requests (${withdrawals.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (withdrawals.size > 5) {
                                        TextButton(
                                            onClick = { showAllWithdrawals = !showAllWithdrawals },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.testTag("toggle_all_withdrawals_button")
                                        ) {
                                            Text(
                                                text = if (showAllWithdrawals) "Show Fewer" else "View All (${withdrawals.size})",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }
                                if (withdrawals.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Your Gift Voucher, UPI, and Bank withdrawal requests will appear here with live step-by-step approval progress, Voucher Codes, and UTR numbers.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        itemsIndexed(displayedWithdrawals) { idx, req ->
                                            WithdrawalHistoryRow(
                                                request = req,
                                                onCopyCode = { label, value ->
                                                    copyToClipboard(context, label, value)
                                                    viewModel.showToast("$label copied!")
                                                }
                                            )
                                            if (idx < displayedWithdrawals.lastIndex) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockedThresholdBanner(
    currentInr: Int,
    targetInr: Int,
    minVoucherInr: Int,
    methodName: String
) {
    val progress = (currentInr.toFloat() / targetInr.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "$methodName unlocks at ${DeviceUtils.formatInr(targetInr)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Text(
                text = "Available Balance: ${DeviceUtils.formatInr(currentInr)} / ${DeviceUtils.formatInr(targetInr)} (Need ${DeviceUtils.formatInr((targetInr - currentInr).coerceAtLeast(0))} more). Gift Vouchers start at ${DeviceUtils.formatInr(minVoucherInr)}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReferralRewardRow(reward: ReferralReward) {
    val statusLower = reward.status.lowercase()
    val isInProgress = statusLower == "in_progress"
    val isCancelled = statusLower == "cancelled" || statusLower == "refunded"
    val unlocked = !isInProgress && !isCancelled && reward.isUnlockedNow()
    val daysLeft = reward.daysRemainingToUnlock()
    val usedCode = reward.referrerCode.ifBlank { "Referral Code" }
    val createdMs = reward.createdAt?.toDate()?.time ?: reward.unlocksAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
    val dateStr = DeviceUtils.formatDateShort(createdMs)
    val paidDetail = if (reward.paidAmountInr > 0L) {
        "Paid ${DeviceUtils.formatInr(reward.paidAmountInr)} (${reward.commissionPercent}% commission) • "
    } else if (reward.commissionPercent > 0 && !isInProgress) {
        "${reward.commissionPercent}% commission • "
    } else {
        ""
    }

    val titleText = if (isInProgress) {
        "${reward.refereeName.ifBlank { "Creator" }} • Applied code: $usedCode"
    } else {
        "${reward.refereeName.ifBlank { "Creator" }} • ${reward.planName.ifBlank { "Subscription" }}"
    }

    val subtitleText = when {
        isCancelled -> "${paidDetail}Reversed / Refunded (Subscription payment refunded or cancelled • $dateStr)"
        isInProgress -> "Status: In Progress (Code locked $dateStr • Credits ${reward.commissionPercent}% commission on every subscription)"
        unlocked -> {
            val paySuffix = if (reward.paymentId.isNotBlank()) " • Ref: ${reward.paymentId.takeLast(8)}" else ""
            "${paidDetail}Credited immediately to wallet • Code: $usedCode ($dateStr$paySuffix)"
        }
        else -> "${paidDetail}Hold • Unlocks in ${daysLeft}d (${DeviceUtils.formatDateShort(reward.unlocksAtMillis)}) • Code: $usedCode"
    }

    val badgeBg = when {
        isCancelled -> MaterialTheme.colorScheme.errorContainer
        isInProgress -> MaterialTheme.colorScheme.tertiaryContainer
        unlocked -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = when {
        isCancelled -> MaterialTheme.colorScheme.onErrorContainer
        isInProgress -> MaterialTheme.colorScheme.onTertiaryContainer
        unlocked -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val badgeText = when {
        isCancelled -> "REVERSED • -${DeviceUtils.formatInr(reward.bonusInr)}"
        isInProgress -> "IN PROGRESS • ${reward.commissionPercent}%"
        unlocked -> "PAID • +${DeviceUtils.formatInr(reward.bonusInr)}"
        else -> "HOLD • +${DeviceUtils.formatInr(reward.bonusInr)}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    isCancelled -> MaterialTheme.colorScheme.error
                    unlocked -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            color = badgeBg,
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = badgeFg,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun WithdrawalHistoryRow(
    request: WithdrawalRequest,
    onCopyCode: (label: String, value: String) -> Unit
) {
    val statusLower = request.status.lowercase()
    val badgeBg = when (statusLower) {
        "successful" -> MaterialTheme.colorScheme.secondaryContainer
        "rejected" -> MaterialTheme.colorScheme.errorContainer
        "processing" -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = when (statusLower) {
        "successful" -> MaterialTheme.colorScheme.onSecondaryContainer
        "rejected" -> MaterialTheme.colorScheme.onErrorContainer
        "processing" -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val badgeLabel = when (statusLower) {
        "successful" -> "COMPLETED / PAID"
        "processing" -> "ACCEPTED / PROCESSING"
        "rejected" -> "REJECTED & REFUNDED"
        else -> "PENDING REVIEW"
    }
    val progressLabel = when (statusLower) {
        "successful" -> "[✓] Requested  →  [✓] Accepted  →  [✓] Payment Successful"
        "processing" -> "[✓] Requested  →  [✓] Accepted by Admin  →  [•] Payout in Progress"
        "rejected" -> "[✓] Requested  →  [✕] Rejected (Amount refunded back to your wallet)"
        else -> "[✓] Requested (Deducted)  →  [•] Awaiting Admin Acceptance  →  [ ] Payout"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val formattedAmt = DeviceUtils.formatInr(request.amountInr)
                val title = when (request.type.lowercase()) {
                    "voucher" -> "${request.voucherBrand.ifBlank { "Gift" }} Voucher • $formattedAmt"
                    "upi" -> "UPI Payout (${request.upiId}) • $formattedAmt"
                    else -> "Bank (${request.ifscCode}) • $formattedAmt"
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val ts = request.createdAt?.toDate()?.time ?: 0L
                if (ts > 0L) {
                    Text(
                        text = DeviceUtils.formatTimestamp(ts),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Text(
            text = progressLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = when (statusLower) {
                "successful" -> MaterialTheme.colorScheme.secondary
                "rejected" -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
        )

        if (request.voucherCode.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gift Voucher Code", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(
                            text = request.voucherCode,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(onClick = { onCopyCode("Voucher Code", request.voucherCode) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Voucher Code", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (request.utrNumber.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("UTR Reference Number", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(
                            text = request.utrNumber,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(onClick = { onCopyCode("UTR Number", request.utrNumber) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy UTR Number", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (request.adminNote.isNotBlank()) {
            Text(
                text = "Admin Note: ${request.adminNote}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BonusTierChip(planLabel: String, bonusLabel: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = bonusLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            Text(
                text = planLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
