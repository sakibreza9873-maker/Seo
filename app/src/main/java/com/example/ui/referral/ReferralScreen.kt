package com.example.ui.referral

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CardGiftcard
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.components.MinesafSectionHeader
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafSpecularTopHighlight
import com.example.ui.theme.minesafSubtleHeaderGradient
import com.example.viewmodel.MinesafMainViewModel

private enum class WithdrawMethod(val key: String, val label: String) {
    VOUCHER("voucher", "Gift Voucher"),
    UPI("upi", "UPI"),
    BANK("bank", "Bank")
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
    val isDark = LocalMinesafDarkTheme.current

    var manualCodeInput by remember { mutableStateOf("") }
    var withdrawMethod by remember { mutableStateOf(WithdrawMethod.VOUCHER) }
    var selectedBrand by remember { mutableStateOf(VOUCHER_BRANDS.first()) }
    var amountInput by remember { mutableStateOf("") }
    var upiIdInput by remember { mutableStateOf("") }
    var accountHolderInput by remember { mutableStateOf("") }
    var bankAccountInput by remember { mutableStateOf("") }
    var ifscInput by remember { mutableStateOf("") }

    val isSectionBlocked = !config.globalEnabled || profile?.referralBlocked == true
    val myCode = profile?.referralCode?.ifBlank { "msr0000" } ?: "msr0000"
    val myShareLink = config.buildShareLink(myCode)
    val upiBankUnlocked = summary.availableToWithdrawInr >= config.minBankUpiInr

