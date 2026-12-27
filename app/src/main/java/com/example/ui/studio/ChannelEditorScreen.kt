package com.example.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CreatorChannelEntity
import com.example.data.local.CustomChannelLink
import com.example.ui.components.SKRIPZO_FLOATING_NAV_SCROLL_CLEARANCE
import com.example.ui.components.SKRIPZO_FOOTER_BRANDING
import com.example.ui.components.SkripzoBrandingMicroFooter
import com.example.ui.components.SkripzoFloatingModalBottomSheet
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow

/**
 * Validates and normalizes a custom channel link (auto-prefixing `https://` if missing).
 * Returns Pair(normalizedLink, errorMessage).
 */
internal fun validateAndNormalizeCustomLink(
    rawTitle: String,
    rawUrl: String
): Pair<CustomChannelLink?, String?> {
    val cleanTitle = rawTitle.trim().take(48)
    val trimmedUrl = rawUrl.trim()
    if (cleanTitle.isBlank()) return null to "Enter a Link Title."
    if (trimmedUrl.isBlank()) return null to "Enter a link URL."
    val withScheme = if (
        trimmedUrl.startsWith("https://", ignoreCase = true) ||
        trimmedUrl.startsWith("http://", ignoreCase = true)
    ) {
        trimmedUrl
    } else {
        "https://$trimmedUrl"
    }
    if (withScheme.contains(" ") || !withScheme.substringAfter("://").contains(".")) {
        return null to "Enter a valid URL (e.g. https://minesaf.in)."
    }
    return CustomChannelLink(label = cleanTitle, url = withScheme.take(240)) to null
}

/**
 * Redesigned Add / Edit Channel screen in Mint Breeze • Light Soft Neumorphism.
 * Strictly routed through MaterialTheme.colorScheme / SkripzoNeuTokens with:
 * - Single high-contrast top-right Save pill (no bottom button colliding with floating nav)
 * - 120.dp bottom scroll clearance + navigationBarsPadding + imePadding
 * - Saved custom links list + inline Add Custom Link box + auto-save failsafe on main Save
 * - Vertically stacked Creative Personality & Hashtags fields
 */
