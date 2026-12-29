package com.example.ui.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ToolConfigManager
import com.example.data.model.ThemeMode
import com.example.ui.components.NeuSegmentItem
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuCircleIconButton
import com.example.ui.components.SkripzoNeuSegmentedBar
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import com.example.ui.theme.rememberSkripzoReducedMotion
import com.example.ui.theme.themeVisualSpec
import com.example.viewmodel.MinesafMainViewModel
import kotlinx.coroutines.delay

private enum class AccountSegment(val key: String) {
    OVERVIEW("overview"),
    PROJECTS("projects"),
    ACTIVITY("activity")
}

private val INLINE_THEME_PREVIEWS = listOf(
    ThemeMode.OBSIDIAN_GOLD to "Obsidian Gold",
    ThemeMode.NEON_NIGHT to "Neon Night",
    ThemeMode.MIDNIGHT_ROSE to "Midnight Rose"
)

@Composable
fun ProfileScreen(
    viewModel: MinesafMainViewModel,
    onOpenCreate: () -> Unit = {},
    onOpenScriptNotes: () -> Unit = {},
    onOpenPlans: () -> Unit,
    onOpenPendingReport: () -> Unit,
    onSignOut: () -> Unit,
    onAccountDeleted: () -> Unit
) {
    val context = LocalContext.current
    val reducedMotion = rememberSkripzoReducedMotion()

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val localProjects by viewModel.localProjects.collectAsStateWithLifecycle()
    val scriptNotes by viewModel.scriptNotes.collectAsStateWithLifecycle()
    val creditLogs by viewModel.creditLogs.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val supportConfig by viewModel.supportConfig.collectAsStateWithLifecycle()
    val cmsConfig by viewModel.cmsConfig.collectAsStateWithLifecycle()
    val lifetimeSpendInr by viewModel.lifetimeSpendInr.collectAsStateWithLifecycle()
    val plansConfig by viewModel.plansConfig.collectAsStateWithLifecycle()

    var activeTabKey by rememberSaveable { mutableStateOf(AccountSegment.OVERVIEW.key) }
    var showEditProfileSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showHelpHubSheet by remember { mutableStateOf(false) }
    var showSecuritySheet by remember { mutableStateOf(false) }
    var showManageSubsSheet by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val activeTab = AccountSegment.entries.firstOrNull { it.key == activeTabKey } ?: AccountSegment.OVERVIEW
    val displayName = profile?.fullName?.ifBlank { "Creator" } ?: "Creator"
    val initials = remember(displayName) {
        displayName.trim()
            .split(Regex("\\s+"))
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .take(2)
            .joinToString("")
            .ifBlank { "SK" }
    }
    val handleText = remember(profile) {
        val uid = profile?.uniqueUserId?.trim().orEmpty()
        if (uid.isNotBlank()) {
            if (uid.startsWith("@")) uid else "@$uid"
        } else {
            val emailPrefix = profile?.email?.substringBefore("@").orEmpty()
            if (emailPrefix.isNotBlank()) "@$emailPrefix" else "@skripzo_creator"
        }
    }
    val referralCode = profile?.referralCode?.trim().orEmpty().ifBlank { "SKRIPZO" }
    val planName = profile?.planName?.trim().orEmpty().ifBlank { "Free Plan" }
    val totalPaidInr = remember(lifetimeSpendInr, profile?.totalPaidInr) {
        maxOf(lifetimeSpendInr, profile?.totalPaidInr ?: 0L)
    }

    val activityCount = remember(creditLogs) {
        val thirtyDaysAgoMs = System.currentTimeMillis() - (30L * 24L * 60L * 60L * 1000L)
        creditLogs.count { log ->
            val ts = log.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            ts >= thirtyDaysAgoMs
        }
    }

    // Staggered Soft Neumorphism card entrance (35ms stagger, skipped when reducedMotion is enabled)
    val heroAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val barAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val bodyAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val footerAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            heroAlpha.snapTo(1f)
            barAlpha.snapTo(1f)
            bodyAlpha.snapTo(1f)
            footerAlpha.snapTo(1f)
        } else {
            heroAlpha.animateTo(1f, tween(200))
            delay(35)
            barAlpha.animateTo(1f, tween(200))
            delay(35)
            bodyAlpha.animateTo(1f, tween(220))
            delay(35)
            footerAlpha.animateTo(1f, tween(200))
        }
    }

    SkripzoLightSystemBarsEffect()

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.14f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 115.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Top Header: bold "Account" left (frosted pill on Festival Theme matching Content SEO Hub), circular raised Gear & Bell right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val festivalActive = com.example.ui.components.LocalGlobalFestivalThemeState.current.isFestivalActive
                Box(
                    modifier = Modifier.then(
                        if (festivalActive) {
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                        } else Modifier
                    )
                ) {
                    Text(
                        text = "Account",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        ),
                        color = SkripzoNeuTokens.InkPrimary,
                        modifier = Modifier.testTag("account_header_title")
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkripzoNeuCircleIconButton(
                        icon = Icons.Outlined.Settings,
                        contentDescription = "Audio and Preferences",
                        onClick = { showAudioSheet = true },
                        reducedMotion = reducedMotion,
                        modifier = Modifier.testTag("account_header_settings_btn")
                    )
                    SkripzoNeuCircleIconButton(
                        icon = Icons.Outlined.Notifications,
                        contentDescription = "Notifications",
                        showBadgeDot = unreadCount > 0,
                        onClick = { showNotificationsSheet = true },
                        reducedMotion = reducedMotion,
                        modifier = Modifier.testTag("account_header_notifications_btn")
                    )
                }
            }

            // 2. Profile Hero Card (extruded 24dp card matching Reference Image 2)
            SkripzoNeuCard(
                cornerRadius = 24.dp,
                darkBlurPx = 36f,
                darkOffsetYPx = 12f,
                darkAlpha = 0.48f,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = heroAlpha.value
                        translationY = (1f - heroAlpha.value) * 14f
                    }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 12.dp, top = 18.dp, bottom = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Circular avatar: custom logo > Google photoUrl > initials fallback
                        val customPhoto = profile?.customPhotoUrl.orEmpty()
                        val customBitmap = remember(customPhoto) {
                            if (customPhoto.startsWith("data:image/")) com.example.core.ProfileAvatarHelper.decodeDataUriBitmap(customPhoto) else null
                        }
                        val googlePhotoUrl = remember(profile?.userId) {
                            runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.photoUrl?.toString().orEmpty() }.getOrDefault("")
                        }
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFFDCF3EA), Color(0xFFEDF8F3))
                                    )
                                )
                                .border(1.5.dp, Color(0xFFC8E5DA), CircleShape)
                                .testTag("account_avatar_box"),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                customBitmap != null -> {
                                    androidx.compose.foundation.Image(
                                        bitmap = customBitmap.asImageBitmap(),
                                        contentDescription = "Custom profile logo",
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                customPhoto.startsWith("https://") -> {
                                    coil.compose.AsyncImage(
                                        model = customPhoto,
                                        contentDescription = "Custom profile logo",
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                googlePhotoUrl.isNotBlank() -> {
                                    coil.compose.AsyncImage(
                                        model = googlePhotoUrl,
                                        contentDescription = "Google profile photo",
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                else -> {
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontSize = 23.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = SkripzoNeuTokens.EmeraldActive
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(14.dp))

                        // Display name, @handle, and compact 1-tap copy Code pill
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.2).sp
                                ),
                                color = SkripzoNeuTokens.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = handleText,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                                color = SkripzoNeuTokens.InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val linkedPhoneText = listOfNotNull(
                                profile?.phoneNumber?.takeIf { it.isNotBlank() }
                                    ?: profile?.primaryPhone?.takeIf { it.isNotBlank() },
                                profile?.backupPhone?.takeIf { it.isNotBlank() }
                            ).distinct().joinToString(" • ")
                            if (linkedPhoneText.isNotBlank()) {
                                Text(
                                    text = linkedPhoneText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = SkripzoNeuTokens.InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SkripzoNeuTokens.RaisedPill)
                                    .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(10.dp))
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Referral Code", referralCode))
                                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                    .semantics { contentDescription = "Copy referral code $referralCode" }
                                    .testTag("account_referral_copy_pill")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Code: $referralCode",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = SkripzoNeuTokens.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    NeuCopyIcon(
                                        color = SkripzoNeuTokens.InkSecondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }

                        // Raised circular Edit pencil button
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Edit Profile" }
                                .clickable(
                                    role = Role.Button,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { showEditProfileSheet = true }
                                )
                                .testTag("account_edit_profile_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .skripzoNeuShadow(
                                        cornerRadius = 20.dp,
                                        darkBlurPx = 14f,
                                        darkOffsetXPx = 2f,
                                        darkOffsetYPx = 5f,
                                        darkAlpha = 0.45f,
                                        lightBlurPx = 10f,
                                        lightOffsetPx = 4f,
                                        lightAlpha = 0.96f
                                    )
                                    .clip(CircleShape)
                                    .background(SkripzoNeuTokens.CardSurface)
                                    .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                NeuEditSquareIcon(
                                    color = SkripzoNeuTokens.InkPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = SkripzoNeuTokens.Divider,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )

                    // Footer strip inside Hero Card: "<Current Plan> • ₹<TotalPaid> Paid" | "Upgrade →"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$planName • ₹$totalPaidInr Paid",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = SkripzoNeuTokens.InkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(
                                    role = Role.Button,
                                    onClick = onOpenPlans
                                )
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .testTag("account_upgrade_link")
                        ) {
                            Text(
                                text = "Upgrade",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = SkripzoNeuTokens.EmeraldActive
                            )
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

            // 3. Recessed 3-tab Segmented Pill Switcher (Overview | Projects | Activity (count))
            SkripzoNeuSegmentedBar(
                items = listOf(
                    NeuSegmentItem(AccountSegment.OVERVIEW.key, "Overview", "account_tab_overview"),
                    NeuSegmentItem(AccountSegment.PROJECTS.key, "Projects", "account_tab_projects"),
                    NeuSegmentItem(AccountSegment.ACTIVITY.key, "Activity ($activityCount)", "account_tab_activity")
                ),
                selectedKey = activeTabKey,
                onSelect = { activeTabKey = it },
                reducedMotion = reducedMotion,
                modifier = Modifier.graphicsLayer {
                    alpha = barAlpha.value
                    translationY = (1f - barAlpha.value) * 12f
                }
            )

            // 4. Tab Content
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    }
                },
                label = "account_tab_content",
                modifier = Modifier.graphicsLayer {
                    alpha = bodyAlpha.value
                    translationY = (1f - bodyAlpha.value) * 14f
                }
            ) { tab ->
                when (tab) {
                    AccountSegment.OVERVIEW -> {
                        AccountOverviewCard(
                            activeTheme = prefs.themeMode,
                            onOpenProjects = { activeTabKey = AccountSegment.PROJECTS.key },
                            onSelectThemeQuick = { mode ->
                                viewModel.setThemeMode(mode)
                                Toast.makeText(context, "${mode.label} applied", Toast.LENGTH_SHORT).show()
                            },
                            onOpenThemePicker = { showThemeSheet = true },
                            onOpenAudio = { showAudioSheet = true },
                            onOpenSecurity = { showSecuritySheet = true },
                            onOpenManageSubscriptions = { showManageSubsSheet = true },
                            onOpenHelp = { showHelpHubSheet = true }
                        )
                    }

                    AccountSegment.PROJECTS -> {
                        AccountProjectsTab(
                            projects = localProjects,
                            notes = scriptNotes,
                            onOpenProject = { project -> viewModel.openProjectInStudio(project) },
                            onDuplicateProject = { project -> viewModel.duplicateProject(project) },
                            onDeleteProject = { project -> viewModel.deleteProject(project) },
                            onOpenNotesEditor = onOpenScriptNotes,
                            onDuplicateNote = { note -> viewModel.duplicateScriptNote(note.id) },
                            onDeleteNote = { note -> viewModel.deleteScriptNotePermanently(note) },
                            onCreateNew = onOpenCreate,
                            onToast = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                        )
                    }

                    AccountSegment.ACTIVITY -> {
                        AccountActivityTab(
                            logs = creditLogs,
                            onDeleteLog = { log -> viewModel.deleteCreditLogItem(log) },
                            onClearAll = { viewModel.clearAllCreditLogs() }
                        )
                    }
                }
            }

            // 5. Sign Out raised button & centered red Delete Account link (shown on Overview)
            if (activeTab == AccountSegment.OVERVIEW) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .graphicsLayer {
                            alpha = footerAlpha.value
                            translationY = (1f - footerAlpha.value) * 10f
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SkripzoNeuButton(
                        onClick = { showSignOutDialog = true },
                        height = 54.dp,
                        cornerRadius = 16.dp,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.testTag("account_sign_out_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            NeuLogoutIcon(
                                color = SkripzoNeuTokens.InkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Sign Out",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = SkripzoNeuTokens.InkPrimary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                role = Role.Button,
                                onClick = { showDeleteDialog = true }
                            )
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .testTag("account_delete_link"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Delete Account",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = SkripzoNeuTokens.Danger
                        )
                    }
                }
            }
        }
    }

    // Soft Neumorphic Bottom Sheets & Dialogs
    if (showEditProfileSheet && profile != null) {
        AccountEditProfileSheet(
            profile = profile!!,
            onSave = { first, last, age, handle, yt, phone, customPhoto ->
                viewModel.saveProfileEdits(
                    firstName = first,
                    lastName = last,
                    age = age,
                    uniqueUserId = handle,
                    youtubeHandle = yt,
                    phoneNumber = phone,
                    customPhotoUrl = customPhoto
                ) {
                    showEditProfileSheet = false
                }
            },
            onDismiss = { showEditProfileSheet = false }
        )
    }

    if (showThemeSheet) {
        AccountThemePickerSheet(
            activeTheme = prefs.themeMode,
            onSelectTheme = { mode ->
                viewModel.setThemeMode(mode)
                Toast.makeText(context, "${mode.label} applied", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showThemeSheet = false }
        )
    }

    if (showAudioSheet) {
        AccountAudioVoiceSheet(
            prefs = prefs,
            onLanguageChange = { viewModel.setDefaultLanguageLock(it) },
            onSpeedChange = { viewModel.setTtsSpeed(it) },
            onMutedChange = { viewModel.setTtsMuted(it) },
            onReducedMotionChange = { viewModel.setReducedMotion(it) },
            onDismiss = { showAudioSheet = false }
        )
    }

    if (showHelpHubSheet) {
        AccountHelpSupportHubSheet(
            userEmail = profile?.email.orEmpty(),
            cmsConfig = cmsConfig,
            supportConfig = supportConfig,
            onSubmitTicket = { email, mobile, problem, cb ->
                viewModel.submitHelpSupportTicket(email, mobile, problem, cb)
            },
            onTicketSuccess = {
                showHelpHubSheet = false
                Toast.makeText(context, "Request sent. Our team will contact you soon.", Toast.LENGTH_LONG).show()
            },
            onDismiss = { showHelpHubSheet = false }
        )
    }

    if (showSecuritySheet) {
        val currentUid = profile?.userId.orEmpty()
        AccountSecuritySessionsSheet(
            uid = currentUid,
            onToast = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
            onDismiss = { showSecuritySheet = false }
        )
    }

    if (showManageSubsSheet) {
        ManageSubscriptionsSheet(
            profile = profile,
            availablePlans = plansConfig.plans,
            onOpenPlans = onOpenPlans,
            onToast = { msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() },
            onDismiss = { showManageSubsSheet = false }
        )
    }

    if (showNotificationsSheet) {
        AccountNotificationsSheet(
            notifications = notifications,
            onMarkRead = { viewModel.markNotificationRead(it) },
            onDismiss = { showNotificationsSheet = false }
        )
    }

    if (showSignOutDialog) {
        AccountSignOutDialog(
            onConfirm = {
                showSignOutDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutDialog = false }
        )
    }

    if (showDeleteDialog) {
        AccountDeleteDialog(
            onConfirmDelete = {
                showDeleteDialog = false
                viewModel.deleteAccountCompletely(onAccountDeleted)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@Composable
private fun AccountOverviewCard(
    activeTheme: ThemeMode,
    onOpenProjects: () -> Unit,
    onSelectThemeQuick: (ThemeMode) -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenManageSubscriptions: () -> Unit,
    onOpenHelp: () -> Unit
) {
    SkripzoNeuCard(
        cornerRadius = 24.dp,
        darkBlurPx = 36f,
        darkOffsetYPx = 12f,
        darkAlpha = 0.46f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {

            // Row 1: Saved Projects
            OverviewActionRow(
                icon = { NeuFolderIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(21.dp)) },
                title = "Saved Projects",
                subtitle = "Open or edit scripts",
                onClick = onOpenProjects,
                testTag = "account_row_saved_projects"
            )

            HorizontalDivider(
                color = SkripzoNeuTokens.Divider,
                modifier = Modifier.padding(horizontal = 18.dp)
            )

            // Row 2: Appearance + active emerald dot pill + compact preview chips
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = SkripzoNeuTokens.EmeraldActive),
                        onClick = onOpenThemePicker
                    )
                    .padding(vertical = 16.dp)
                    .testTag("account_row_appearance"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SkripzoNeuTokens.MintAccentSoft)
                            .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        NeuPaletteIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(21.dp))
                    }

                    Spacer(Modifier.width(14.dp))

                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Appearance",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = SkripzoNeuTokens.InkPrimary,
                            maxLines = 1
                        )
                        val activeSpec = themeVisualSpec(activeTheme)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SkripzoNeuTokens.MintAccentSoft
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(activeSpec.previewAccent)
                                )
                                Text(
                                    text = activeTheme.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = SkripzoNeuTokens.EmeraldDeep,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = SkripzoNeuTokens.InkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Full-width scrollable theme chips row with balanced left/right padding
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    INLINE_THEME_PREVIEWS.forEach { (mode, label) ->
                        val spec = themeVisualSpec(mode)
                        val isSelected = activeTheme == mode
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isSelected) SkripzoNeuTokens.MintAccentSoft else Color.White,
                            border = androidx.compose.foundation.BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.ChipBorder
                            ),
                            modifier = Modifier
                                .clickable { onSelectThemeQuick(mode) }
                                .testTag("account_quick_theme_${mode.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(spec.previewAccent)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = SkripzoNeuTokens.InkPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                color = SkripzoNeuTokens.Divider,
                modifier = Modifier.padding(horizontal = 18.dp)
            )

            // Row 3: Audio & Voice
            OverviewActionRow(
                icon = { NeuSpeakerIcon(SkripzoNeuTokens.EmeraldActive, muted = false, Modifier.size(21.dp)) },
                title = "Audio & Voice",
                subtitle = "TTS speed & language",
                onClick = onOpenAudio,
                testTag = "account_row_audio_voice"
            )

            HorizontalDivider(
                color = SkripzoNeuTokens.Divider,
                modifier = Modifier.padding(horizontal = 18.dp)
            )

            // Row 4: Security & Active Devices
            OverviewActionRow(
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.size(21.dp)
                    )
                },
                title = "Security & Active Devices",
                subtitle = "Logged-in devices & sign out others",
                onClick = onOpenSecurity,
                testTag = "account_row_security_devices"
            )

            HorizontalDivider(
                color = SkripzoNeuTokens.Divider,
                modifier = Modifier.padding(horizontal = 18.dp)
            )

            // Row 4b: Manage Subscriptions (Google Play AutoPay & Admin Gift)
            OverviewActionRow(
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.WorkspacePremium,
                        contentDescription = null,
                        tint = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.size(21.dp)
                    )
                },
                title = "Manage Subscriptions",
                subtitle = "AutoPay status, cancel & restore purchases",
                onClick = onOpenManageSubscriptions,
                testTag = "account_row_manage_subscriptions"
            )

            HorizontalDivider(
                color = SkripzoNeuTokens.Divider,
                modifier = Modifier.padding(horizontal = 18.dp)
            )

            // Row 5: Help & Support
            OverviewActionRow(
                icon = { NeuQuestionCircleIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(21.dp)) },
                title = "Help & Support",
                subtitle = "Contact, Terms & Privacy",
                onClick = onOpenHelp,
                testTag = "account_row_help_support"
            )
        }
    }
}

@Composable
private fun OverviewActionRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = SkripzoNeuTokens.EmeraldActive),
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SkripzoNeuTokens.MintAccentSoft)
                .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = SkripzoNeuTokens.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = SkripzoNeuTokens.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = SkripzoNeuTokens.InkMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}