    val glassInputColors = minesafGlassTextFieldColors()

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
                            text = "Refer & Earn",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Share your code • Earn up to ${DeviceUtils.formatInr(config.bonus1YearInr)} per creator • ${config.holdDays}-day unlock",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.75.dp)
                        .background(minesafSpecularTopHighlight(isDark))
                )
            }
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

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Referral Identity Card (Copy Code + Copy Link + Share)
            item {
                MinesafCard(showTopAccentStrip = true) {
                    MinesafSectionHeader(
                        title = "Your Referral Code",
                        subtitle = "Friends enter this code during account creation or in Refer & Earn.",
                        icon = Icons.Outlined.CardGiftcard
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "UNIQUE CODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                                )
                                Text(
                                    text = myCode,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("my_referral_code_text")
                                )
                            }
                            Button(
                                onClick = {
                                    copyToClipboard(context, "Referral Code", myCode)
                                    viewModel.showToast("Referral code '$myCode' copied!")
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("copy_referral_code_button")
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Code")
                            }
                        }
                    }

                    Text(
                        text = myShareLink,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "Minesaf Referral Link", myShareLink)
                                viewModel.showToast("Referral download link copied!")
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_referral_link_button")
                        ) {
                            Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Link", maxLines = 1)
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
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_referral_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share", maxLines = 1)
                        }
                    }
                }
            }

            // 2. Manual Referral Code Entry (if not already linked)
            item {
                val linkedCode = profile?.referredByCode.orEmpty()
                MinesafCard {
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
                                    text = "Referral Code Linked",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Invited by code: $linkedCode",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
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
                            text = "Enter a friend's referral code if you skipped it during sign-up.",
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
                                placeholder = { Text("Enter friend's referral code") },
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
                                    .height(54.dp)
                                    .testTag("apply_referral_code_button")
                            ) {
                                Text("Apply")
                            }
                        }
                    }
                }
            }

            // 3. Live Referral Reward Tiers + 30-Day Hold Rules
            item {
                MinesafCard {
                    MinesafSectionHeader(
                        title = "Referral Bonus Tiers",
                        subtitle = "Earned when your referred creator purchases a plan • Unlocks after ${config.holdDays} days",
                        icon = Icons.Outlined.Schedule
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BonusTierChip("1-Month", DeviceUtils.formatInr(config.bonus1MonthInr), Modifier.weight(1f))
                        BonusTierChip("3-Month", DeviceUtils.formatInr(config.bonus3MonthInr), Modifier.weight(1f))
                        BonusTierChip("1-Year", DeviceUtils.formatInr(config.bonus1YearInr), Modifier.weight(1f))
                    }
                }
            }

            // 4. Referral Wallet Summary
            item {
                MinesafCard {
                    MinesafSectionHeader(
                        title = "Referral Wallet",
                        subtitle = "${summary.totalReferrals} qualifying referral(s) recorded",
                        icon = Icons.Outlined.AccountBalanceWallet,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WalletTile("Pending (${config.holdDays}d)", DeviceUtils.formatInr(summary.pendingHoldInr), false, Modifier.weight(1f))
                        WalletTile("Available", DeviceUtils.formatInr(summary.availableToWithdrawInr), true, Modifier.weight(1f))
                        WalletTile("Withdrawn", DeviceUtils.formatInr(summary.reservedOrPaidInr), false, Modifier.weight(1f))
                    }
                }
            }

            // 5. Withdraw Earnings Card (Gift Voucher ₹200+ | UPI & Bank ₹1,000–₹50,000)
            item {
                MinesafCard(showTopAccentStrip = true) {
                    MinesafSectionHeader(
                        title = "Withdraw Unlocked Earnings",
                        subtitle = "Gift Vouchers from ${DeviceUtils.formatInr(config.minVoucherInr)}+ • UPI & Bank unlock at ${DeviceUtils.formatInr(config.minBankUpiInr)} (max ${DeviceUtils.formatInr(config.maxBankUpiInr)})",
                        icon = Icons.Outlined.Payments
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WithdrawMethod.entries.forEach { method ->
                            val selected = withdrawMethod == method
                            FilterChip(
                                selected = selected,
                                onClick = { withdrawMethod = method },
                                label = { Text(method.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("withdraw_method_${method.key}")
                            )
                        }
                    }

                    when (withdrawMethod) {
                        WithdrawMethod.VOUCHER -> {
                            Text(
                                text = "Select Gift Card Brand (Min ${DeviceUtils.formatInr(config.minVoucherInr)})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                VOUCHER_BRANDS.forEach { brand ->
                                    FilterChip(
                                        selected = selectedBrand == brand,
                                        onClick = { selectedBrand = brand },
                                        label = { Text(brand) },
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

            // 6. Referral Rewards History
            item {
                MinesafCard {
                    Text(
                        text = "Referral Rewards (${rewards.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (rewards.isEmpty()) {
                        Text(
                            text = "No referral rewards yet. Share your code '$myCode' to start earning!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        rewards.forEachIndexed { idx, reward ->
                            ReferralRewardRow(reward)
                            if (idx < rewards.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            }
                        }
                    }
                }
            }

            // 7. Withdrawal Requests History (with copyable Voucher Code / UTR Number)
            item {
                MinesafCard {
                    Text(
                        text = "Withdrawal Requests (${withdrawals.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (withdrawals.isEmpty()) {
                        Text(
                            text = "Your Gift Card Voucher, UPI, and Bank withdrawal requests will appear here with live status, Voucher Codes, and UTR numbers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        withdrawals.forEachIndexed { idx, req ->
                            WithdrawalHistoryRow(
                                request = req,
                                onCopyCode = { label, value ->
                                    copyToClipboard(context, label, value)
                                    viewModel.showToast("$label copied!")
                                }
                            )
                            if (idx < withdrawals.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.navigationBarsPadding().height(8.dp)) }
        }
    }
}

@Composable
private fun LockedThresholdBanner(
    currentInr: Int,
    targetInr: Int,
    methodName: String
) {
    val isDark = LocalMinesafDarkTheme.current
    val progress = (currentInr.toFloat() / targetInr.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.65f else 0.78f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    .height(8.dp)
            )
            Text(
                text = "Unlocked Balance: ${DeviceUtils.formatInr(currentInr)} / ${DeviceUtils.formatInr(targetInr)} (Need ${DeviceUtils.formatInr((targetInr - currentInr).coerceAtLeast(0))} more). You can redeem Gift Card Vouchers starting at ${DeviceUtils.formatInr(200)}.",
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
                shape = RoundedCornerShape(12.dp),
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
                shape = RoundedCornerShape(12.dp),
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
    val isDark = LocalMinesafDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.65f else 0.78f),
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
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WalletTile(label: String, value: String, highlight: Boolean, modifier: Modifier = Modifier) {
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
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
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
