package com.example.ui.plans

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DeviceUtils
import com.example.data.model.ReferralConfig
import com.example.data.model.ReferralReward
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.NeuSegmentItem
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuSegmentedBar
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import com.example.ui.profile.NeuCopyIcon
import com.example.ui.theme.rememberSkripzoReducedMotion
import com.example.viewmodel.ReferralWalletSummary

private val VOUCHER_BRANDS = listOf("Flipkart", "Amazon", "Zomato", "Swiggy", "PhonePe")

private const val SUB_TAB_INVITE = "invite"
private const val SUB_TAB_WITHDRAW = "withdraw"
private const val SUB_TAB_HISTORY = "history"

@Composable
internal fun PlansReferTab(
    profile: UserProfile?,
    referralConfig: ReferralConfig,
    summary: ReferralWalletSummary,
    rewards: List<ReferralReward>,
    withdrawals: List<WithdrawalRequest>,
    isProcessing: Boolean,
    prefilledReferralCode: String = "",
    onApplyReferralCode: (String) -> Unit,
    onSubmitWithdrawal: (
        type: String,
        amountInr: Int,
        voucherBrand: String,
        upiId: String,
        bankAccountNumber: String,
        ifscCode: String,
        accountHolderName: String
    ) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val reducedMotion = rememberSkripzoReducedMotion()

    val myCode = profile?.referralCode?.trim().orEmpty().ifBlank { "SKRIPZO" }
    val shareLink = remember(myCode, referralConfig.downloadPageUrl) {
        referralConfig.buildShareLink(myCode)
    }
    val commissionPct = referralConfig.effectiveCommissionPercent
    val availableInr = summary.availableToWithdrawInr
    val referralsCount = maxOf(summary.totalReferrals, rewards.count { it.status != "cancelled" })
    val withdrawnInr = summary.reservedOrPaidInr
    val isWindowOpen = referralConfig.isWithdrawalOpenToday()
    val windowShortLabel = remember(
        referralConfig.withdrawWindowEnabled,
        referralConfig.withdrawStartDay,
        referralConfig.withdrawEndDay,
        referralConfig.withdrawAllowedDaysCsv
    ) {
        buildShortWindowLabel(referralConfig)
    }

    var activeSubTab by rememberSaveable { mutableStateOf(SUB_TAB_INVITE) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Compact Shared Referral Summary Card (visible across all 3 sub-tabs)
        SkripzoNeuCard(
            cornerRadius = 24.dp,
            darkBlurPx = 30f,
            darkOffsetYPx = 10f,
            darkAlpha = 0.42f,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("refer_summary_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "YOUR REFERRAL\nCODE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.5.sp,
                                lineHeight = 12.5.sp
                            ),
                            color = SkripzoNeuTokens.InkMuted
                        )
                        Text(
                            text = myCode,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SkripzoNeuTokens.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Raised white Copy button
                        CompactActionPill(
                            label = "Copy",
                            contentDesc = "Copy referral code",
                            testTag = "refer_copy_code_btn",
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Referral Code", myCode))
                                onToast("Referral code copied")
                            },
                            icon = {
                                NeuCopyIcon(
                                    color = SkripzoNeuTokens.InkPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        )

                        // Raised white Link button
                        CompactActionPill(
                            label = "Link",
                            contentDesc = "Copy invite link",
                            testTag = "refer_copy_link_btn",
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Referral Link", shareLink))
                                onToast("Invite link copied")
                            },
                            icon = {
                                PlansLinkIcon(
                                    color = SkripzoNeuTokens.InkPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        )

                        // Solid emerald Share button
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SkripzoNeuTokens.EmeraldActive,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(36.dp)
                                .semantics { contentDescription = "Share referral code" }
                                .clickable(role = Role.Button) {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join SKRIPZO Creator Studio with my referral code $myCode! Download: $shareLink"
                                        )
                                    }
                                    runCatching {
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "Share SKRIPZO Referral")
                                        )
                                    }
                                }
                                .testTag("refer_share_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PlansShareBoxIcon(
                                    color = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Share",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = SkripzoNeuTokens.Divider)

                // 3-column inline metrics: Referrals | Available | Withdrawn
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SummaryMetricCell(
                        value = "$referralsCount",
                        label = "Referrals",
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(SkripzoNeuTokens.Divider)
                    )
                    SummaryMetricCell(
                        value = "₹$availableInr",
                        label = "Available",
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(SkripzoNeuTokens.Divider)
                    )
                    SummaryMetricCell(
                        value = "₹$withdrawnInr",
                        label = "Withdrawn",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Recessed 3-Tab Sub-Switcher: Invite & Tiers | Withdraw | History
        SkripzoNeuSegmentedBar(
            items = listOf(
                NeuSegmentItem(SUB_TAB_INVITE, "Invite & Tiers", "refer_subtab_invite"),
                NeuSegmentItem(SUB_TAB_WITHDRAW, "Withdraw", "refer_subtab_withdraw"),
                NeuSegmentItem(SUB_TAB_HISTORY, "History", "refer_subtab_history")
            ),
            selectedKey = activeSubTab,
            onSelect = { activeSubTab = it },
            reducedMotion = reducedMotion
        )

        // 3. Focused Sub-Tab Content
        AnimatedContent(
            targetState = activeSubTab,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    fadeIn(tween(170)) togetherWith fadeOut(tween(110))
                }
            },
            label = "refer_subtab_transition"
        ) { subTab ->
            when (subTab) {
                SUB_TAB_WITHDRAW -> {
                    ReferWithdrawSubTab(
                        availableInr = availableInr,
                        isWindowOpen = isWindowOpen,
                        windowShortLabel = windowShortLabel,
                        isProcessing = isProcessing,
                        onSubmitWithdrawal = onSubmitWithdrawal,
                        onOpenHistory = { activeSubTab = SUB_TAB_HISTORY },
                        onToast = onToast
                    )
                }

                SUB_TAB_HISTORY -> {
                    PlansReferHistoryView(
                        rewards = rewards,
                        withdrawals = withdrawals
                    )
                }

                else -> {
                    ReferInviteAndTiersSubTab(
                        profile = profile,
                        myCode = myCode,
                        referralConfig = referralConfig,
                        commissionPct = commissionPct,
                        isProcessing = isProcessing,
                        prefilledReferralCode = prefilledReferralCode,
                        onApplyReferralCode = onApplyReferralCode,
                        onOpenHistory = { activeSubTab = SUB_TAB_HISTORY },
                        onToast = onToast
                    )
                }
            }
        }
    }
}

