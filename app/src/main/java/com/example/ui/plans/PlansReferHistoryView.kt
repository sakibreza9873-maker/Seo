package com.example.ui.plans

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ReferralReward
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import java.text.SimpleDateFormat
import java.util.Locale

private const val FILTER_REFERRED = "referred"
private const val FILTER_WITHDRAWALS = "withdrawals"

@Composable
internal fun PlansReferHistoryView(
    rewards: List<ReferralReward>,
    withdrawals: List<WithdrawalRequest>
) {
    var activeFilter by rememberSaveable { mutableStateOf(FILTER_REFERRED) }
    val shortDateFmt = remember { SimpleDateFormat("dd MMM", Locale.ENGLISH) }
    val fullDateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
    val nowMs = remember { System.currentTimeMillis() }

    val referredEntries = remember(rewards) {
        rewards
            .filter { !(it.referrerUid.isNotBlank() && it.referrerUid == it.refereeUid) }
            .sortedByDescending { (it.updatedAt ?: it.createdAt)?.toDate()?.time ?: it.unlocksAtMillis }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 2-option filter chip row: "✓ Referred Users (N)" | "Withdrawals (M)"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ReferHistoryFilterChip(
                label = "Referred Users (${referredEntries.size})",
                selected = activeFilter == FILTER_REFERRED,
                onClick = { activeFilter = FILTER_REFERRED },
                testTag = "refer_history_chip_users"
            )
            ReferHistoryFilterChip(
                label = "Withdrawals (${withdrawals.size})",
                selected = activeFilter == FILTER_WITHDRAWALS,
                onClick = { activeFilter = FILTER_WITHDRAWALS },
                testTag = "refer_history_chip_withdrawals"
            )
        }

        if (activeFilter == FILTER_REFERRED) {
            if (referredEntries.isEmpty()) {
                ReferHistoryEmptyCard(
                    title = "No referred users yet",
                    subtitle = "Share your invite code to track friends who join."
                )
            } else {
                SkripzoNeuCard(
                    cornerRadius = 22.dp,
                    darkBlurPx = 28f,
                    darkOffsetYPx = 9f,
                    darkAlpha = 0.40f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("refer_users_list_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        referredEntries.forEachIndexed { index, entry ->
                            val displayName = entry.refereeName.trim().ifBlank { "Creator" }
                            val initials = remember(displayName) { computeCreatorInitials(displayName) }
                            val joinedDate = (entry.createdAt ?: entry.updatedAt)
                                ?.toDate()
                                ?.let { shortDateFmt.format(it) }
                                ?: "Recent"
                            val isFreeJoined = entry.status == "in_progress" || entry.paymentId.isBlank()
                            val isCancelled = entry.status == "cancelled"
                            val isCredited = !isFreeJoined && !isCancelled && entry.isUnlockedNow(nowMs)

                            val planLabel = when {
                                isFreeJoined -> "Free Plan"
                                entry.planName.isNotBlank() &&
                                    !entry.planName.contains("In Progress", ignoreCase = true) -> entry.planName.trim()
                                entry.planId == "plan_1y" -> "1-Year Plan"
                                entry.planId == "plan_3m" -> "3-Month Pro"
                                entry.planId == "plan_1m" -> "1-Month Plan"
                                entry.planId == "plan_15d" -> "15-Day Plan"
                                else -> "Paid Plan"
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Initials avatar circle
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE7F5EF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = SkripzoNeuTokens.InkPrimary
                                    )
                                }

                                // Name + Joined date & plan
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = SkripzoNeuTokens.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Joined $joinedDate • $planLabel",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 12.5.sp
                                        ),
                                        color = SkripzoNeuTokens.InkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val baseAmt = if (entry.commissionBaseAmount > 0L) entry.commissionBaseAmount else entry.paidAmountInr
                                    if (!isFreeJoined && !isCancelled && baseAmt > 0L && entry.bonusInr > 0L) {
                                        Text(
                                            text = "${entry.commissionPercent}% of ₹$baseAmt base (excl. GST)",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = SkripzoNeuTokens.EmeraldActive,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                // Right-side earned amount + status pill
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (!isFreeJoined && !isCancelled && entry.bonusInr > 0L) {
                                        Text(
                                            text = "+₹${entry.bonusInr}",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = SkripzoNeuTokens.EmeraldActive
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (isCredited) {
                                                SkripzoNeuTokens.MintAccentSoft
                                            } else {
                                                SkripzoNeuTokens.WarningBg
                                            }
                                        ) {
                                            Text(
                                                text = if (isCredited) "Credited" else "Pending",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = if (isCredited) {
                                                    SkripzoNeuTokens.EmeraldActive
                                                } else {
                                                    SkripzoNeuTokens.WarningInk
                                                },
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                    } else if (isCancelled) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = SkripzoNeuTokens.DangerSoft
                                        ) {
                                            Text(
                                                text = "Cancelled",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = SkripzoNeuTokens.Danger,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color(0xFFEAF5F0)
                                        ) {
                                            Text(
                                                text = "Joined",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = SkripzoNeuTokens.InkSecondary,
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (index < referredEntries.lastIndex) {
                                HorizontalDivider(
                                    color = SkripzoNeuTokens.Divider,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (withdrawals.isEmpty()) {
                ReferHistoryEmptyCard(
                    title = "No withdrawals yet",
                    subtitle = "Your voucher, UPI, and bank payout requests will appear here."
                )
            } else {
                SkripzoNeuCard(
                    cornerRadius = 22.dp,
                    darkBlurPx = 28f,
                    darkOffsetYPx = 9f,
                    darkAlpha = 0.40f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("refer_withdrawals_list_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        withdrawals.forEachIndexed { index, wd ->
                            val methodTitle = when {
                                wd.type.equals("voucher", ignoreCase = true) ->
                                    "${wd.voucherBrand.ifBlank { "Gift" }} Voucher"
                                wd.type.equals("upi", ignoreCase = true) -> "UPI Withdrawal"
                                else -> "Bank Transfer"
                            }
                            val dateText = wd.createdAt?.toDate()?.let { fullDateFmt.format(it) } ?: "Recent"
                            val (statusLabel, pillBg, pillText) = when {
                                wd.status.equals("successful", ignoreCase = true) ->
                                    Triple("Paid", SkripzoNeuTokens.MintAccentSoft, SkripzoNeuTokens.EmeraldActive)
                                wd.status.equals("rejected", ignoreCase = true) ->
                                    Triple("Rejected", SkripzoNeuTokens.DangerSoft, SkripzoNeuTokens.Danger)
                                else ->
                                    Triple("Pending", SkripzoNeuTokens.WarningBg, SkripzoNeuTokens.WarningInk)
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = methodTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold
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
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "₹${wd.amountInr}",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = SkripzoNeuTokens.InkPrimary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = pillBg
                                    ) {
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = pillText,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            if (index < withdrawals.lastIndex) {
                                HorizontalDivider(
                                    color = SkripzoNeuTokens.Divider,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReferHistoryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) Color(0xFFECF9F3) else Color(0xFFEAF2EE),
        border = if (selected) BorderStroke(1.3.dp, SkripzoNeuTokens.EmeraldActive) else null,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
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
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ReferHistoryEmptyCard(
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
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = SkripzoNeuTokens.InkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = SkripzoNeuTokens.InkSecondary
            )
        }
    }
}

private fun computeCreatorInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.size == 1 -> parts[0].take(2).uppercase(Locale.ENGLISH)
        else -> "CR"
    }
}
