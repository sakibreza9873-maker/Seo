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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReferralScreen(
    viewModel: MinesafMainViewModel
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
    val myCode = profile?.referralCode?.ifBlank { "msr0000" } ?: "msr0000"
    val myShareLink = config.buildShareLink(myCode)
    val upiBankUnlocked = summary.availableToWithdrawInr >= config.minBankUpiInr
    val totalHistoryCount = rewards.size + withdrawals.size

    val glassInputColors = minesafGlassTextFieldColors()

    Column(modifier = Modifier.fillMaxSize()) {
        // Slim Google / YouTube Studio Top Bar
        MinesafStudioTopBar(
            title = "Refer & Earn",
            subtitle = "Earn up to ${DeviceUtils.formatInr(config.bonus1YearInr)}/creator • ${config.holdDays}d unlock",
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
                                copyToClipboard(context, "Minesaf Referral Link", myShareLink)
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
                                val shareMsg = "Try Minesaf AI for instant YouTube & Reels SEO! Download: $myShareLink and use my referral code: $myCode"
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareMsg)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Minesaf Referral"))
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
                        label = "Pending (${config.holdDays}d)",
                        value = DeviceUtils.formatInr(summary.pendingHoldInr),
                        caption = "${summary.totalReferrals} referrals"
                    ),
                    MinesafKpiItem(
                        label = "Available",
                        value = DeviceUtils.formatInr(summary.availableToWithdrawInr),
                        caption = "Ready to claim",
                        highlight = summary.availableToWithdrawInr > 0
                    ),
                    MinesafKpiItem(
                        label = "Withdrawn",
                        value = DeviceUtils.formatInr(summary.reservedOrPaidInr),
                        caption = "Total paid"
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
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Bonus Tiers Card
                        MinesafCard(contentPadding = 12.dp, contentSpacing = 10.dp) {
                            MinesafSectionHeader(
                                title = "Referral Bonus Tiers",
                                subtitle = "Earned per qualifying plan purchase • Unlocks after ${config.holdDays} days",
                                icon = Icons.Outlined.Schedule
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BonusTierChip("1-Month Plan", DeviceUtils.formatInr(config.bonus1MonthInr), Modifier.weight(1f))
                                BonusTierChip("3-Month Plan", DeviceUtils.formatInr(config.bonus3MonthInr), Modifier.weight(1f))
                                BonusTierChip("1-Year Plan", DeviceUtils.formatInr(config.bonus1YearInr), Modifier.weight(1f))
                            }
                        }

                        // Friend Referral Code Card
                        val linkedCode = profile?.referredByCode.orEmpty()
                        val linkedName = profile?.referredByName.orEmpty()
                        MinesafCard(contentPadding = 12.dp, contentSpacing = 8.dp) {
                            if (linkedCode.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Linked",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Referral Code Linked & Locked",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Invited by: ${linkedName.ifBlank { "Creator" }} ($linkedCode)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Text(
                                            text = "Status: In Progress • Unlocks ₹${config.effectiveFirstSubRewardInr} immediately upon your first subscription",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "Have a Friend's Referral Code?",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Enter a friend's referral code once. It locks permanently.",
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
                            title = "Withdraw Unlocked Earnings",
                            subtitle = "Gift ${DeviceUtils.formatInr(config.minVoucherInr)}+ • UPI/Bank ${DeviceUtils.formatInr(config.minBankUpiInr)}–${DeviceUtils.formatInr(config.maxBankUpiInr)}",
                            icon = Icons.Outlined.Payments
                        )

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
                                    text = "Request $selectedBrand Gift Voucher",
                                    enabled = !isProcessing && summary.availableToWithdrawInr >= config.minVoucherInr,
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
                                        text = "Request UPI Payout",
                                        enabled = !isProcessing,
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
                                        text = "Request Bank Transfer",
                                        enabled = !isProcessing,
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
                                        text = "Referral Rewards (${rewards.size})",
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
                                            text = "No referral rewards yet. Share your code '$myCode' to start earning!",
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
                                            text = "Your Gift Voucher, UPI, and Bank withdrawal requests will appear here with live status, Voucher Codes, and UTR numbers.",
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
                text = "Unlocked Balance: ${DeviceUtils.formatInr(currentInr)} / ${DeviceUtils.formatInr(targetInr)} (Need ${DeviceUtils.formatInr((targetInr - currentInr).coerceAtLeast(0))} more). Gift Vouchers start at ${DeviceUtils.formatInr(200)}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReferralRewardRow(reward: ReferralReward) {
    val unlocked = reward.isUnlockedNow()
    val daysLeft = reward.daysRemainingToUnlock()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${reward.refereeName.ifBlank { "Creator" }} • ${reward.planName}",
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (unlocked) "Unlocked & ready to withdraw" else "30-day hold • Unlocks in ${daysLeft}d (${DeviceUtils.formatDateShort(reward.unlocksAtMillis)})",
                style = MaterialTheme.typography.bodySmall,
                color = if (unlocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            color = if (unlocked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = "+${DeviceUtils.formatInr(reward.bonusInr)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (unlocked) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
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
    val badgeBg = when (request.status.lowercase()) {
        "successful" -> MaterialTheme.colorScheme.secondaryContainer
        "rejected" -> MaterialTheme.colorScheme.errorContainer
        "processing" -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = when (request.status.lowercase()) {
        "successful" -> MaterialTheme.colorScheme.onSecondaryContainer
        "rejected" -> MaterialTheme.colorScheme.onErrorContainer
        "processing" -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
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
                    text = request.status.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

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
