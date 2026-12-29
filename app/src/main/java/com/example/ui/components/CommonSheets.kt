package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.core.DeviceUtils
import com.example.data.model.CmsConfig
import com.example.data.model.PromoConfig
import com.example.data.model.SUPPORTED_LANGUAGES
import com.example.data.model.SubscriptionPlanConfig
import com.example.data.model.SupportConfig
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile

enum class LegalSupportTab(val label: String) {
    ABOUT("About"),
    TERMS("Terms"),
    PRIVACY("Privacy"),
    REFUND("Refund Policy"),
    DISCLAIMER("Disclaimer"),
    SUPPORT("Support"),
    FAQ("FAQ")
}

@Composable
fun PromoPopupDialog(
    promo: PromoConfig,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        val isDark = com.example.ui.theme.LocalMinesafDarkTheme.current
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = com.example.ui.theme.minesafGlassSheetColor(isDark)),
            border = BorderStroke(1.dp, com.example.ui.theme.minesafGlassBorderBrush(isDark = isDark, highlighted = true)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth().height(168.dp)) {
                    if (promo.imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = promo.imageUrl,
                            contentDescription = promo.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(168.dp)
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.img_promo_default_1795108935230),
                            contentDescription = promo.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(168.dp)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(48.dp)
                            .testTag("promo_close_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xB80B0F17)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Close Promo",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = promo.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (promo.subtitle.isNotBlank()) {
                        Text(
                            text = promo.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    MinesafGradientButton(
                        text = promo.actionLabel.ifBlank { "Learn More" },
                        leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                        height = 48.dp,
                        onClick = {
                            if (promo.redirectUrl.isNotBlank()) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(promo.redirectUrl)))
                                }
                            }
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalAndSupportBottomSheet(
    initialTab: LegalSupportTab,
    cmsConfig: CmsConfig,
    supportConfig: SupportConfig,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    val activeBody = when (activeTab) {
        LegalSupportTab.ABOUT -> cmsConfig.aboutUs
        LegalSupportTab.TERMS -> cmsConfig.terms
        LegalSupportTab.PRIVACY -> cmsConfig.privacy
        LegalSupportTab.REFUND -> cmsConfig.refundPolicy
        LegalSupportTab.DISCLAIMER -> cmsConfig.disclaimer
        LegalSupportTab.SUPPORT -> cmsConfig.contactUs
        LegalSupportTab.FAQ -> cmsConfig.faq
    }

    SkripzoFloatingModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Help, Legal & Customer Care",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "SKRIPZO • A minesaf.in Studio • ${supportConfig.supportEmail.ifBlank { "support@minesaf.in" }}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LegalSupportTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("legal_tab_${tab.name.lowercase()}")
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 340.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = activeTab.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = activeBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val url = supportConfig.supportUrl.ifBlank { "https://minesaf.in/support" }
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(supportConfig.supportLabel.ifBlank { "Visit Support Center" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Close")
                }
            }
            SkripzoBrandingMicroFooter(
                text = SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "legal_support_micro_footer"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileBottomSheet(
    profile: UserProfile,
    onSave: (firstName: String, lastName: String, age: Int, uniqueUserId: String, youtubeHandle: String) -> Unit,
    onDismiss: () -> Unit
) {
    var firstName by remember(profile) { mutableStateOf(profile.firstName) }
    var lastName by remember(profile) { mutableStateOf(profile.lastName) }
    var ageText by remember(profile) { mutableStateOf(profile.age.toString()) }
    var uniqueUserId by remember(profile) { mutableStateOf(profile.uniqueUserId) }
    var youtubeHandle by remember(profile) { mutableStateOf(profile.youtubeHandle) }

    SkripzoFloatingModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Edit Creator Profile",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    label = {
                        Text(
                            text = "First Name",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("edit_first_name_input")
                )
                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = {
                        Text(
                            text = "Last Name",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("edit_last_name_input")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 3) ageText = it },
                    label = { Text("Age") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.width(92.dp)
                )
                OutlinedTextField(
                    value = uniqueUserId,
                    onValueChange = { uniqueUserId = it },
                    label = { Text("Unique User ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("edit_unique_user_id_input")
                )
            }
            OutlinedTextField(
                value = youtubeHandle,
                onValueChange = { youtubeHandle = it },
                label = { Text("YouTube Channel Handle") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("edit_youtube_handle_input")
            )
            Spacer(Modifier.height(4.dp))
            MinesafGradientButton(
                text = "Save Changes",
                height = 50.dp,
                onClick = {
                    onSave(
                        firstName.trim(),
                        lastName.trim(),
                        (ageText.toIntOrNull() ?: 18).coerceIn(13, 120),
                        uniqueUserId.trim(),
                        youtubeHandle.trim()
                    )
                },
                modifier = Modifier.testTag("save_profile_changes_button")
            )
            SkripzoBrandingMicroFooter(
                text = SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "edit_profile_micro_footer"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePickerBottomSheet(
    title: String,
    selectedLanguage: String,
    includeAutoDetect: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    subtitle: String? = null
) {
    var query by remember { mutableStateOf("") }
    val baseList = remember(includeAutoDetect) {
        if (includeAutoDetect) listOf("Auto-Detect") + SUPPORTED_LANGUAGES else SUPPORTED_LANGUAGES
    }
    val filtered = remember(query, baseList) {
        if (query.isBlank()) baseList else baseList.filter { it.contains(query, ignoreCase = true) }
    }
    val resolvedSubtitle = subtitle ?: if (includeAutoDetect) {
        "Detect or choose script language"
    } else {
        "Language for titles, tags & SEO pack"
    }

    SkripzoFloatingModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            // Header row: globe icon badge | title + subtitle | circular close (X)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(0xFFEAF7F1))
                        .border(1.dp, Color(0xFFCCE4DA), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    com.example.ui.studio.SeoGlobeIcon(
                        color = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SkripzoNeuTokens.InkPrimary
                    )
                    Text(
                        text = resolvedSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = SkripzoNeuTokens.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .skripzoNeuShadow(cornerRadius = 19.dp, darkBlurPx = 10f, darkOffsetYPx = 3f, darkAlpha = 0.30f)
                        .clip(CircleShape)
                        .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                        .border(1.dp, Color(0xFFDCEAE4), CircleShape)
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .semantics { contentDescription = "Close $title" }
                        .testTag("language_sheet_close_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = null,
                        tint = SkripzoNeuTokens.InkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Recessed "Search language..." input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(com.example.ui.components.SkripzoNeuTokens.Canvas)
                    .border(1.dp, Color(0xFFCDE0D8), RoundedCornerShape(12.dp))
                    .padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = SkripzoNeuTokens.InkMuted,
                    modifier = Modifier.size(19.dp)
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search language...",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = SkripzoNeuTokens.InkMuted
                        )
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = SkripzoNeuTokens.InkPrimary,
                            fontSize = 14.sp
                        ),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(SkripzoNeuTokens.EmeraldActive),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("language_sheet_search_input")
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 360.dp)
            ) {
                items(filtered) { lang ->
                    val isSelected = lang == selectedLanguage
                    val displayLabel = if (lang == "Auto-Detect") "Auto-Detect (Recommended)" else lang
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) Color(0xFFE6F6EE) else Color.Transparent)
                            .clickable(role = Role.RadioButton) {
                                onSelect(lang)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("language_option_${lang.lowercase().replace(" ", "_")}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isSelected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkPrimary
                        )
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(21.dp)
                                    .clip(CircleShape)
                                    .background(SkripzoNeuTokens.EmeraldActive),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            SkripzoBrandingMicroFooter(
                text = SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                includeTopDivider = true,
                tag = "language_picker_micro_footer"
            )
        }
    }
}

@Composable
fun CmsReaderDialog(
    title: String,
    body: String,
    supportUrl: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = com.example.ui.theme.LocalMinesafDarkTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = com.example.ui.theme.minesafGlassSheetColor(isDark),
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!supportUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(supportUrl)))
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Visit Support Center")
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsBottomSheet(
    notifications: List<UserNotification>,
    onMarkRead: (UserNotification) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    SkripzoFloatingModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Notifications & Updates",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }

            if (notifications.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No notifications yet. Live announcements, subscription updates, and referral payout alerts will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(notifications, key = { "${it.isBroadcast}_${it.id}" }) { item ->
                        val isUnread = !item.isBroadcast && !item.read
                        Surface(
                            color = if (isUnread) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isUnread) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onMarkRead(item) }
                                .testTag("notification_item_${item.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (isUnread) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                        Text(
                                            text = item.title.ifBlank { "Minesaf Update" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (item.isBroadcast) "ALL" else item.category.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = item.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val ts = item.createdAt?.toDate()?.time ?: 0L
                                if (ts > 0L) {
                                    Text(
                                        text = DeviceUtils.formatTimestamp(ts),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                    )
                                }
                                val url = item.actionUrl.trim()
                                if (url.startsWith("https://") || url.startsWith("http://")) {
                                    OutlinedButton(
                                        onClick = {
                                            onMarkRead(item)
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        Text("Open Link")
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            SkripzoBrandingMicroFooter(
                text = SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "notifications_micro_footer"
            )
        }
    }
}

@Composable
fun PendingSubscriptionReportDialog(
    plans: List<SubscriptionPlanConfig>,
    gstPercent: Int,
    isSubmitting: Boolean,
    defaultSubscriptionId: String = "",
    defaultPaymentReference: String = "",
    defaultPaymentStatus: String = "pending",
    submittedReport: com.example.data.model.PendingSubscriptionReport? = null,
    submitErrorMessage: String? = null,
    onSubmit: (
        plan: SubscriptionPlanConfig,
        amountPaidInr: Int,
        paymentReference: String,
        whatsappNumber: String,
        issueNote: String,
        subscriptionId: String,
        paymentStatus: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val availablePlans = remember(plans) { plans }
    if (availablePlans.isEmpty()) {
        onDismiss()
        return
    }
    var selectedPlan by remember(availablePlans) { mutableStateOf(availablePlans.first()) }
    var amountPaidText by remember(selectedPlan, gstPercent) {
        mutableStateOf(selectedPlan.totalWithGstInr(gstPercent).toString())
    }
    var paymentStatus by remember(defaultPaymentStatus) {
        mutableStateOf(if (defaultPaymentStatus.equals("failed", ignoreCase = true)) "failed" else "pending")
    }
    var subscriptionIdInput by remember(defaultSubscriptionId) { mutableStateOf(defaultSubscriptionId) }
    var paymentRef by remember(defaultPaymentReference) { mutableStateOf(defaultPaymentReference) }
    var whatsappNumber by remember { mutableStateOf("") }
    var issueNote by remember { mutableStateOf("") }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val whatsappErrorReason = remember(whatsappNumber) {
        com.example.data.model.validateReportWhatsappNumber(whatsappNumber)
    }
    val isWhatsappValid = whatsappErrorReason == null
    val showWhatsappError = (attemptedSubmit || whatsappNumber.isNotBlank()) && !isWhatsappValid

    fun triggerSubmit() {
        attemptedSubmit = true
        if (!isWhatsappValid) return
        val amt = amountPaidText.toIntOrNull()?.takeIf { it > 0 } ?: selectedPlan.totalWithGstInr(gstPercent)
        val statusLabel = if (paymentStatus == "failed") "Failed" else "Pending"
        val normalizedWhatsapp = com.example.data.model.normalizeReportWhatsappNumber(whatsappNumber)
        val cleanNote = issueNote.trim().ifBlank {
            "$statusLabel subscription payment reported by user (WhatsApp: $normalizedWhatsapp)."
        }
        onSubmit(
            selectedPlan,
            amt,
            paymentRef.trim(),
            normalizedWhatsapp,
            cleanNote,
            subscriptionIdInput.trim(),
            paymentStatus
        )
    }

    if (submittedReport != null) {
        val reportRefCode = remember(submittedReport.id) {
            "#${submittedReport.id.take(10).uppercase()}"
        }
        val paymentStatusLabel = if (submittedReport.paymentStatus.equals("failed", ignoreCase = true)) {
            "Failed Payment"
        } else {
            "Pending Payment"
        }
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "Report Submitted",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .testTag("pending_report_submitted_confirmation_card"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Your subscription payment report has been saved and sent to the Admin Panel. Our team will verify your payment and reach out on WhatsApp.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Reference: $reportRefCode • Status: Pending Admin Review",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Payment Status: $paymentStatusLabel",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Plan & Amount: ${submittedReport.planName} • ${DeviceUtils.formatInr(submittedReport.amountPaidInr)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "WhatsApp Contact: ${submittedReport.whatsappNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            if (submittedReport.paymentReference.isNotBlank() && submittedReport.paymentReference != "Not provided") {
                                Text(
                                    text = "UTR / Payment Ref: ${submittedReport.paymentReference}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            if (submittedReport.subscriptionId.isNotBlank()) {
                                Text(
                                    text = "Subscription ID: ${submittedReport.subscriptionId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("pending_report_done_button")
                ) {
                    Text("Done")
                }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report Failed / Pending Subscription", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Select whether your payment is Pending or Failed, choose your plan, and enter your WhatsApp Number (mandatory) so Admin can verify and activate your subscription.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Payment Status Selector (Pending / Failed)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Payment Status:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FilterChip(
                        selected = paymentStatus == "pending",
                        onClick = { paymentStatus = "pending" },
                        label = { Text("Pending") },
                        modifier = Modifier.testTag("pending_report_status_pending")
                    )
                    FilterChip(
                        selected = paymentStatus == "failed",
                        onClick = { paymentStatus = "failed" },
                        label = { Text("Failed") },
                        modifier = Modifier.testTag("pending_report_status_failed")
                    )
                }

                // Plan Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availablePlans.forEach { plan ->
                        FilterChip(
                            selected = selectedPlan.id == plan.id,
                            onClick = {
                                selectedPlan = plan
                                amountPaidText = plan.totalWithGstInr(gstPercent).toString()
                            },
                            label = {
                                Text(
                                    text = "${DeviceUtils.formatInr(plan.priceInr)} • ${plan.name}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("pending_report_plan_${plan.id}")
                        )
                    }
                }

                OutlinedTextField(
                    value = whatsappNumber,
                    onValueChange = { input ->
                        if (input.length <= 20 && input.all { it.isDigit() || it == '+' || it == ' ' || it == '-' || it == '(' || it == ')' }) {
                            whatsappNumber = input
                        }
                    },
                    label = { Text("WhatsApp Number * (Required)") },
                    placeholder = { Text("+91 98765 43210") },
                    singleLine = true,
                    isError = showWhatsappError,
                    supportingText = {
                        Text(
                            text = when {
                                isWhatsappValid ->
                                    "✓ Valid WhatsApp number (${com.example.data.model.normalizeReportWhatsappNumber(whatsappNumber)})"
                                showWhatsappError ->
                                    whatsappErrorReason ?: "Enter a valid 10–15 digit WhatsApp number."
                                else ->
                                    "Mandatory: Enter your 10–15 digit WhatsApp number so Admin can contact you."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isWhatsappValid -> MaterialTheme.colorScheme.primary
                                showWhatsappError -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.testTag("pending_report_whatsapp_validation_text")
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_report_whatsapp_input")
                )

                OutlinedTextField(
                    value = amountPaidText,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 6) amountPaidText = it },
                    label = { Text("Amount Paid (₹ incl. GST)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_report_amount_input")
                )

                OutlinedTextField(
                    value = paymentRef,
                    onValueChange = { paymentRef = it.trim().take(80) },
                    label = { Text("Google Play Order ID / Reference (Optional)") },
                    placeholder = { Text("GPA.xxxx-xxxx-xxxx-xxxxx if available") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_report_ref_input")
                )

                OutlinedTextField(
                    value = subscriptionIdInput,
                    onValueChange = { subscriptionIdInput = it.trim().take(48) },
                    label = { Text("Subscription ID (Optional)") },
                    placeholder = { Text("Optional reference") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_report_sub_id_input")
                )

                OutlinedTextField(
                    value = issueNote,
                    onValueChange = { issueNote = it.take(300) },
                    label = { Text("Issue Note (Optional)") },
                    placeholder = { Text("Amount debited via UPI / payment failed after approval...") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_report_note_input")
                )

                if (!submitErrorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pending_report_submit_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ReportProblem,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = submitErrorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { triggerSubmit() },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("pending_report_retry_button")
                            ) {
                                Text("Retry", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { triggerSubmit() },
                enabled = !isSubmitting,
                modifier = Modifier.testTag("submit_pending_report_button")
            ) {
                Text(if (isSubmitting) "Submitting..." else "Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}


