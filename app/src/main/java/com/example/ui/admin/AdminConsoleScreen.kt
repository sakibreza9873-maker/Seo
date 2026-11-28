package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DeviceUtils
import com.example.data.model.AiEngineConfig
import com.example.data.model.CmsConfig
import com.example.data.model.PromoConfig
import com.example.data.model.SupportConfig
import com.example.data.model.UnbindRequest
import com.example.data.model.UserProfile
import com.example.data.model.defaultAiEngines
import com.example.viewmodel.MinesafMainViewModel

private enum class AdminSection(val label: String) {
    OVERVIEW("Dashboard Overview"),
    USERS("Users"),
    UNBIND("Unbind Requests"),
    API_KEYS("API Keys & Sync"),
    ENGINES("MSR Models"),
    PROMO("Promo & Support"),
    CMS("CMS Pages")
}

private enum class UserTierFilter {
    ALL,
    ACTIVE,
    BLOCKED
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminConsoleScreen(
    viewModel: MinesafMainViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val adminState by viewModel.adminState.collectAsStateWithLifecycle()
    val engines by viewModel.engines.collectAsStateWithLifecycle()
    val apiProvidersConfig by viewModel.apiProvidersConfig.collectAsStateWithLifecycle()
    val promoConfig by viewModel.promoConfig.collectAsStateWithLifecycle()
    val supportConfig by viewModel.supportConfig.collectAsStateWithLifecycle()
    val cmsConfig by viewModel.cmsConfig.collectAsStateWithLifecycle()

    var activeSection by remember { mutableStateOf(AdminSection.OVERVIEW) }
    var selectedTierFilter by remember { mutableStateOf(UserTierFilter.ALL) }
    var pendingDeleteUser by remember { mutableStateOf<UserProfile?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshAdminDashboard()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Master Admin Console", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "minesaf.in • Live Firestore Control",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshAdminDashboard() },
                        modifier = Modifier.testTag("admin_refresh_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Admin Data")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Non-clipping FlowRow Section Selector
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminSection.entries.forEach { section ->
                    FilterChip(
                        selected = activeSection == section,
                        onClick = { activeSection = section },
                        label = { Text(section.label) },
                        modifier = Modifier.testTag("admin_tab_${section.name.lowercase()}")
                    )
                }
            }

            if (adminState.isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Syncing admin records...", style = MaterialTheme.typography.bodySmall)
                }
            }

