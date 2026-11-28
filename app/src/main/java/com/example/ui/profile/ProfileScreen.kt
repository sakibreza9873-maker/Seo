package com.example.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.DeviceUtils
import com.example.data.model.CreditLog
import com.example.data.model.ThemeMode
import com.example.ui.components.EditProfileBottomSheet
import com.example.ui.components.LegalAndSupportBottomSheet
import com.example.ui.components.LegalSupportTab
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafIconBadge
import com.example.ui.components.MinesafSectionHeader
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafBrandGradient
import com.example.ui.theme.minesafSubtleHeaderGradient
import com.example.viewmodel.MinesafMainViewModel

private enum class CreditHistoryFilter(val label: String) {
    ALL("All"),
    USAGE("Usage"),
    PLANS("Plans"),
    RESETS("Resets")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: MinesafMainViewModel,
    onOpenAdminConsole: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenPendingReport: () -> Unit,
    onSignOut: () -> Unit,
    onAccountDeleted: () -> Unit
) {
    val context = LocalContext.current
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val creditLogs by viewModel.creditLogs.collectAsStateWithLifecycle()
    val adminState by viewModel.adminState.collectAsStateWithLifecycle()
    val supportConfig by viewModel.supportConfig.collectAsStateWithLifecycle()
    val cmsConfig by viewModel.cmsConfig.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()

    var showEditSheet by remember { mutableStateOf(false) }
    var activeLegalTab by remember { mutableStateOf<LegalSupportTab?>(null) }
    var historyFilter by remember { mutableStateOf(CreditHistoryFilter.ALL) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val isDark = LocalMinesafDarkTheme.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Classic Header Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(minesafSubtleHeaderGradient(isDark))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = "Profile & Account",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Appearance, daily quota, Device Guard & 30-day activity history",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(minesafBrandGradient())
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Classic Oxford Navy Creator Identity Card
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = if (isDark) 0.dp else 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(minesafBrandGradient())
                                .padding(horizontal = 16.dp, vertical = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.20f))
                                        .border(1.5.dp, Color.White, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val initials = (profile?.fullName ?: "C")
                                        .split(" ")
                                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                        .take(2)
                                        .joinToString("")
                                        .ifBlank { "M" }
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = profile?.fullName ?: "Minesaf Creator",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            val handle = profile?.uniqueUserId?.ifBlank { "@creator" } ?: "@creator"
                                            append(handle)
                                            val yt = profile?.youtubeHandle.orEmpty()
                                            if (yt.isNotBlank() && yt != handle) {
                                                append(" • ")
                                                append(yt)
                                            }
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.92f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = profile?.email.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.82f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { showEditSheet = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.20f))
                                        .testTag("edit_profile_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit Profile",
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val planLabel = profile?.planName?.ifBlank { "Free Plan" } ?: "Free Plan"
                            val queuedCount = profile?.queuedPlans?.size ?: 0
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (queuedCount > 0) "$planLabel (+$queuedCount queued)" else planLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "Code: ${profile?.referralCode?.ifBlank { "msr..." } ?: "msr..."}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // 2. Appearance & Theme Selector (Light / Dark / System)
            item {
                MinesafCard {
                    MinesafSectionHeader(
                        title = "Appearance & Theme",
                        subtitle = "Classic Ivory Light or Obsidian Dark • System supported",
                        icon = Icons.Outlined.DarkMode
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = prefs.themeMode == mode
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { viewModel.setThemeMode(mode) }
                                        .testTag("theme_chip_${mode.name.lowercase()}")
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2b. Quick Workspace Shortcuts (Creator Tools & Notifications)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenTools,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_open_tools_button")
                    ) {
                        Icon(Icons.Outlined.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Creator Tools", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenNotifications,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_open_notifications_button")
                    ) {
                        Icon(Icons.Outlined.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (unreadCount > 0) "Alerts ($unreadCount)" else "Alerts",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 3. Subscription, Daily Credits & 12:00 AM Reset Card
            item {
                val dailyQuota = (profile?.dailyPlanQuota ?: 3L).coerceAtLeast(3L)
                val dailyAvailable = profile?.dailyFreeCredits ?: 0L
                val totalReady = profile?.totalCredits ?: 0
                val hasActivePaid = profile?.hasActivePaidPlan() == true
                val expiresMs = profile?.planExpiresAt?.toDate()?.time ?: 0L
                val queuedCount = profile?.queuedPlans?.size ?: 0

                MinesafCard(showTopAccentStrip = true) {
                    MinesafSectionHeader(
                        title = "Plan, Daily Credits & 12:00 AM Reset",
                        subtitle = if (hasActivePaid) {
                            "${profile?.planName} • Expires ${DeviceUtils.formatDateShort(expiresMs)}" +
                                if (queuedCount > 0) " • $queuedCount queued" else ""
                        } else {
                            "Free Plan • 3 daily credits • Upgrade anytime"
                        },
                        icon = Icons.Outlined.Bolt,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.secondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileCreditBentoTile(
                            label = "Daily Pool",
                            value = "$dailyAvailable / $dailyQuota",
                            modifier = Modifier.weight(1f)
                        )
                        ProfileCreditBentoTile(
                            label = "Ready Today",
                            value = "$totalReady",
                            highlight = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "${DeviceUtils.formatCountdownToMidnight()} • Daily credits reset fresh at 12:00 AM midnight with no carryover. On-device SEO runs locally without any text API key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = onOpenPlans,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_manage_plans_button")
                    ) {
                        Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (hasActivePaid) "Queue Next Plan / View Plans" else "Upgrade Subscription Plan")
                    }
                }
            }

            // 3b. Dedicated Help Section (Live Admin Help Link + Pending Subscription Report)
            item {
                MinesafCard(modifier = Modifier.testTag("profile_help_section_card")) {
                    MinesafSectionHeader(
                        title = "Help & Support Center",
                        subtitle = "Live Admin Help Desk & Pending Subscription Resolution",
                        icon = Icons.Outlined.SupportAgent
                    )
                    Text(
                        text = "Need assistance with an account issue, referral payout, or subscription activation? Open the live Help Center or submit a pending subscription report directly to Admin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val targetUrl = supportConfig.effectiveHelpUrl
                                if (targetUrl.startsWith("https://") || targetUrl.startsWith("http://")) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("profile_open_help_link_button")
                        ) {
                            Text(
                                text = supportConfig.helpLabel.ifBlank { "Open Help Center" },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenPendingReport,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_report_pending_subscription_button")
                    ) {
                        Icon(Icons.Outlined.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Report Pending Subscription")
                    }
                    if (supportConfig.supportEmail.isNotBlank()) {
                        Text(
                            text = "Direct Email: ${supportConfig.supportEmail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 4. Device Guard Status Card
            item {
                MinesafCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MinesafIconBadge(
                            icon = Icons.Outlined.PhoneAndroid,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            iconTint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Device Guard Active", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Bound Device: ${profile?.boundDeviceName?.ifBlank { DeviceUtils.getDeviceDisplayName() } ?: DeviceUtils.getDeviceDisplayName()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "1 Email = 1 Active Device • 1 Device = 1 Bound Email",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = "Protected",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // 5. Master Admin Console Entry (Admin Only)
            if (adminState.isAdmin) {
                item {
                    MinesafCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        borderColor = MaterialTheme.colorScheme.primary,
                        borderWidth = 1.5.dp,
                        modifier = Modifier
                            .clickable(onClick = onOpenAdminConsole)
                            .testTag("open_admin_console_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MinesafIconBadge(
                                icon = Icons.Outlined.AdminPanelSettings,
                                contentDescription = "Master Admin Console",
                                containerColor = MaterialTheme.colorScheme.primary,
                                iconTint = Color.White
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Master Admin Console",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Users, API Keys & Sync, MSR Models, Unbind, Promo & CMS",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 6. 30-Day Activity History (Auto-Purge + Filter Chips)
            item {
                val filteredLogs = remember(creditLogs, historyFilter) {
                    when (historyFilter) {
                        CreditHistoryFilter.ALL -> creditLogs
                        CreditHistoryFilter.USAGE -> creditLogs.filter {
                            it.type == "usage" || it.delta < 0L
                        }
                        CreditHistoryFilter.PLANS -> creditLogs.filter {
                            it.type == "plan_upgrade" || it.type == "plan_queued"
                        }
                        CreditHistoryFilter.RESETS -> creditLogs.filter {
                            it.type == "reset" || it.delta > 0L
                        }
                    }
                }
                MinesafCard {
                    MinesafSectionHeader(
                        title = "30-Day Activity History",
                        subtitle = "Automatically purges entries older than 30 days",
                        icon = Icons.Outlined.History,
                        trailing = {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "30d Auto-Delete",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CreditHistoryFilter.entries.forEach { tab ->
                            FilterChip(
                                selected = historyFilter == tab,
                                onClick = { historyFilter = tab },
                                label = { Text(tab.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("history_filter_${tab.name.lowercase()}")
                            )
                        }
                    }

                    if (filteredLogs.isEmpty()) {
                        Text(
                            text = when (historyFilter) {
                                CreditHistoryFilter.ALL -> "No credit or generation activity yet in the last 30 days."
                                CreditHistoryFilter.USAGE -> "No Studio generation entries in the last 30 days."
                                CreditHistoryFilter.PLANS -> "No plan activations or queued purchases in the last 30 days."
                                CreditHistoryFilter.RESETS -> "No 12:00 AM daily reset logs in the last 30 days."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val visibleLogs = filteredLogs.take(20)
                        visibleLogs.forEachIndexed { idx, log ->
                            CreditLogRow(log = log)
                            if (idx < visibleLogs.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            }
                        }
                    }
                }
            }

            // 7. Legal, Support & FAQ
            item {
                MinesafCard(contentPadding = 6.dp, contentSpacing = 0.dp) {
                    CmsMenuRow(
                        icon = Icons.Outlined.Info,
                        title = "About Minesaf AI",
                        onClick = { activeLegalTab = LegalSupportTab.ABOUT }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    CmsMenuRow(
                        icon = Icons.Outlined.Gavel,
                        title = "Terms & Conditions",
                        onClick = { activeLegalTab = LegalSupportTab.TERMS }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    CmsMenuRow(
                        icon = Icons.Outlined.PrivacyTip,
                        title = "Privacy Policy",
                        onClick = { activeLegalTab = LegalSupportTab.PRIVACY }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    CmsMenuRow(
                        icon = Icons.Outlined.Description,
                        title = "Disclaimer",
                        onClick = { activeLegalTab = LegalSupportTab.DISCLAIMER }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    CmsMenuRow(
                        icon = Icons.Outlined.SupportAgent,
                        title = "Contact & Support",
                        onClick = { activeLegalTab = LegalSupportTab.SUPPORT }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    CmsMenuRow(
                        icon = Icons.Outlined.HelpOutline,
                        title = "FAQ",
                        onClick = { activeLegalTab = LegalSupportTab.FAQ }
                    )
                }
            }

            // 8. Sign Out, Delete Account & Classic Version Badge
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out", style = MaterialTheme.typography.labelLarge)
                    }

                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("delete_account_button")
                    ) {
                        Icon(
                            Icons.Outlined.DeleteForever,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Delete Account & Unbind Device",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Text(
                        text = "Minesaf AI Classic • v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .testTag("app_version_badge")
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showEditSheet && profile != null) {
        EditProfileBottomSheet(
            profile = profile!!,
            onSave = { first, last, age, uidHandle, ytHandle ->
                viewModel.saveProfileEdits(first, last, age, uidHandle, ytHandle) {
                    showEditSheet = false
                }
            },
            onDismiss = { showEditSheet = false }
        )
    }

    activeLegalTab?.let { tab ->
        LegalAndSupportBottomSheet(
            initialTab = tab,
            cmsConfig = cmsConfig,
            supportConfig = supportConfig,
            onDismiss = { activeLegalTab = null }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account?") },
            text = {
                Text(
                    "Deleting your account permanently removes your Minesaf AI profile, clears local projects on this device, and automatically unbinds this device so another email can register cleanly."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteAccountCompletely(onAccountDeleted)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CreditLogRow(log: CreditLog) {
    val isPositive = log.delta >= 0L
    val deltaText = if (isPositive) "+${log.delta}" else "${log.delta}"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = log.title.ifBlank { log.type },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = buildString {
                if (log.modelUsed.isNotBlank()) append(log.modelUsed)
                val ts = log.createdAt?.toDate()?.time ?: 0L
                if (ts > 0L) {
                    if (isNotEmpty()) append(" • ")
                    append(DeviceUtils.formatTimestamp(ts))
                }
            }
            Text(
                text = meta.ifBlank { "Recorded" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            color = if (isPositive) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = "$deltaText cr",
                style = MaterialTheme.typography.labelMedium,
                color = if (isPositive) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun CmsMenuRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProfileCreditBentoTile(
    label: String,
    value: String,
    highlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlight) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (highlight) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
