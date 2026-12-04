package com.example.ui.tools

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DataSaverOn
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DeviceUtils
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafGradientButton
import com.example.ui.components.MinesafSectionHeader
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafSpecularTopHighlight
import com.example.ui.theme.minesafSubtleHeaderGradient
import com.example.viewmodel.MinesafMainViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsScreen(
    viewModel: MinesafMainViewModel,
    onBack: (() -> Unit)? = null
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingCloud.collectAsStateWithLifecycle()
    val analysis by viewModel.scriptAnalysis.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isAnalyzingScript.collectAsStateWithLifecycle()
    val studio by viewModel.studioState.collectAsStateWithLifecycle()
    val brandKit by viewModel.brandKit.collectAsStateWithLifecycle()
    val adminState by viewModel.adminState.collectAsStateWithLifecycle()

    var analyzerInput by remember { mutableStateOf("") }
    var brandName by remember { mutableStateOf("") }
    var niche by remember { mutableStateOf("") }
    var primaryHex by remember { mutableStateOf("#1E3A5F") }
    var accentHex by remember { mutableStateOf("#0F766E") }
    var toneStyle by remember { mutableStateOf("Clear, authoritative, high-retention") }

    var broadcastTitle by remember { mutableStateOf("") }
    var broadcastMessage by remember { mutableStateOf("") }
    var targetPlanSegment by remember { mutableStateOf("all") }
    var broadcastCategory by remember { mutableStateOf("general") }
    var broadcastActionUrl by remember { mutableStateOf("") }

    LaunchedEffect(brandKit) {
        brandKit?.let { kit ->
            brandName = kit.brandName
            niche = kit.niche
            primaryHex = kit.primaryHex
            accentHex = kit.accentHex
            toneStyle = kit.toneStyle
        }
    }

    val isDark = LocalMinesafDarkTheme.current
    val glassInputColors = minesafGlassTextFieldColors()

    Column(modifier = Modifier.fillMaxSize()) {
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
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("tools_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = "Creator Tools & Cloud Backup",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Script Intelligence, Brand Kit & Cloud SEO Metadata Backup",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (adminState.isAdmin) {
                item {
                    MinesafCard {
                        MinesafSectionHeader(
                            title = "Admin Segmented Broadcast",
                            subtitle = "Send targeted announcements to specific plan segments",
                            icon = Icons.Outlined.Notifications,
                            iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            iconTint = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("all" to "All Users", "free" to "Free Only", "paid" to "Paid Only").forEach { (key, label) ->
                                val selected = targetPlanSegment == key
                                OutlinedButton(
                                    onClick = { targetPlanSegment = key },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = broadcastTitle,
                            onValueChange = { broadcastTitle = it },
                            label = { Text("Broadcast Title") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = glassInputColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = broadcastMessage,
                            onValueChange = { broadcastMessage = it },
                            label = { Text("Message body...") },
                            shape = RoundedCornerShape(14.dp),
                            colors = glassInputColors,
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3
                        )

                        OutlinedTextField(
                            value = broadcastActionUrl,
                            onValueChange = { broadcastActionUrl = it },
                            label = { Text("Action Link URL (optional https://...)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = glassInputColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        MinesafGradientButton(
                            text = "Send Broadcast to ${when(targetPlanSegment) { "free" -> "Free Users"; "paid" -> "Paid Users"; else -> "All Users" }}",
                            leadingIcon = Icons.Outlined.Notifications,
                            height = 50.dp,
                            onClick = {
                                if (broadcastTitle.isBlank() || broadcastMessage.isBlank()) {
                                    viewModel.showToast("Please enter a title and message.")
                                    return@MinesafGradientButton
                                }
                                viewModel.adminSendBroadcast(
                                    title = broadcastTitle,
                                    message = broadcastMessage,
                                    targetPlan = targetPlanSegment,
                                    category = broadcastCategory,
                                    actionUrl = broadcastActionUrl
                                ) {
                                    broadcastTitle = ""
                                    broadcastMessage = ""
                                    broadcastActionUrl = ""
                                }
                            },
                            modifier = Modifier.testTag("send_segmented_broadcast_button")
                        )
                    }
                }
            }

            // 1. Firebase Cloud SEO Metadata Sync
            item {
                MinesafCard {
                    MinesafSectionHeader(
                        title = "Cloud SEO Backup",
                        subtitle = "Last backup: ${DeviceUtils.formatTimestamp(prefs.lastBackupTimestamp)}",
                        icon = Icons.Outlined.CloudSync,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        trailing = {
                            Switch(
                                checked = prefs.cloudSyncEnabled,
                                onCheckedChange = { viewModel.setCloudSyncEnabled(it) },
                                modifier = Modifier.testTag("cloud_sync_switch")
                            )
                        }
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Scripts, Titles, Descriptions, Hashtags & Keywords save locally first and optionally back up to your private Firebase account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AnimatedVisibility(visible = !prefs.cloudSyncEnabled) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Cloud metadata backup is paused. Enable it to restore SEO packs across reinstalls.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.syncAllProjectsNow() },
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("sync_now_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Metadata")
                        }
                        OutlinedButton(
                            onClick = { viewModel.restoreFromCloudBackup() },
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("restore_backup_button")
                        ) {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore Backup")
                        }
                        OutlinedButton(
                            onClick = { viewModel.exportProjectsJsonBackup() },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("export_json_backup_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                    }
                }
            }

            // 2. Script Intelligence Analyzer
            item {
                MinesafCard(showTopAccentStrip = true) {
                    MinesafSectionHeader(
                        title = "Script Intelligence Analyzer",
                        subtitle = "Hook strength, clarity, estimated runtime & search intent",
                        icon = Icons.Outlined.Analytics
                    )

                    OutlinedTextField(
                        value = analyzerInput,
                        onValueChange = { analyzerInput = it },
                        placeholder = {
                            Text(
                                if (studio.scriptText.isNotBlank()) "Leave blank to analyze your current Studio script..."
                                else "Paste a script here to analyze locally..."
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        colors = glassInputColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    MinesafGradientButton(
                        text = "Analyze Script Intelligence",
                        leadingIcon = Icons.Outlined.Analytics,
                        isLoading = isAnalyzing,
                        loadingText = "Analyzing Script...",
                        height = 50.dp,
                        onClick = {
                            viewModel.analyzeCurrentScript(analyzerInput.takeIf { it.isNotBlank() })
                        },
                        modifier = Modifier.testTag("analyze_script_button")
                    )

                    analysis?.let { res ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.65f else 0.78f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MetricTile(
                                        label = "Hook",
                                        value = "${res.hookStrengthScore}/100",
                                        progress = res.hookStrengthScore / 100f,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricTile(
                                        label = "Clarity",
                                        value = "${res.clarityScore}/100",
                                        progress = res.clarityScore / 100f,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricTile(
                                        label = "Runtime",
                                        value = "${res.estimatedRuntimeSeconds}s",
                                        progress = null,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "Search Intent: ${res.searchIntent}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                res.suggestions.forEach { tip ->
                                    Text(
                                        text = "• $tip",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Creator Brand Kit
            item {
                val primarySwatch = remember(primaryHex) { parseSafeHexColor(primaryHex, Color(0xFF1E3A5F)) }
                val accentSwatch = remember(accentHex) { parseSafeHexColor(accentHex, Color(0xFF0F766E)) }

                MinesafCard(showTopAccentStrip = true) {
                    MinesafSectionHeader(
                        title = "Creator Brand Kit",
                        subtitle = "Keep titles, tone & channel voice consistent across uploads",
                        icon = Icons.Outlined.Palette
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.horizontalGradient(listOf(primarySwatch, accentSwatch)))
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = brandName.ifBlank { "Your Channel Brand" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Surface(
                                    color = Color.White.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = niche.ifBlank { "Creator Niche" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = toneStyle.ifBlank { "Clear, authoritative, high-retention" },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = brandName,
                        onValueChange = { brandName = it },
                        label = { Text("Channel / Brand Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = glassInputColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = niche,
                        onValueChange = { niche = it },
                        label = { Text("Primary Niche (e.g., Tech Reviews, Education, Finance)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = glassInputColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = primaryHex,
                            onValueChange = { primaryHex = it },
                            label = { Text("Primary Hex") },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(primarySwatch)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = glassInputColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = accentHex,
                            onValueChange = { accentHex = it },
                            label = { Text("Accent Hex") },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(accentSwatch)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = glassInputColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = toneStyle,
                        onValueChange = { toneStyle = it },
                        label = { Text("Voice & Style Guide") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = glassInputColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    MinesafGradientButton(
                        text = "Save Brand Kit",
                        leadingIcon = Icons.Outlined.Save,
                        height = 50.dp,
                        onClick = {
                            viewModel.saveBrandKit(
                                brandName = brandName,
                                niche = niche,
                                primaryHex = primaryHex,
                                accentHex = accentHex,
                                defaultPlatform = studio.selectedPlatform.label,
                                defaultOutputLanguage = studio.outputLanguage,
                                toneStyle = toneStyle
                            )
                        },
                        modifier = Modifier.testTag("save_brand_kit_button")
                    )
                }
            }

            // 4. Data & Draft Protection
            item {
                MinesafCard {
                    MinesafSectionHeader(
                        title = "Performance & Data",
                        subtitle = "Optimize mobile bandwidth & protect active drafts",
                        icon = Icons.Outlined.DataSaverOn,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Low-Data Mode", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Minimizes background sync bandwidth on mobile data",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = prefs.lowDataMode, onCheckedChange = { viewModel.setLowDataMode(it) })
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart Retry on Network Drops", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Preserves draft & lets you retry safely without losing text",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = prefs.smartRetryEnabled, onCheckedChange = { viewModel.setSmartRetryEnabled(it) })
                    }
                }
            }

            item { Spacer(Modifier.navigationBarsPadding().height(12.dp)) }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    progress: Float?,
    modifier: Modifier = Modifier
) {
    val isDark = LocalMinesafDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.72f else 0.85f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }
    }
}

private fun parseSafeHexColor(rawHex: String, fallback: Color): Color {
    return try {
        val cleaned = rawHex.trim().removePrefix("#")
        when (cleaned.length) {
            6 -> Color(("FF$cleaned").toLong(16))
            8 -> Color(cleaned.toLong(16))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