            when (activeSection) {
                AdminSection.OVERVIEW -> AdminOverviewTab(
                    adminState = adminState,
                    activeEnginesCount = engines.count { it.enabled },
                    onDownloadSnapshot = { viewModel.adminDownloadDatabaseSnapshot() }
                )

                AdminSection.USERS -> AdminUsersTab(
                    users = adminState.allUsers,
                    tierFilter = selectedTierFilter,
                    onSelectTierFilter = { selectedTierFilter = it },
                    onInspectLogs = { viewModel.adminInspectUserHistory(it) },
                    onToggleBlock = { viewModel.adminToggleBlockUser(it) },
                    onToggleReferralBlock = { viewModel.adminToggleReferralBlock(it) },
                    onUnbind = { viewModel.adminUnbindUserDevice(it) },
                    onDeleteRequest = { pendingDeleteUser = it }
                )

                AdminSection.UNBIND -> AdminUnbindTab(
                    requests = adminState.unbindRequests,
                    onApprove = { viewModel.adminResolveUnbind(it, approve = true) },
                    onReject = { viewModel.adminResolveUnbind(it, approve = false) }
                )

                AdminSection.API_KEYS -> AdminApiKeysTab(
                    apiProvidersConfig = apiProvidersConfig,
                    aiSecrets = adminState.aiProviderSecrets,
                    onSave = { config, textKey, extractKey, onValidationError ->
                        viewModel.adminSaveApiProviders(
                            config = config,
                            textApiKey = textKey,
                            extractionApiKey = extractKey,
                            onValidationError = onValidationError
                        )
                    }
                )

                AdminSection.ENGINES -> AdminEnginesTab(
                    initialEngines = engines.ifEmpty { defaultAiEngines() },
                    onToggleEngine = { id, enabled -> viewModel.adminToggleEngine(id, enabled) },
                    onSetAllEnabled = { enabled -> viewModel.adminSetAllEnginesEnabled(enabled) },
                    onSave = { viewModel.adminSaveEngines(it) }
                )

                AdminSection.PROMO -> AdminPromoSupportTab(
                    initialPromo = promoConfig,
                    initialSupport = supportConfig,
                    onSave = { promo, support -> viewModel.adminSavePromoAndSupport(promo, support) }
                )

                AdminSection.CMS -> AdminCmsTab(
                    initialCms = cmsConfig,
                    onSave = { viewModel.adminSaveCms(it) }
                )
            }
        }
    }

    // Inspect User 30-Day Credit History Dialog
    adminState.selectedInspectUser?.let { targetUser ->
        AlertDialog(
            onDismissRequest = { viewModel.adminCloseInspectUser() },
            title = { Text("30-Day History: ${targetUser.fullName}") },
            text = {
                Column(modifier = Modifier.heightIn(max = 320.dp)) {
                    Text(
                        text = "${targetUser.email} • ${targetUser.planName} (${targetUser.totalCredits} cr)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    if (adminState.selectedUserLogs.isEmpty()) {
                        Text("No logs in the last 30 days.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(adminState.selectedUserLogs) { log ->
                                Column {
                                    Text(
                                        text = "${if (log.delta >= 0) "+${log.delta}" else log.delta} cr • ${log.title}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        text = "${log.modelUsed} • ${DeviceUtils.formatTimestamp(log.createdAt?.toDate()?.time ?: 0L)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.adminCloseInspectUser() }) {
                    Text("Close")
                }
            }
        )
    }

    pendingDeleteUser?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteUser = null },
            title = { Text("Delete Creator Account?") },
            text = {
                Text("Delete ${target.email} and automatically unbind their device (${target.boundDeviceName})?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.adminDeleteUser(target)
                        pendingDeleteUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete & Unbind")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteUser = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminOverviewTab(
    adminState: com.example.viewmodel.AdminDashboardState,
    activeEnginesCount: Int,
    onDownloadSnapshot: () -> Unit
) {
    val totalUsers = adminState.allUsers.size
    val blockedUsers = adminState.allUsers.count { it.blocked }
    val activeUsers = totalUsers - blockedUsers
    val pendingUnbinds = adminState.unbindRequests.count { it.status == "pending" }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Archival Database Snapshot",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Fetches live user accounts, 30-day credit & usage counts, device bindings, unbind requests, and app configs into a downloadable JSON backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Button(
                        onClick = onDownloadSnapshot,
                        enabled = !adminState.isExportingSnapshot,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("admin_download_snapshot_button")
                    ) {
                        if (adminState.isExportingSnapshot) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Generating JSON Snapshot...")
                        } else {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Download Database Snapshot")
                        }
                    }
                    adminState.lastSnapshotFileName?.let { fileName ->
                        Text(
                            text = "Last exported: $fileName (saved to Downloads/Minesaf AI)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            AdminUsageTrendsCard(
                dailyTrend30d = adminState.dailyTrend30d,
                usageByModel = adminState.usageByModel
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminKpiCard(title = "Total Creators", value = "$totalUsers", modifier = Modifier.weight(1f))
                AdminKpiCard(title = "Active Creators", value = "$activeUsers", modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminKpiCard(title = "Blocked Users", value = "$blockedUsers", modifier = Modifier.weight(1f))
                AdminKpiCard(title = "Pending Unbinds", value = "$pendingUnbinds", modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminKpiCard(title = "30d Usage Events", value = "${adminState.totalUsageEvents30d}", modifier = Modifier.weight(1f))
                AdminKpiCard(title = "Credits Consumed", value = "${adminState.totalCreditsConsumed30d}", modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminKpiCard(title = "Cloud Backups", value = "${adminState.totalCloudProjectBackups}", modifier = Modifier.weight(1f))
                AdminKpiCard(title = "Active MSR Models", value = "$activeEnginesCount / 4", modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AdminKpiCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminUsersTab(
    users: List<UserProfile>,
    tierFilter: UserTierFilter,
    onSelectTierFilter: (UserTierFilter) -> Unit,
    onInspectLogs: (UserProfile) -> Unit,
    onToggleBlock: (UserProfile) -> Unit,
    onToggleReferralBlock: (UserProfile) -> Unit,
    onUnbind: (UserProfile) -> Unit,
    onDeleteRequest: (UserProfile) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val trimmedQuery = searchQuery.trim()
    val isSearching = trimmedQuery.isNotEmpty()

    val activeCount = remember(users) { users.count { !it.blocked } }
    val blockedCount = remember(users) { users.count { it.blocked } }

    val displayed = remember(users, tierFilter, trimmedQuery) {
        users.filter { u ->
            val matchesStatus = when (tierFilter) {
                UserTierFilter.ALL -> true
                UserTierFilter.ACTIVE -> !u.blocked
                UserTierFilter.BLOCKED -> u.blocked
            }
            val matchesQuery = trimmedQuery.isEmpty() ||
                u.fullName.contains(trimmedQuery, ignoreCase = true) ||
                u.email.contains(trimmedQuery, ignoreCase = true) ||
                u.uniqueUserId.contains(trimmedQuery, ignoreCase = true) ||
                u.youtubeHandle.contains(trimmedQuery, ignoreCase = true) ||
                u.boundDeviceName.contains(trimmedQuery, ignoreCase = true) ||
                u.activeDeviceId.contains(trimmedQuery, ignoreCase = true)
            matchesStatus && matchesQuery
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Creator Accounts",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search Creator Accounts") },
                placeholder = { Text("Search name, email, handle, or device...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear User Search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_user_search_input")
            )
        }
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = tierFilter == UserTierFilter.ALL,
                    onClick = { onSelectTierFilter(UserTierFilter.ALL) },
                    label = { Text("All Users (${users.size})") },
                    modifier = Modifier.testTag("admin_filter_all_users")
                )
                FilterChip(
                    selected = tierFilter == UserTierFilter.ACTIVE,
                    onClick = { onSelectTierFilter(UserTierFilter.ACTIVE) },
                    label = { Text("Active ($activeCount)") },
                    modifier = Modifier.testTag("admin_filter_active_users")
                )
                FilterChip(
                    selected = tierFilter == UserTierFilter.BLOCKED,
                    onClick = { onSelectTierFilter(UserTierFilter.BLOCKED) },
                    label = { Text("Blocked ($blockedCount)") },
                    modifier = Modifier.testTag("admin_filter_blocked_users")
                )
                if (isSearching) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${displayed.size} ${if (displayed.size == 1) "match" else "matches"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
        if (displayed.isEmpty()) {
            item {
                Text(
                    text = if (isSearching) "No users match \"$trimmedQuery\"." else "No users registered yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(displayed, key = { it.userId.ifBlank { it.id } }) { user ->
            val highlightBg = MaterialTheme.colorScheme.primaryContainer
            val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer

            val containerColor by animateColorAsState(
                targetValue = if (isSearching) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                label = "userRowHighlightBg"
            )
            val borderColor by animateColorAsState(
                targetValue = when {
                    user.blocked -> MaterialTheme.colorScheme.error
                    isSearching -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outline
                },
                label = "userRowHighlightBorder"
            )
            val borderWidth by animateDpAsState(
                targetValue = if (isSearching) 2.dp else 1.dp,
                label = "userRowHighlightWidth"
            )

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = containerColor),
                border = BorderStroke(borderWidth, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_user_row_${user.userId.ifBlank { user.id }}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = buildHighlightedText(user.fullName, trimmedQuery, highlightBg, highlightFg),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (isSearching) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "Match",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = buildHighlightedText(user.email, trimmedQuery, highlightBg, highlightFg),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val handleLine = buildString {
                                if (user.uniqueUserId.isNotBlank()) append(user.uniqueUserId)
                                if (user.youtubeHandle.isNotBlank() && !user.youtubeHandle.equals(user.uniqueUserId, ignoreCase = true)) {
                                    if (isNotEmpty()) append(" • ")
                                    append(user.youtubeHandle)
                                }
                            }
                            if (handleLine.isNotBlank()) {
                                Text(
                                    text = buildHighlightedText(handleLine, trimmedQuery, highlightBg, highlightFg),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Surface(
                            color = if (user.blocked) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (user.blocked) "Blocked" else "${user.totalCredits} cr",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (user.blocked) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    val planSummary = buildString {
                        append(user.planName.ifBlank { "Free Plan" })
                        if (user.queuedPlans.isNotEmpty()) append(" (+${user.queuedPlans.size} queued)")
                        if (user.referralCode.isNotBlank()) append(" • Ref: ${user.referralCode}")
                        if (user.referralBlocked) append(" [Ref Blocked]")
                        append(" • Device: ${user.boundDeviceName.ifBlank { "Unbound" }}")
                    }
                    Text(
                        text = buildHighlightedText(planSummary, trimmedQuery, highlightBg, highlightFg),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(onClick = { onInspectLogs(user) }) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("30d Logs")
                        }
                        OutlinedButton(onClick = { onToggleBlock(user) }) {
                            Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (user.blocked) "Unblock" else "Block")
                        }
                        OutlinedButton(onClick = { onToggleReferralBlock(user) }) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (user.referralBlocked) "Unblock Refer" else "Block Refer")
                        }
                        if (user.activeDeviceId.isNotBlank()) {
                            OutlinedButton(onClick = { onUnbind(user) }) {
                                Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Unbind")
                            }
                        }
                        TextButton(onClick = { onDeleteRequest(user) }) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

private fun buildHighlightedText(
    source: String,
    query: String,
    highlightBackground: Color,
    highlightForeground: Color
): AnnotatedString {
    if (query.isBlank() || source.isBlank()) return AnnotatedString(source)
    return buildAnnotatedString {
        var cursor = 0
        val lowerSource = source.lowercase()
        val lowerQuery = query.lowercase()
        while (cursor < source.length) {
            val matchIdx = lowerSource.indexOf(lowerQuery, startIndex = cursor)
            if (matchIdx == -1) {
                append(source.substring(cursor))
                break
            }
            if (matchIdx > cursor) {
                append(source.substring(cursor, matchIdx))
            }
            val matchEnd = matchIdx + query.length
            withStyle(
                SpanStyle(
                    background = highlightBackground,
                    color = highlightForeground,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(source.substring(matchIdx, matchEnd))
            }
            cursor = matchEnd
        }
    }
}

@Composable
private fun AdminUnbindTab(
    requests: List<UnbindRequest>,
    onApprove: (UnbindRequest) -> Unit,
    onReject: (UnbindRequest) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (requests.isEmpty()) {
            item {
                Text(
                    text = "No device unbind requests submitted yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(requests, key = { it.id }) { req ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(req.deviceName.ifBlank { "Android Device" }, style = MaterialTheme.typography.titleMedium)
                        Surface(
                            color = when (req.status) {
                                "approved" -> MaterialTheme.colorScheme.secondaryContainer
                                "rejected" -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.primaryContainer
                            },
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = req.status.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text("Attempted Email: ${req.attemptedEmail}", style = MaterialTheme.typography.bodySmall)
                    Text("Device ID: ${req.deviceId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "Submitted: ${DeviceUtils.formatTimestamp(req.createdAt?.toDate()?.time ?: 0L)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(req.problemDescription, style = MaterialTheme.typography.bodyMedium)
                    if (req.status == "pending") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onApprove(req) }) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Approve Unbind")
                            }
                            OutlinedButton(onClick = { onReject(req) }) {
                                Text("Reject")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminEnginesTab(
    initialEngines: List<AiEngineConfig>,
    onToggleEngine: (String, Boolean) -> Unit,
    onSetAllEnabled: (Boolean) -> Unit,
    onSave: (List<AiEngineConfig>) -> Unit
) {
    var draftEngines by remember(initialEngines) { mutableStateOf(initialEngines) }
    val activeCount = draftEngines.count { it.enabled }
    val hasUnsavedDetailChanges = remember(draftEngines, initialEngines) {
        draftEngines.size != initialEngines.size || draftEngines.indices.any { idx ->
            val d = draftEngines[idx]
            val o = initialEngines[idx]
            d.creditCost != o.creditCost ||
                d.disabledReason.trim() != o.disabledReason.trim()
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MSR Models Control",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Switches save live immediately across Studio. Disabled models stay clearly locked and unselectable.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (activeCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                        ) {
                            Text(
                                text = "$activeCount/${draftEngines.size} Active",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("admin_engines_active_count")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                draftEngines = draftEngines.map { it.copy(enabled = true) }
                                onSetAllEnabled(true)
                            },
                            enabled = activeCount < draftEngines.size,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("admin_enable_all_engines_btn")
                        ) {
                            Text("Enable All", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                draftEngines = draftEngines.map { it.copy(enabled = false) }
                                onSetAllEnabled(false)
                            },
                            enabled = activeCount > 0,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("admin_disable_all_engines_btn")
                        ) {
                            Text("Disable All", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        items(draftEngines.indices.toList()) { idx ->
            val eng = draftEngines[idx]
            val statusDotColor = if (eng.enabled) Color(0xFF16A34A) else Color(0xFFDC2626)
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (eng.enabled) MaterialTheme.colorScheme.surface
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ),
                border = BorderStroke(
                    width = if (eng.enabled) 1.dp else 1.5.dp,
                    color = if (eng.enabled) MaterialTheme.colorScheme.outline
                    else MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_engine_card_${eng.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(statusDotColor, CircleShape)
                                        .testTag("admin_engine_status_dot_${eng.id}")
                                )
                                Text(
                                    text = eng.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (eng.enabled) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = eng.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (eng.enabled) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        if (!eng.enabled) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = "Disabled",
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                        Text(
                                            text = if (eng.enabled) "ACTIVE" else "DISABLED",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (eng.enabled) MaterialTheme.colorScheme.onSecondaryContainer
                                            else MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${eng.description} • On-device (${eng.textModelId})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = eng.enabled,
                            onCheckedChange = { enabled ->
                                draftEngines = draftEngines.toMutableList().apply { set(idx, eng.copy(enabled = enabled)) }
                                onToggleEngine(eng.id, enabled)
                            },
                            modifier = Modifier.testTag("admin_engine_toggle_${eng.id}")
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.alpha(if (eng.enabled) 1f else 0.55f)
                    ) {
                        OutlinedTextField(
                            value = eng.creditCost.toString(),
                            onValueChange = { v ->
                                val c = v.toIntOrNull() ?: 1
                                draftEngines = draftEngines.toMutableList().apply { set(idx, eng.copy(creditCost = c.coerceIn(1, 20))) }
                            },
                            enabled = eng.enabled,
                            label = { Text("Credits per Run") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(150.dp)
                        )
                    }

                    OutlinedTextField(
                        value = eng.disabledReason,
                        onValueChange = { v ->
                            draftEngines = draftEngines.toMutableList().apply { set(idx, eng.copy(disabledReason = v.take(120))) }
                        },
                        label = { Text("Disabled Message (shown when OFF)") },
                        placeholder = { Text("e.g., Scheduled maintenance • Try MSR SEO") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_engine_disabled_reason_${eng.id}")
                    )
                }
            }
        }
        item {
            if (hasUnsavedDetailChanges) {
                Text(
                    text = "You have unsaved credit cost or disabled message edits.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            Button(
                onClick = { onSave(draftEngines) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("admin_save_engines_btn")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (hasUnsavedDetailChanges) "Save Model Details*" else "Save Model Details")
            }
        }
    }
}

@Composable
private fun AdminPromoSupportTab(
    initialPromo: PromoConfig,
    initialSupport: SupportConfig,
    onSave: (PromoConfig, SupportConfig) -> Unit
) {
    var promo by remember(initialPromo) { mutableStateOf(initialPromo.copy(audience = "all")) }
    var support by remember(initialSupport) { mutableStateOf(initialSupport) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Promo Popup Banner (App Open)", style = MaterialTheme.typography.titleMedium)
                        Switch(
                            checked = promo.enabled,
                            onCheckedChange = { promo = promo.copy(enabled = it) }
                        )
                    }
                    OutlinedTextField(
                        value = promo.title,
                        onValueChange = { promo = promo.copy(title = it) },
                        label = { Text("Banner Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = promo.subtitle,
                        onValueChange = { promo = promo.copy(subtitle = it) },
                        label = { Text("Banner Subtitle") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = promo.imageUrl,
                        onValueChange = { promo = promo.copy(imageUrl = it) },
                        label = { Text("HD Image URL (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = promo.redirectUrl,
                        onValueChange = { promo = promo.copy(redirectUrl = it) },
                        label = { Text("Redirect Link URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Target Audience: All Classic Creators",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Live Help Link & Support Settings", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = support.helpUrl,
                        onValueChange = { support = support.copy(helpUrl = it) },
                        label = { Text("Help Section Link URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = support.helpLabel,
                        onValueChange = { support = support.copy(helpLabel = it) },
                        label = { Text("Help Button Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = support.supportUrl,
                        onValueChange = { support = support.copy(supportUrl = it) },
                        label = { Text("Support Page URL (Device Lock & Contact)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = support.supportLabel,
                        onValueChange = { support = support.copy(supportLabel = it) },
                        label = { Text("Support Button Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = support.supportEmail,
                        onValueChange = { support = support.copy(supportEmail = it) },
                        label = { Text("Support Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            Button(
                onClick = { onSave(promo.copy(audience = "all"), support) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Save Promo & Support Live")
            }
        }
    }
}

@Composable
private fun AdminCmsTab(
    initialCms: CmsConfig,
    onSave: (CmsConfig) -> Unit
) {
    var cms by remember(initialCms) { mutableStateOf(initialCms) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = cms.aboutUs,
                onValueChange = { cms = cms.copy(aboutUs = it) },
                label = { Text("About Us") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = cms.terms,
                onValueChange = { cms = cms.copy(terms = it) },
                label = { Text("Terms & Conditions") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = cms.privacy,
                onValueChange = { cms = cms.copy(privacy = it) },
                label = { Text("Privacy Policy") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = cms.disclaimer,
                onValueChange = { cms = cms.copy(disclaimer = it) },
                label = { Text("Disclaimer") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = cms.contactUs,
                onValueChange = { cms = cms.copy(contactUs = it) },
                label = { Text("Contact Us") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = cms.faq,
                onValueChange = { cms = cms.copy(faq = it) },
                label = { Text("FAQ") },
                minLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Button(
                onClick = { onSave(cms) },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Publish CMS Legal & FAQ Pages Live")
            }
        }
    }
}