@Composable
fun ChannelEditorScreen(
    editingChannel: CreatorChannelEntity?,
    onBack: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        youtubeUrl: String,
        facebookUrl: String,
        instagramUrl: String,
        xUrl: String,
        telegramUrl: String,
        customLinks: List<CustomChannelLink>,
        nicheKeywords: String,
        commonHashtags: String,
        defaultDescriptionSnippet: String
    ) -> Unit,
    onDelete: (String) -> Unit,
    onToast: (String) -> Unit
) {
    SkripzoLightSystemBarsEffect()
    BackHandler(onBack = onBack)

    val scheme = MaterialTheme.colorScheme

    var name by rememberSaveable(editingChannel?.id) { mutableStateOf(editingChannel?.name.orEmpty()) }
    var youtube by rememberSaveable(editingChannel?.id) { mutableStateOf(editingChannel?.youtubeUrl.orEmpty()) }
    var facebook by rememberSaveable(editingChannel?.id) { mutableStateOf(editingChannel?.facebookUrl.orEmpty()) }
    var instagram by rememberSaveable(editingChannel?.id) { mutableStateOf(editingChannel?.instagramUrl.orEmpty()) }
    var xHandle by rememberSaveable(editingChannel?.id) { mutableStateOf(editingChannel?.xUrl.orEmpty()) }
    var telegram by rememberSaveable(editingChannel?.id) { mutableStateOf(editingChannel?.telegramUrl.orEmpty()) }
    var nicheKeywords by rememberSaveable(editingChannel?.id) { mutableStateOf(editingChannel?.nicheKeywords.orEmpty()) }
    var commonHashtags by rememberSaveable(editingChannel?.id) { mutableStateOf(editingChannel?.commonHashtags.orEmpty()) }
    var snippet by rememberSaveable(editingChannel?.id) { mutableStateOf(editingChannel?.defaultDescriptionSnippet.orEmpty()) }

    val customLinks = remember(editingChannel?.id) {
        mutableStateListOf<CustomChannelLink>().apply {
            addAll(editingChannel?.parseCustomLinks().orEmpty().filter { it.url.isNotBlank() })
        }
    }

    // Inline Custom Link Draft Box state
    var showCustomLinkComposer by rememberSaveable(editingChannel?.id) { mutableStateOf(false) }
    var draftLinkTitle by rememberSaveable(editingChannel?.id) { mutableStateOf("") }
    var draftLinkUrl by rememberSaveable(editingChannel?.id) { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val isEditMode = editingChannel != null
    val canSaveChannel = name.trim().isNotBlank()
    val canSaveDraftLink = draftLinkTitle.trim().isNotBlank() && draftLinkUrl.trim().isNotBlank()

    val commitDraftLink: (Boolean) -> Boolean = { showFeedback ->
        val (normalized, error) = validateAndNormalizeCustomLink(draftLinkTitle, draftLinkUrl)
        if (normalized == null) {
            if (showFeedback && error != null) onToast(error)
            false
        } else {
            customLinks.add(normalized)
            draftLinkTitle = ""
            draftLinkUrl = ""
            showCustomLinkComposer = false
            if (showFeedback) onToast("Link saved: ${normalized.label}")
            true
        }
    }

    val triggerSave: () -> Unit = saveLabel@{
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            onToast("Channel Name is required.")
        } else {
            // Auto-Save Failsafe: commit any pending custom link typed inside the open inline box
            val linksToSave = customLinks.toMutableList()
            val hasPendingDraft = showCustomLinkComposer &&
                (draftLinkTitle.isNotBlank() || draftLinkUrl.isNotBlank())
            if (hasPendingDraft) {
                val (normalized, err) = validateAndNormalizeCustomLink(draftLinkTitle, draftLinkUrl)
                if (normalized == null) {
                    onToast(err ?: "Complete or cancel your pending custom link before saving.")
                    return@saveLabel
                }
                linksToSave.add(normalized)
                customLinks.add(normalized)
                draftLinkTitle = ""
                draftLinkUrl = ""
                showCustomLinkComposer = false
            }

            onSave(
                editingChannel?.id,
                cleanName,
                youtube.trim(),
                facebook.trim(),
                instagram.trim(),
                xHandle.trim(),
                telegram.trim(),
                linksToSave.filter { it.url.isNotBlank() },
                nicheKeywords.trim(),
                commonHashtags.trim(),
                snippet.trim()
            )
        }
    }

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.12f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .imePadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            // Top Header: circular Back | centered title | single high-contrast Save pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(42.dp)
                        .skripzoNeuShadow(cornerRadius = 21.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.36f)
                        .clip(CircleShape)
                        .background(SkripzoNeuTokens.CardSurface)
                        .border(1.dp, SkripzoNeuTokens.Divider, CircleShape)
                        .semantics { contentDescription = "Back" }
                        .clickable(role = Role.Button, onClick = onBack)
                        .testTag("channel_editor_back_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = SkripzoNeuTokens.InkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(8.dp))

                Text(
                    text = if (isEditMode) "Edit Channel" else "Add Channel",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SkripzoNeuTokens.InkPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (canSaveChannel) scheme.primary else scheme.surfaceContainerHigh,
                    border = if (canSaveChannel) null else BorderStroke(1.dp, scheme.outlineVariant),
                    shadowElevation = if (canSaveChannel) 4.dp else 0.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(
                            role = Role.Button,
                            onClick = triggerSave
                        )
                        .testTag("channel_editor_header_save_btn")
                ) {
                    Text(
                        text = "Save",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (canSaveChannel) scheme.onPrimary else scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Scrollable form with 120.dp bottom clearance above floating nav bar and keyboard
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = SKRIPZO_FLOATING_NAV_SCROLL_CLEARANCE),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Card 1 — Channel Name * with Required pill badge
                SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 24f, darkOffsetYPx = 7f, darkAlpha = 0.34f) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Channel Name ",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = SkripzoNeuTokens.InkPrimary
                                )
                                Text(
                                    text = "*",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = scheme.primary
                                )
                            }
                            FieldBadgePill(text = "Required", isAccent = true)
                        }

                        ChannelRecessedField(
                            value = name,
                            onValueChange = { name = it.take(60) },
                            placeholder = "e.g. Tech With Sakib",
                            minHeight = 48.dp,
                            modifier = Modifier.testTag("channel_name_input")
                        )
                    }
                }

                // Card 2 — Social & Media Links + Saved Custom Links + Inline Add Box
                SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 24f, darkOffsetYPx = 7f, darkAlpha = 0.34f) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Social & Media Links",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = SkripzoNeuTokens.InkPrimary
                                )
                                Text(
                                    text = "Auto-attached cleanly to descriptions",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = SkripzoNeuTokens.InkMuted
                                )
                            }
                            FieldBadgePill(text = "Optional", isAccent = false)
                        }

                        SocialLinkRow(
                            value = youtube,
                            onValueChange = { youtube = it.take(200) },
                            placeholder = "youtube.com/@yourhandle",
                            leading = { SocialYouTubeBadge() },
                            testTag = "channel_yt_input"
                        )
                        SocialLinkRow(
                            value = facebook,
                            onValueChange = { facebook = it.take(200) },
                            placeholder = "facebook.com/yourpage",
                            leading = { SocialFacebookBadge() },
                            testTag = "channel_fb_input"
                        )
                        SocialLinkRow(
                            value = instagram,
                            onValueChange = { instagram = it.take(200) },
                            placeholder = "instagram.com/yourhandle",
                            leading = { SocialInstagramBadge() },
                            testTag = "channel_ig_input"
                        )
                        SocialLinkRow(
                            value = xHandle,
                            onValueChange = { xHandle = it.take(200) },
                            placeholder = "x.com/yourhandle",
                            leading = { SocialXBadge() },
                            testTag = "channel_x_input"
                        )
                        SocialLinkRow(
                            value = telegram,
                            onValueChange = { telegram = it.take(200) },
                            placeholder = "t.me/yourchannel",
                            leading = { SocialTelegramBadge() },
                            testTag = "channel_tg_input"
                        )

                        // Saved Custom Links List
                        if (customLinks.isNotEmpty()) {
                            HorizontalDivider(
                                color = SkripzoNeuTokens.Divider,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                            Text(
                                text = "Custom Links (${customLinks.size})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = SkripzoNeuTokens.InkSecondary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                customLinks.forEachIndexed { idx, linkItem ->
                                    SavedCustomLinkRow(
                                        link = linkItem,
                                        onRemove = {
                                            customLinks.removeAt(idx)
                                            onToast("Removed link: ${linkItem.label}")
                                        },
                                        testTag = "saved_custom_link_$idx"
                                    )
                                }
                            }
                        }

                        // Inline Add Custom Link Composer Box
                        AnimatedVisibility(
                            visible = showCustomLinkComposer,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = scheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_link_inline_box")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "New Custom Link",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = SkripzoNeuTokens.InkPrimary
                                    )
                                    ChannelRecessedField(
                                        value = draftLinkTitle,
                                        onValueChange = { draftLinkTitle = it.take(48) },
                                        placeholder = "Link Title (e.g. Portfolio, WhatsApp Group)",
                                        modifier = Modifier.testTag("custom_link_title_input")
                                    )
                                    ChannelRecessedField(
                                        value = draftLinkUrl,
                                        onValueChange = { draftLinkUrl = it.take(240) },
                                        placeholder = "https://... URL",
                                        keyboardType = KeyboardType.Uri,
                                        modifier = Modifier.testTag("custom_link_url_input")
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = {
                                                draftLinkTitle = ""
                                                draftLinkUrl = ""
                                                showCustomLinkComposer = false
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("custom_link_cancel_btn")
                                        ) {
                                            Text(
                                                text = "Cancel",
                                                color = SkripzoNeuTokens.InkSecondary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (canSaveDraftLink) scheme.primary else scheme.surfaceContainerHigh,
                                            border = if (canSaveDraftLink) null else BorderStroke(1.dp, scheme.outlineVariant),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clickable(role = Role.Button) {
                                                    commitDraftLink(true)
                                                }
                                                .testTag("custom_link_save_btn")
                                        ) {
                                            Text(
                                                text = "Save Link",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = if (canSaveDraftLink) scheme.onPrimary else scheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Dashed "+ Add Custom Link" button
                        val dashColor = scheme.primary.copy(alpha = 0.65f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(scheme.primaryContainer.copy(alpha = 0.55f))
                                .drawBehind {
                                    drawRoundRect(
                                        color = dashColor,
                                        cornerRadius = CornerRadius(13.dp.toPx(), 13.dp.toPx()),
                                        style = Stroke(
                                            width = 1.2.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                        )
                                    )
                                }
                                .clickable(role = Role.Button) {
                                    showCustomLinkComposer = true
                                }
                                .testTag("channel_add_custom_link_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Add Custom Link",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = scheme.primary
                                )
                            }
                        }
                    }
                }

                // Card 3 — Creative Personality & Hashtags (Stacked Vertically)
                SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 24f, darkOffsetYPx = 7f, darkAlpha = 0.34f) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Creative Personality & Hashtags",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = SkripzoNeuTokens.InkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            FieldBadgePill(text = "Optional", isAccent = false)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Niche / Keywords",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = SkripzoNeuTokens.InkSecondary
                            )
                            ChannelRecessedField(
                                value = nicheKeywords,
                                onValueChange = { nicheKeywords = it.take(240) },
                                placeholder = "e.g. Crisp, Hinglish, Tech",
                                minHeight = 46.dp,
                                modifier = Modifier.testTag("channel_keywords_input")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Common Hashtags",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = SkripzoNeuTokens.InkSecondary
                            )
                            ChannelRecessedField(
                                value = commonHashtags,
                                onValueChange = { commonHashtags = it.take(240) },
                                placeholder = "e.g. #skripzo #tech",
                                minHeight = 46.dp,
                                modifier = Modifier.testTag("channel_hashtags_input")
                            )
                        }
                    }
                }

                // Card 4 — Default Description Snippet (Optional, minHeight = 110.dp)
                SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 24f, darkOffsetYPx = 7f, darkAlpha = 0.34f) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Default Description Snippet",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = SkripzoNeuTokens.InkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            FieldBadgePill(text = "Optional", isAccent = false)
                        }

                        ChannelRecessedField(
                            value = snippet,
                            onValueChange = { snippet = it.take(600) },
                            placeholder = "Bio, disclaimers, or standard footer text...",
                            singleLine = false,
                            minHeight = 110.dp,
                            modifier = Modifier.testTag("channel_snippet_input")
                        )
                    }
                }

                if (isEditMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { showDeleteConfirm = true }
                            .testTag("channel_delete_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Delete Channel",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = scheme.error
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && editingChannel != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = SkripzoNeuTokens.CardSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Delete Channel?",
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.InkPrimary
                )
            },
            text = {
                Text(
                    text = "Remove \"${editingChannel.name}\" from your saved channels? Existing projects won't be affected.",
                    color = SkripzoNeuTokens.InkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(editingChannel.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.error),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Delete", color = scheme.onError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = SkripzoNeuTokens.InkSecondary)
                }
            }
        )
    }
}