@Composable
private fun ReferInviteAndTiersSubTab(
    profile: UserProfile?,
    myCode: String,
    referralConfig: ReferralConfig,
    commissionPct: Int,
    isProcessing: Boolean,
    prefilledReferralCode: String = "",
    onApplyReferralCode: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onToast: (String) -> Unit
) {
    var friendCode by rememberSaveable(prefilledReferralCode) {
        mutableStateOf(prefilledReferralCode.trim().take(16))
    }
    val linkedCode = profile?.referredByCode?.trim().orEmpty()
    val linkedName = profile?.referredByName?.trim().orEmpty().ifBlank { "Creator" }
    val hasAppliedCode = linkedCode.isNotBlank()

    val on299 = referralConfig.calculateCommissionInr(299, 299)
    val on899 = referralConfig.calculateCommissionInr(899, 899)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Dynamic Commission Card
        SkripzoNeuCard(
            cornerRadius = 22.dp,
            darkBlurPx = 28f,
            darkOffsetYPx = 9f,
            darkAlpha = 0.40f,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("refer_commission_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SkripzoNeuTokens.MintAccentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        PlansClockIcon(
                            color = SkripzoNeuTokens.EmeraldActive,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "$commissionPct% Recurring Commission",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SkripzoNeuTokens.InkPrimary
                        )
                        Text(
                            text = "Credited automatically on every paid plan.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = SkripzoNeuTokens.InkSecondary
                        )
                    }
                }

                // 3 live bordered soft-mint example pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "$commissionPct% Rate",
                        "+₹$on299 on ₹299",
                        "+₹$on899 on ₹899"
                    ).forEach { pillLabel ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFECF9F3),
                            border = BorderStroke(1.dp, SkripzoNeuTokens.MintRing),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = pillLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = SkripzoNeuTokens.EmeraldActive,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Friend's Referral Code Card (Linked vs Unlinked)
        if (hasAppliedCode) {
            SkripzoNeuCard(
                cornerRadius = 22.dp,
                darkBlurPx = 26f,
                darkOffsetYPx = 8f,
                darkAlpha = 0.38f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("refer_linked_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SkripzoNeuTokens.MintAccentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(SkripzoNeuTokens.EmeraldActive),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Referral Linked",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Referral Linked",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = SkripzoNeuTokens.InkPrimary
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SkripzoNeuTokens.MintAccentSoft
                            ) {
                                Text(
                                    text = "Active",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = SkripzoNeuTokens.EmeraldActive,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Invited via $linkedCode • $linkedName",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = SkripzoNeuTokens.InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            SkripzoNeuCard(
                cornerRadius = 22.dp,
                darkBlurPx = 28f,
                darkOffsetYPx = 9f,
                darkAlpha = 0.40f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("refer_apply_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Have a Friend's Referral Code?",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SkripzoNeuTokens.InkPrimary
                        )
                        Text(
                            text = "Apply once to link your referrer permanently.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = SkripzoNeuTokens.InkSecondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeuRecessedTextBox(
                            value = friendCode,
                            onValueChange = { friendCode = it.trim().take(16) },
                            placeholder = "Enter friend's code",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("refer_apply_code_input")
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SkripzoNeuTokens.EmeraldActive,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(enabled = !isProcessing) {
                                    val clean = friendCode.trim()
                                    if (clean.isBlank()) {
                                        onToast("Enter a friend's referral code.")
                                        return@clickable
                                    }
                                    if (clean.equals(myCode, ignoreCase = true)) {
                                        onToast("You cannot apply your own referral code.")
                                        return@clickable
                                    }
                                    onApplyReferralCode(clean)
                                }
                                .testTag("refer_apply_code_btn")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 22.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isProcessing) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Text(
                                        text = "Apply",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Full-width raised white button: "View Rewards & Payout History →"
        SkripzoNeuCard(
            cornerRadius = 16.dp,
            darkBlurPx = 20f,
            darkOffsetYPx = 6f,
            darkAlpha = 0.34f,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(role = Role.Button, onClick = onOpenHistory)
                .testTag("refer_view_history_btn")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "View Rewards & Payout History",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = SkripzoNeuTokens.EmeraldActive
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = SkripzoNeuTokens.EmeraldActive,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReferWithdrawSubTab(
    availableInr: Int,
    isWindowOpen: Boolean,
    windowShortLabel: String,
    isProcessing: Boolean,
    onSubmitWithdrawal: (
        type: String,
        amountInr: Int,
        voucherBrand: String,
        upiId: String,
        bankAccountNumber: String,
        ifscCode: String,
        accountHolderName: String
    ) -> Unit,
    onOpenHistory: () -> Unit,
    onToast: (String) -> Unit
) {
    var withdrawType by rememberSaveable { mutableStateOf("voucher") }
    var selectedBrand by rememberSaveable { mutableStateOf("Flipkart") }
    var upiId by rememberSaveable { mutableStateOf("") }
    var bankAccount by rememberSaveable { mutableStateOf("") }
    var bankIfsc by rememberSaveable { mutableStateOf("") }
    var bankHolder by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        // Payout window status banner
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isWindowOpen) Color(0xFFE9F7F1) else Color(0xFFFDF5E6),
            border = BorderStroke(
                1.dp,
                if (isWindowOpen) SkripzoNeuTokens.MintRing else Color(0xFFF0DFBF)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("refer_payout_window_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlansLockIcon(
                    color = if (isWindowOpen) SkripzoNeuTokens.EmeraldActive else Color(0xFF9C7A3C),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isWindowOpen) {
                        "Payout window is open today ($windowShortLabel)"
                    } else {
                        "Opens $windowShortLabel monthly"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = if (isWindowOpen) SkripzoNeuTokens.EmeraldActive else Color(0xFF8C6B2D)
                )
            }
        }

        // Withdraw Earnings Card
        SkripzoNeuCard(
            cornerRadius = 24.dp,
            darkBlurPx = 30f,
            darkOffsetYPx = 10f,
            darkAlpha = 0.42f,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Withdraw Earnings",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SkripzoNeuTokens.InkPrimary
                )

                SkripzoNeuSegmentedBar(
                    items = listOf(
                        NeuSegmentItem("voucher", "Gift Voucher", "withdraw_tab_voucher"),
                        NeuSegmentItem("upi", "UPI", "withdraw_tab_upi"),
                        NeuSegmentItem("bank", "Bank", "withdraw_tab_bank")
                    ),
                    selectedKey = withdrawType,
                    onSelect = { withdrawType = it }
                )

                when (withdrawType) {
                    "voucher" -> {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VOUCHER_BRANDS.forEach { brand ->
                                val selected = selectedBrand == brand
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) Color(0xFFECF9F3) else Color.White,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.Divider
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 38.dp)
                                        .clickable { selectedBrand = brand }
                                        .testTag("voucher_brand_${brand.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (selected) {
                                                        SkripzoNeuTokens.EmeraldActive
                                                    } else {
                                                        SkripzoNeuTokens.InkPrimary
                                                    }
                                                )
                                        )
                                        Text(
                                            text = brand,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontSize = 13.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (selected) {
                                                SkripzoNeuTokens.EmeraldActive
                                            } else {
                                                SkripzoNeuTokens.InkPrimary
                                            }
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = SkripzoNeuTokens.EmeraldActive,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "upi" -> {
                        NeuRecessedTextBox(
                            value = upiId,
                            onValueChange = { upiId = it.trim().take(80) },
                            placeholder = "Enter UPI ID (e.g. name@upi)",
                            modifier = Modifier.testTag("withdraw_upi_input")
                        )
                    }

                    "bank" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeuRecessedTextBox(
                                value = bankHolder,
                                onValueChange = { bankHolder = it.take(80) },
                                placeholder = "Account Holder Name",
                                modifier = Modifier.testTag("withdraw_bank_holder_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NeuRecessedTextBox(
                                    value = bankAccount,
                                    onValueChange = { bankAccount = it.filter(Char::isDigit).take(20) },
                                    placeholder = "Account Number",
                                    keyboardType = KeyboardType.Number,
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .testTag("withdraw_bank_acc_input")
                                )
                                NeuRecessedTextBox(
                                    value = bankIfsc,
                                    onValueChange = { bankIfsc = it.uppercase().take(11) },
                                    placeholder = "IFSC Code",
                                    modifier = Modifier
                                        .weight(0.8f)
                                        .testTag("withdraw_bank_ifsc_input")
                                )
                            }
                        }
                    }
                }

                // Recessed amount input: "₹ Enter amount (Min ₹200)"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(0xFFF3FAF7))
                        .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(13.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "₹",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = SkripzoNeuTokens.InkMuted
                    )
                    NeuInlineInput(
                        value = amountText,
                        onValueChange = { amountText = it.filter(Char::isDigit).take(6) },
                        placeholder = "Enter amount (Min ₹200)",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("withdraw_amount_input")
                    )
                }

                val parsedAmt = amountText.toIntOrNull() ?: 0
                val canSubmit = isWindowOpen && availableInr >= 200 && !isProcessing

                if (canSubmit) {
                    SkripzoNeuButton(
                        onClick = {
                            if (parsedAmt < 200) {
                                onToast("Minimum withdrawal amount is ₹200.")
                                return@SkripzoNeuButton
                            }
                            if (parsedAmt > availableInr) {
                                onToast("Insufficient available balance (₹$availableInr).")
                                return@SkripzoNeuButton
                            }
                            when (withdrawType) {
                                "upi" -> {
                                    if (!DeviceUtils.isValidUpiId(upiId)) {
                                        onToast("Enter a valid UPI ID (e.g. name@upi).")
                                        return@SkripzoNeuButton
                                    }
                                    onSubmitWithdrawal("upi", parsedAmt, "", upiId.trim(), "", "", "")
                                }
                                "bank" -> {
                                    if (bankHolder.trim().length < 2 || bankAccount.length < 6 || !DeviceUtils.isValidIfsc(bankIfsc)) {
                                        onToast("Enter valid account holder, account number & IFSC.")
                                        return@SkripzoNeuButton
                                    }
                                    onSubmitWithdrawal("bank", parsedAmt, "", "", bankAccount.trim(), bankIfsc.trim(), bankHolder.trim())
                                }
                                else -> {
                                    onSubmitWithdrawal("voucher", parsedAmt, selectedBrand, "", "", "", "")
                                }
                            }
                        },
                        isAccent = true,
                        height = 50.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.testTag("withdraw_submit_btn")
                    ) {
                        Text(
                            text = "Request Withdrawal",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color(0xFFDDEAE4)),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlansLockIcon(
                                color = SkripzoNeuTokens.InkMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (!isWindowOpen) {
                                    "Opens $windowShortLabel Monthly"
                                } else {
                                    "Minimum ₹200 Balance Required"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = SkripzoNeuTokens.InkMuted
                            )
                        }
                    }
                }

                // Bottom emerald link: "View Rewards & Payout History →"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = onOpenHistory)
                        .testTag("refer_view_history_link"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "View Rewards & Payout History",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = SkripzoNeuTokens.EmeraldActive
                    )
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactActionPill(
    label: String,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .skripzoNeuShadow(
                cornerRadius = 10.dp,
                darkBlurPx = 10f,
                darkOffsetYPx = 3f,
                darkAlpha = 0.34f
            )
            .clip(RoundedCornerShape(10.dp))
            .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
            .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(10.dp))
            .semantics { contentDescription = contentDesc }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 9.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            icon()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = SkripzoNeuTokens.InkPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SummaryMetricCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            ),
            color = SkripzoNeuTokens.InkPrimary,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = SkripzoNeuTokens.InkSecondary,
            maxLines = 1
        )
    }
}

private fun buildShortWindowLabel(config: ReferralConfig): String {
    if (!config.withdrawWindowEnabled) return "All month"
    val customDays = config.withdrawAllowedDaysCsv
        .split(",", " ", ";")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in 1..31 }
        .distinct()
        .sorted()
    if (customDays.isNotEmpty()) {
        return if (customDays.size > 1 && customDays.last() - customDays.first() == customDays.size - 1) {
            "${ordinalShort(customDays.first())}–${ordinalShort(customDays.last())}"
        } else {
            customDays.joinToString(", ") { ordinalShort(it) }
        }
    }
    return "${ordinalShort(config.withdrawStartDay.coerceIn(1, 31))}–${ordinalShort(config.withdrawEndDay.coerceIn(1, 31))}"
}

private fun ordinalShort(day: Int): String {
    val suffix = when {
        day in 11..13 -> "th"
        day % 10 == 1 -> "st"
        day % 10 == 2 -> "nd"
        day % 10 == 3 -> "rd"
        else -> "th"
    }
    return "$day$suffix"
}
