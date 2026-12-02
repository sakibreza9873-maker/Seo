package com.example.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.example.ui.theme.themeVisualSpec
import com.example.ui.components.EditProfileBottomSheet
import com.example.ui.components.LegalAndSupportBottomSheet
import com.example.ui.components.LegalSupportTab
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafIconBadge
import com.example.ui.components.MinesafSectionHeader
import com.example.ui.components.MinesafStudioTopBar
import com.example.ui.components.MinesafTabSpec
import com.example.ui.components.MinesafUnderlineTabBar
import com.example.viewmodel.MinesafMainViewModel

private enum class ProfileSectionTab(val key: String, val label: String) {
    OVERVIEW("overview", "Overview"),
    ACTIVITY("activity", "Activity"),
    HELP_LEGAL("help_legal", "Help & Legal")
}

private enum class CreditHistoryFilter(val label: String) {
    ALL("All"),
    USAGE("Usage"),
    PLANS("Plans"),
    RESETS("Resets")
}

@Composable
fun ProfileScreen(
    viewModel: MinesafMainViewModel,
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
    val supportConfig by viewModel.supportConfig.collectAsStateWithLifecycle()
    val cmsConfig by viewModel.cmsConfig.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val lifetimeSpendInr by viewModel.lifetimeSpendInr.collectAsStateWithLifecycle()

    var activeSectionTab by remember { mutableStateOf(ProfileSectionTab.OVERVIEW) }
    var showEditSheet by remember { mutableStateOf(false) }
    var activeLegalTab by remember { mutableStateOf<LegalSupportTab?>(null) }
    var historyFilter by remember { mutableStateOf(CreditHistoryFilter.ALL) }
    var showAllHistorySheet by remember { mutableStateOf(false) }
    var logPendingDelete by remember { mutableStateOf<CreditLog?>(null) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val hasActivePaid = profile?.hasActivePaidPlan() == true
    val expiresMs = profile?.planExpiresAt?.toDate()?.time ?: 0L
    val queuedCount = profile?.queuedPlans?.size ?: 0
    val planLabel = profile?.planName?.ifBlank { "Free Plan" } ?: "Free Plan"

    Column(modifier = Modifier.fillMaxSize()) {
        // Slim Google Account Top Bar with direct Tools & Alerts actions
        MinesafStudioTopBar(
            title = "Account",
            subtitle = "Theme, membership & account",
            actions = {
                IconButton(
                    onClick = onOpenTools,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("profile_open_tools_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Build,
                        contentDescription = "Creator Tools",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("profile_open_notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadCount > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                ) {
                                    Text(if (unreadCount > 9) "9+" else unreadCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Alerts",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        )

        // Clean Google Account-Style Identity Card (fixed at top, crisp neutral surface)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            MinesafCard(
                contentPadding = 12.dp,
                contentSpacing = 8.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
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
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = profile?.fullName ?: "Minesaf Creator",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                val handle = profile?.uniqueUserId?.ifBlank { "@creator" } ?: "@creator"
                                append(handle)
                                val email = profile?.email.orEmpty()
                                if (email.isNotBlank()) {
                                    append(" • ")
                                    append(email)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { showEditSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("edit_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit Profile",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (hasActivePaid) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (queuedCount > 0) "$planLabel (+$queuedCount)" else planLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (hasActivePaid) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "Code: ${profile?.referralCode?.ifBlank { "msr..." } ?: "msr..."} • Paid ${DeviceUtils.formatInr(lifetimeSpendInr.toInt())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Crisp Google / YouTube Underline Tabs
        MinesafUnderlineTabBar(
            tabs = ProfileSectionTab.entries.map { tab ->
                val labelText = if (tab == ProfileSectionTab.ACTIVITY && creditLogs.isNotEmpty()) {
                    "Activity (${creditLogs.size})"
                } else {
                    tab.label
                }
                MinesafTabSpec(
                    key = tab.key,
                    label = labelText,
                    testTag = "profile_tab_${tab.name.lowercase()}"
                )
            },
            selectedKey = activeSectionTab.key,
            onSelect = { key ->
                activeSectionTab = ProfileSectionTab.entries.first { it.key == key }
            }
        )

        // Focused Viewport Content Area (No Outer Page Scrolling)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            when (activeSectionTab) {
                ProfileSectionTab.OVERVIEW -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. Theme & Color Switcher (7 Curated Studio Presets)
                        MinesafCard(contentPadding = 12.dp, contentSpacing = 10.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Palette,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Theme & Colors",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${prefs.themeMode.label} • ${if (prefs.themeMode.isDark) "Dark" else "Light"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(ThemeMode.entries, key = { it.name }) { mode ->
                                    val selected = prefs.themeMode == mode
                                    val spec = remember(mode) { themeVisualSpec(mode) }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 1.75.dp else 1.dp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            }
                                        ),
                                        modifier = Modifier
                                            .width(96.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { viewModel.setThemeMode(mode) }
                                            .testTag("theme_chip_${mode.name.lowercase()}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            // Mini Studio Preview Card
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(44.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(spec.previewCanvas)
                                                    .padding(5.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxSize(),
                                                    verticalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .width(34.dp)
                                                                .height(8.dp)
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(spec.previewAccent)
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(spec.previewSecondary)
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(18.dp)
                                                            .clip(RoundedCornerShape(5.dp))
                                                            .background(spec.previewSurface)
                                                    )
                                                }
                                                if (selected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomEnd)
                                                            .size(18.dp)
                                                            .clip(CircleShape)
                                                            .background(spec.previewAccent),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Check,
                                                            contentDescription = "Selected theme",
                                                            tint = spec.colorScheme.onPrimary,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = mode.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 2. Membership & 12:00 AM Schedule
                        MinesafCard(contentPadding = 12.dp, contentSpacing = 8.dp) {
                            MinesafSectionHeader(
                                title = "Membership & 12:00 AM Sync",
                                subtitle = if (hasActivePaid) {
                                    "100% Ad-Free • Expires ${DeviceUtils.formatDateShort(expiresMs)}"
                                } else {
                                    "Free Ad-Supported • ${DeviceUtils.formatCountdownToMidnight()}"
                                },
                                icon = Icons.Outlined.Bolt,
                                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                iconTint = MaterialTheme.colorScheme.secondary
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
                                Text(
                                    text = if (hasActivePaid) "Queue Next Plan / Manage Plans" else "Upgrade to Ad-Free Plan",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        // 3. Side-by-side Account Controls (No Scrolling Needed)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSignOut,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sign Out", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("delete_account_button")
                            ) {
                                Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Delete Account", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                ProfileSectionTab.ACTIVITY -> {
                    val previewLogs = remember(creditLogs) { creditLogs.take(5) }
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 8.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("profile_activity_history_card")
                    ) {
                        MinesafSectionHeader(
                            title = "30-Day Activity History",
                            subtitle = if (creditLogs.isEmpty()) {
                                "Automatically purges entries older than 30 days"
                            } else {
                                "Showing ${previewLogs.size} of ${creditLogs.size} • 30d auto-delete"
                            },
                            icon = Icons.Outlined.History
                        )

                        if (previewLogs.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No generation or membership activity yet in the last 30 days.",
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
                                itemsIndexed(
                                    items = previewLogs,
                                    key = { index, item -> item.id.ifBlank { "${index}_${item.type}_${item.title}" } }
                                ) { idx, log ->
                                    CreditLogRow(
                                        log = log,
                                        onDeleteClick = { logPendingDelete = log }
                                    )
                                    if (idx < previewLogs.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showAllHistorySheet = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("view_all_activity_history_button")
                            ) {
                                Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (creditLogs.size > previewLogs.size) "View All (${creditLogs.size})" else "View All",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (creditLogs.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showClearHistoryConfirm = true },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("clear_activity_history_button")
                                ) {
                                    Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Clear", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }

                ProfileSectionTab.HELP_LEGAL -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MinesafCard(
                            contentPadding = 12.dp,
                            contentSpacing = 8.dp,
                            modifier = Modifier.testTag("profile_help_section_card")
                        ) {
                            MinesafSectionHeader(
                                title = "Help & Support Center",
                                subtitle = supportConfig.supportEmail.ifBlank { "Live Help Desk & Pending Plan Support" },
                                icon = Icons.Outlined.SupportAgent
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("profile_open_help_link_button")
                                ) {
                                    Text(
                                        text = supportConfig.helpLabel.ifBlank { "Help Center" },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                }
                                OutlinedButton(
                                    onClick = onOpenPendingReport,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("profile_report_pending_subscription_button")
                                ) {
                                    Icon(Icons.Outlined.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "Pending Plan",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        MinesafCard(contentPadding = 12.dp, contentSpacing = 8.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CompactLegalTile(
                                        icon = Icons.Outlined.Info,
                                        title = "About Minesaf",
                                        onClick = { activeLegalTab = LegalSupportTab.ABOUT },
                                        modifier = Modifier.weight(1f)
                                    )
                                    CompactLegalTile(
                                        icon = Icons.Outlined.Gavel,
                                        title = "Terms & Rules",
                                        onClick = { activeLegalTab = LegalSupportTab.TERMS },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CompactLegalTile(
                                        icon = Icons.Outlined.PrivacyTip,
                                        title = "Privacy Policy",
                                        onClick = { activeLegalTab = LegalSupportTab.PRIVACY },
                                        modifier = Modifier.weight(1f)
                                    )
                                    CompactLegalTile(
                                        icon = Icons.Outlined.Description,
                                        title = "Refund Policy",
                                        onClick = { activeLegalTab = LegalSupportTab.REFUND },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CompactLegalTile(
                                        icon = Icons.Outlined.Description,
                                        title = "Disclaimer",
                                        onClick = { activeLegalTab = LegalSupportTab.DISCLAIMER },
                                        modifier = Modifier.weight(1f)
                                    )
                                    CompactLegalTile(
                                        icon = Icons.Outlined.SupportAgent,
                                        title = "Contact Support",
                                        onClick = { activeLegalTab = LegalSupportTab.SUPPORT },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                CompactLegalTile(
                                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                                    title = "Frequently Asked Questions (FAQ)",
                                    onClick = { activeLegalTab = LegalSupportTab.FAQ },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        Text(
                            text = "Minesaf AI • v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("app_version_badge")
                        )
                    }
                }
            }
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

    if (showAllHistorySheet) {
        ActivityHistoryBottomSheet(
            creditLogs = creditLogs,
            selectedFilter = historyFilter,
            onSelectFilter = { historyFilter = it },
            onDeleteItem = { logPendingDelete = it },
            onClearAll = { showClearHistoryConfirm = true },
            onDismiss = { showAllHistorySheet = false }
        )
    }

    logPendingDelete?.let { pendingLog ->
        AlertDialog(
            onDismissRequest = { logPendingDelete = null },
            title = { Text("Delete Activity Entry?") },
            text = {
                Text(
                    "Remove \"${sanitizeCreditLogTitle(pendingLog)}\" from your 30-day activity history?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCreditLogItem(pendingLog)
                        logPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_activity_item_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { logPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text("Clear 30-Day Activity History?") },
            text = {
                Text(
                    "This will permanently remove all ${creditLogs.size} entries from your 30-day activity history."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearHistoryConfirm = false
                        viewModel.clearAllCreditLogs()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_clear_activity_history_button")
                ) {
                    Text("Clear History")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account?") },
            text = {
                Text(
                    "Deleting your account permanently removes your Minesaf AI profile and clears your local projects on this device."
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ActivityHistoryBottomSheet(
    creditLogs: List<CreditLog>,
    selectedFilter: CreditHistoryFilter,
    onSelectFilter: (CreditHistoryFilter) -> Unit,
    onDeleteItem: (CreditLog) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val filteredLogs = remember(creditLogs, selectedFilter) {
        when (selectedFilter) {
            CreditHistoryFilter.ALL -> creditLogs
            CreditHistoryFilter.USAGE -> creditLogs.filter {
                it.type == "usage" || it.type == "team_usage" || it.delta < 0L
            }
            CreditHistoryFilter.PLANS -> creditLogs.filter {
                it.type == "plan_upgrade" || it.type == "plan_queued"
            }
            CreditHistoryFilter.RESETS -> creditLogs.filter {
                it.type == "reset" || it.delta > 0L
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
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
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "30-Day Activity History",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${creditLogs.size} total entries • Auto-deletes after 30 days",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (creditLogs.isNotEmpty()) {
                        TextButton(
                            onClick = onClearAll,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("sheet_clear_activity_history_button")
                        ) {
                            Text("Clear All")
                        }
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_activity_history_sheet_button")
                    ) {
                        Text("Close")
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CreditHistoryFilter.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedFilter == tab,
                        onClick = { onSelectFilter(tab) },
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
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when (selectedFilter) {
                            CreditHistoryFilter.ALL -> "No generation or membership activity yet in the last 30 days."
                            CreditHistoryFilter.USAGE -> "No Studio generation entries in the last 30 days."
                            CreditHistoryFilter.PLANS -> "No plan activations or queued purchases in the last 30 days."
                            CreditHistoryFilter.RESETS -> "No 12:00 AM daily reset logs in the last 30 days."
                        },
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
                        .testTag("full_activity_history_list"),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(
                        items = filteredLogs,
                        key = { index, item -> item.id.ifBlank { "${index}_${item.type}_${item.title}" } }
                    ) { idx, log ->
                        CreditLogRow(
                            log = log,
                            onDeleteClick = { onDeleteItem(log) }
                        )
                        if (idx < filteredLogs.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    }
}

private fun sanitizeCreditLogTitle(log: CreditLog): String {
    val raw = log.title.ifBlank { log.type }
    return raw
        .replace(Regex("Welcome Bonus\\s*[—-]\\s*\\d+\\s*Daily Free Credits", RegexOption.IGNORE_CASE), "Welcome to Minesaf AI Studio")
        .replace(Regex("\\(\\d+/day\\)", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\(\\d+\\s*Credits?\\s*[•·]\\s*([^)]*)\\)", RegexOption.IGNORE_CASE), "• $1")
        .replace(Regex("\\b\\d+\\s*(Daily\\s*)?(Free\\s*)?Credits?\\b", RegexOption.IGNORE_CASE), "Studio Access")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
        .ifBlank { "Studio Activity" }
}

@Composable
private fun CreditLogRow(
    log: CreditLog,
    onDeleteClick: (() -> Unit)? = null
) {
    val isPlanEvent = log.type == "plan_upgrade" || log.type == "plan_queued"
    val badgeText = when {
        log.type == "usage" || log.type == "team_usage" -> "SEO Run"
        log.type == "plan_upgrade" -> "Ad-Free"
        log.type == "plan_queued" -> "Queued"
        log.type == "reset" -> "12 AM Sync"
        else -> "Synced"
    }
    val isPositive = isPlanEvent || log.type == "reset"
    val sanitizedTitle = remember(log.title, log.type) {
        sanitizeCreditLogTitle(log)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = sanitizedTitle,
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            color = if (isPositive) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelMedium,
                color = if (isPositive) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        if (onDeleteClick != null && log.id.isNotBlank()) {
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("delete_activity_item_${log.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete activity entry",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactLegalTile(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