@Composable
private fun FieldBadgePill(
    text: String,
    isAccent: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isAccent) scheme.primaryContainer else scheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (isAccent) scheme.primary.copy(alpha = 0.25f) else scheme.outlineVariant
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (isAccent) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SavedCustomLinkRow(
    link: CustomChannelLink,
    onRemove: () -> Unit,
    testTag: String
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(scheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Link,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = link.label.ifBlank { "Custom Link" },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SkripzoNeuTokens.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = link.url,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = SkripzoNeuTokens.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("${testTag}_remove_btn")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Remove ${link.label}",
                    tint = SkripzoNeuTokens.InkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Clean Channel Manager bottom sheet opened by the compact gear button in Content SEO Hub.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelManagerSheet(
    channels: List<CreatorChannelEntity>,
    selectedChannelId: String,
    onSelectChannel: (String) -> Unit,
    onEditChannel: (CreatorChannelEntity) -> Unit,
    onAddChannel: () -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    SkripzoFloatingModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Channel Manager",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SkripzoNeuTokens.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Saved links, tone & hashtags auto-apply to AI SEO.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = SkripzoNeuTokens.InkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(SkripzoNeuTokens.CardSurface)
                        .semantics { contentDescription = "Close Channel Manager" }
                        .clickable(onClick = onDismiss),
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

            if (channels.isEmpty()) {
                SkripzoNeuCard(cornerRadius = 18.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No channels added yet",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = SkripzoNeuTokens.InkPrimary
                        )
                        Text(
                            text = "Add a channel to auto-attach links, niche keywords, and hashtags.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkripzoNeuTokens.InkSecondary
                        )
                    }
                }
            } else {
                SkripzoNeuCard(
                    cornerRadius = 20.dp,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        channels.forEachIndexed { idx, ch ->
                            val isSelected = ch.id == selectedChannelId
                            val summary = buildString {
                                if (ch.nicheKeywords.isNotBlank()) append(ch.nicheKeywords.take(36))
                                val linkCount = listOf(ch.youtubeUrl, ch.facebookUrl, ch.instagramUrl, ch.xUrl, ch.telegramUrl)
                                    .count { it.isNotBlank() } + ch.parseCustomLinks().count { it.url.isNotBlank() }
                                if (linkCount > 0) {
                                    if (isNotEmpty()) append(" • ")
                                    append("$linkCount link${if (linkCount == 1) "" else "s"}")
                                }
                            }.ifBlank { "Tap edit to add links & hashtags" }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectChannel(ch.id)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) scheme.primary else scheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Active",
                                            tint = scheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(
                                            text = ch.name.take(1).uppercase(),
                                            fontWeight = FontWeight.Bold,
                                            color = scheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = SkripzoNeuTokens.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = summary,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = SkripzoNeuTokens.InkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = scheme.primaryContainer,
                                    border = BorderStroke(1.dp, SkripzoNeuTokens.MintRing),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            onDismiss()
                                            onEditChannel(ch)
                                        }
                                        .testTag("channel_manager_edit_${ch.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        SeoEditPencilIcon(
                                            color = scheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Edit",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = scheme.primary
                                        )
                                    }
                                }
                            }
                            if (idx < channels.lastIndex) {
                                HorizontalDivider(
                                    color = SkripzoNeuTokens.Divider,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }

            SkripzoNeuButton(
                onClick = {
                    onDismiss()
                    onAddChannel()
                },
                isAccent = true,
                height = 50.dp,
                cornerRadius = 14.dp,
                modifier = Modifier.testTag("channel_manager_add_btn")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Add New Channel",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onPrimary
                    )
                }
            }
            SkripzoBrandingMicroFooter(
                text = SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "channel_manager_micro_footer"
            )
        }
    }
}

@Composable
private fun SocialLinkRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leading: @Composable () -> Unit,
    testTag: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.surfaceContainerLow)
            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        leading()
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                    color = SkripzoNeuTokens.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                textStyle = TextStyle(color = SkripzoNeuTokens.InkPrimary, fontSize = 13.5.sp),
                cursorBrush = SolidColor(scheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            )
        }
    }
}

@Composable
private fun ChannelRecessedField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minHeight: androidx.compose.ui.unit.Dp = 44.dp,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.surfaceContainerLow)
            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                color = SkripzoNeuTokens.InkMuted,
                maxLines = if (singleLine) 1 else 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(
                color = SkripzoNeuTokens.InkPrimary,
                fontSize = 13.5.sp,
                lineHeight = 19.sp
            ),
            cursorBrush = SolidColor(scheme.primary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
