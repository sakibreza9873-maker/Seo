package com.example.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CreditLog
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import java.text.SimpleDateFormat
import java.util.Locale

private fun cleanActivityTitle(log: CreditLog): String {
    val raw = log.title.trim()
    val sanitized = raw
        .replace(Regex("(?i)12:00\\s*am\\s*(daily\\s*)?sync"), "Daily refresh")
        .replace(Regex("(?i)kriptcheck"), "SKRIPZO")
        .replace(Regex("(?i)msr\\s*pro"), "SKRIPZO")
        .replace(Regex("(?i)local\\s*seo\\s*engine"), "RankIQ")
        .replace(Regex("(?i)instant\\s*cloud\\s*sync"), "Cloud update")
        .trim()
    if (sanitized.isNotBlank()) return sanitized
    return when (log.type.lowercase(Locale.ROOT)) {
        "plan_upgrade" -> "Plan upgraded"
        "plan_queued" -> "Backup plan added"
        "reset" -> "Daily quota refreshed"
        "admin_adjust" -> "Account balance updated"
        else -> "Script pack generated"
    }
}

@Composable
internal fun AccountActivityTab(
    logs: List<CreditLog>,
    onDeleteLog: (CreditLog) -> Unit,
    onClearAll: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM • hh:mm a", Locale.ENGLISH) }
    var showClearDialog by remember { mutableStateOf(false) }

    val thirtyDaysAgoMs = remember { System.currentTimeMillis() - (30L * 24L * 60L * 60L * 1000L) }
    val recentLogs = remember(logs, thirtyDaysAgoMs) {
        logs.filter { log ->
            val ts = log.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            ts >= thirtyDaysAgoMs
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Last 30 Days",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = SkripzoNeuTokens.InkPrimary
            )
            if (recentLogs.isNotEmpty()) {
                Text(
                    text = "Clear all",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = SkripzoNeuTokens.EmeraldActive,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { showClearDialog = true }
                        .padding(horizontal = 8.dp, vertical = 14.dp)
                        .testTag("account_activity_clear_all")
                )
            }
        }

        if (recentLogs.isEmpty()) {
            SkripzoNeuCard(cornerRadius = 24.dp, darkBlurPx = 28f, darkOffsetYPx = 10f, darkAlpha = 0.40f) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "No recent activity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = SkripzoNeuTokens.InkPrimary
                    )
                    Text(
                        text = "Your script generations and INR plan updates will show here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkripzoNeuTokens.InkSecondary
                    )
                }
            }
        } else {
            SkripzoNeuCard(cornerRadius = 24.dp, darkBlurPx = 32f, darkOffsetYPx = 11f, darkAlpha = 0.44f) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    recentLogs.forEachIndexed { index, log ->
                        val isPayment = log.amountInr > 0L ||
                            log.type.equals("plan_upgrade", ignoreCase = true) ||
                            log.type.equals("plan_queued", ignoreCase = true)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isPayment) SkripzoNeuTokens.EmeraldActive
                                        else SkripzoNeuTokens.MintRing
                                    )
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = cleanActivityTitle(log),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SkripzoNeuTokens.InkPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                log.createdAt?.toDate()?.let { date ->
                                    Text(
                                        text = dateFmt.format(date),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SkripzoNeuTokens.InkMuted
                                    )
                                }
                            }
                            if (log.amountInr > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = SkripzoNeuTokens.MintAccentSoft
                                ) {
                                    Text(
                                        text = "₹${log.amountInr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SkripzoNeuTokens.EmeraldDeep,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteLog(log) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Remove activity item",
                                    tint = SkripzoNeuTokens.InkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (index < recentLogs.lastIndex) {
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

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = SkripzoNeuTokens.CardSurface,
            titleContentColor = SkripzoNeuTokens.InkPrimary,
            textContentColor = SkripzoNeuTokens.InkSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Clear Activity?", fontWeight = FontWeight.Bold) },
            text = { Text("Remove all 30-day activity items from this view? Your plan and saved scripts stay untouched.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SkripzoNeuTokens.EmeraldActive),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Clear", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel", color = SkripzoNeuTokens.InkSecondary)
                }
            }
        )
    }
}
