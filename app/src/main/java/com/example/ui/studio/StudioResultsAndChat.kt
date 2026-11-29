package com.example.ui.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EditTarget
import com.example.data.model.StudioGenerationResult
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafSectionHeader
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafBrandGradient
import com.example.ui.theme.minesafGlassBorderBrush
import com.example.ui.theme.minesafSpecularTopHighlight
import com.example.viewmodel.StudioUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioResultsSection(
    result: StudioGenerationResult,
    isTranslating: Boolean,
    onOpenLanguageSwitch: () -> Unit,
    onCopy: (String, String) -> Unit,
    onEditTitle: (Int, String) -> Unit,
    onFavoriteTitle: (Int) -> Unit,
    onEditDescription: (String) -> Unit,
    onRemoveHashtag: (String) -> Unit,
    onAddKeyword: (String) -> Unit,
    onRemoveKeyword: (String) -> Unit,
    onSaveToProjects: () -> Unit,
    onRegenerateTitles: () -> Unit,
    onRegenerateDescription: () -> Unit,
    onRegenerateHashtags: () -> Unit,
    onRegenerateKeywords: () -> Unit
) {
    var editingTitleIndex by remember { mutableStateOf<Int?>(null) }
    var editingTitleDraft by remember { mutableStateOf("") }
    var editingDescriptionDialog by remember { mutableStateOf(false) }
    var editingDescDraft by remember { mutableStateOf("") }
    var newKeywordInput by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. Step 4 of 4 — SEO Quality Score + Instant Language Switch + Quick Pack Actions
        MinesafCard(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.38f),
            contentPadding = 14.dp,
            contentSpacing = 10.dp,
            showTopAccentStrip = true
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "Step 4 of 4",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Verified,
                            contentDescription = "SEO Quality Verified",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "SEO Score: ${result.qualityAlignmentScore}%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1
                        )
                    }
                }

                val isDarkPill = LocalMinesafDarkTheme.current
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, minesafGlassBorderBrush(isDarkPill)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(enabled = !isTranslating, onClick = onOpenLanguageSwitch)
                        .testTag("instant_language_switch_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isTranslating) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Translate,
                                contentDescription = "Switch Language",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = result.outputLanguage,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (result.seoSyncNote.isNotBlank()) {
                Text(
                    text = result.seoSyncNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val fullPack = buildString {
                            if (result.titles.isNotEmpty()) {
                                appendLine("TITLES:")
                                result.titles.forEachIndexed { idx, t -> appendLine("${idx + 1}. $t") }
                                appendLine()
                            }
                            if (result.description.isNotBlank()) {
                                appendLine("DESCRIPTION:")
                                appendLine(result.description)
                                appendLine()
                            }
                            if (result.hashtags.isNotEmpty()) {
                                appendLine("HASHTAGS:")
                                appendLine(result.hashtags.joinToString(" "))
                                appendLine()
                            }
                            if (result.keywords.isNotEmpty()) {
                                appendLine("KEYWORDS:")
                                appendLine(result.keywords.joinToString(", "))
                            }
                        }.trim()
                        onCopy("Full SEO Pack", fullPack)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_full_seo_pack_button")
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Copy Full Pack", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onSaveToProjects,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_to_projects_button")
                ) {
                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Save Project", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 2. Titles Card
        if (result.titles.isNotEmpty()) {
            MinesafCard {
                MinesafSectionHeader(
                    title = "Titles (${result.titles.size})",
                    subtitle = "Primary topic upfront • Zero clickbait spam",
                    icon = Icons.Outlined.Title,
                    trailing = {
                        IconButton(
                            onClick = onRegenerateTitles,
                            modifier = Modifier.testTag("regen_titles_button")
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Titles")
                        }
                    }
                )

                val isDarkTitleCard = LocalMinesafDarkTheme.current
                result.titles.forEachIndexed { idx, title ->
                    val isFav = result.favoriteTitleIndex == idx
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isFav) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDarkTitleCard) 0.65f else 0.78f)
                        },
                        border = if (isFav) {
                            BorderStroke(0.85.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.50f))
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${title.length} chars",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (title.length > 70) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                )
                                Row {
                                    IconButton(onClick = { onFavoriteTitle(idx) }, modifier = Modifier.size(40.dp)) {
                                        Icon(
                                            if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                            contentDescription = "Favorite Title",
                                            tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingTitleIndex = idx
                                            editingTitleDraft = title
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit Title", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onCopy("Title", title) }, modifier = Modifier.size(40.dp)) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Title", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Description Card
        if (result.description.isNotBlank()) {
            MinesafCard {
                MinesafSectionHeader(
                    title = "Description",
                    subtitle = "Summary hook, key takeaways & clean topic tags",
                    icon = Icons.Outlined.TextFields,
                    trailing = {
                        Row {
                            IconButton(onClick = {
                                editingDescDraft = result.description
                                editingDescriptionDialog = true
                            }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit Description")
                            }
                            IconButton(onClick = { onCopy("Description", result.description) }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Description")
                            }
                            IconButton(onClick = onRegenerateDescription) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Description")
                            }
                        }
                    }
                )
                Text(
                    text = result.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 4. Hashtags Card
        if (result.hashtags.isNotEmpty()) {
            MinesafCard {
                MinesafSectionHeader(
                    title = "Hashtags (${result.hashtags.size})",
                    subtitle = "Topic & platform aligned • Tap chip to copy",
                    icon = Icons.Outlined.Tag,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onCopy("Hashtags", result.hashtags.joinToString(" ")) }) {
                                Text("Copy All")
                            }
                            IconButton(onClick = onRegenerateHashtags) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Hashtags")
                            }
                        }
                    }
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    result.hashtags.forEach { tag ->
                        InputChip(
                            selected = true,
                            onClick = { onCopy("Hashtag", tag) },
                            label = {
                                Text(
                                    text = tag,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Remove $tag",
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onRemoveHashtag(tag) }
                                )
                            }
                        )
                    }
                }
            }
        }

        // 5. Keywords / Tags Card with Live 500-char Budget Meter
        if (result.keywords.isNotEmpty()) {
            val usedChars = remember(result.keywords) { result.keywords.joinToString(", ").length }
            MinesafCard {
                MinesafSectionHeader(
                    title = "Keywords / Long-Tail Tags",
                    subtitle = "$usedChars / 500 chars used • Deduplicated",
                    icon = Icons.Outlined.Tag,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onCopy("Keywords", result.keywords.joinToString(", ")) }) {
                                Text("Copy All")
                            }
                            IconButton(onClick = onRegenerateKeywords) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Keywords")
                            }
                        }
                    }
                )

                LinearProgressIndicator(
                    progress = { (usedChars / 500f).coerceIn(0f, 1f) },
                    color = if (usedChars > 480) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    result.keywords.forEach { kw ->
                        InputChip(
                            selected = false,
                            onClick = { onCopy("Keyword", kw) },
                            label = {
                                Text(
                                    text = kw,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Remove $kw",
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onRemoveKeyword(kw) }
                                )
                            }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newKeywordInput,
                        onValueChange = { newKeywordInput = it },
                        placeholder = { Text("Add custom search keyword...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = minesafGlassTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (newKeywordInput.isNotBlank()) {
                                onAddKeyword(newKeywordInput)
                                newKeywordInput = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add Keyword", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    editingTitleIndex?.let { idx ->
        AlertDialog(
            onDismissRequest = { editingTitleIndex = null },
            title = { Text("Edit Title") },
            text = {
                OutlinedTextField(
                    value = editingTitleDraft,
                    onValueChange = { editingTitleDraft = it },
                    label = { Text("Title (${editingTitleDraft.length} chars)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onEditTitle(idx, editingTitleDraft.trim())
                    editingTitleIndex = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingTitleIndex = null }) { Text("Cancel") }
            }
        )
    }

    if (editingDescriptionDialog) {
        AlertDialog(
            onDismissRequest = { editingDescriptionDialog = false },
            title = { Text("Edit Description") },
            text = {
                OutlinedTextField(
                    value = editingDescDraft,
                    onValueChange = { editingDescDraft = it },
                    minLines = 5,
                    maxLines = 10,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onEditDescription(editingDescDraft.trim())
                    editingDescriptionDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingDescriptionDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun GeminiEditChatBar(
    studio: StudioUiState,
    onSelectTarget: (EditTarget) -> Unit,
    onToggleExpand: () -> Unit,
    onPromptChange: (String) -> Unit,
    onQuickChipClick: (String) -> Unit,
    onSend: () -> Unit
) {
    val quickPrompts = remember(studio.chatTarget) {
        when (studio.chatTarget) {
            EditTarget.TITLE -> listOf("Shorter & punchier", "Put main keyword first", "Add clear value hook")
            EditTarget.DESCRIPTION -> listOf("Add chapter timestamps", "Tighter opening 2 lines", "Clean subscribe CTA")
            EditTarget.HASHTAGS -> listOf("More niche discovery tags", "Focus on Shorts reach")
            EditTarget.KEYWORDS -> listOf("High-intent long-tail tags", "Remove broad duplicates")
        }
    }

    val isDarkChat = LocalMinesafDarkTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDarkChat) Color(0xCC0A101E) else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
            .navigationBarsPadding()
            .padding(bottom = 58.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.85.dp)
                .background(minesafSpecularTopHighlight(isDarkChat))
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleExpand)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(minesafBrandGradient()),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = "Local SEO Refinement Bar",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "On-Device",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleExpand,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("chat_expand_toggle")
                    ) {
                        Icon(
                            if (studio.chatExpanded) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                            contentDescription = "Toggle SEO Editor"
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EditTarget.entries.forEach { target ->
                        FilterChip(
                            selected = studio.chatTarget == target,
                            onClick = { onSelectTarget(target) },
                            label = {
                                Text(
                                    text = target.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("chat_target_${target.name.lowercase()}")
                        )
                    }
                }

                AnimatedVisibility(visible = studio.chatExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (studio.chatMessages.isNotEmpty()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 170.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(studio.chatMessages, key = { it.id }) { msg ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (msg.fromUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.fillMaxWidth(0.86f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "${if (msg.fromUser) "You" else "Minesaf AI"} • ${msg.target.label}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (msg.fromUser) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = msg.text,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (msg.fromUser) Color.White else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickPrompts.forEach { chip ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable(enabled = !studio.isChatProcessing) { onQuickChipClick(chip) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            chip,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = studio.chatPrompt,
                        onValueChange = onPromptChange,
                        placeholder = { Text("Refine ${studio.chatTarget.label.lowercase()}...", maxLines = 1) },
                        maxLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        colors = minesafGlassTextFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gemini_chat_prompt_input")
                    )

                    val canSend = studio.chatPrompt.isNotBlank() && !studio.isChatProcessing
                    val sendGradient = minesafBrandGradient()
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) sendGradient else Brush.linearGradient(
                                    listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
                                )
                            )
                            .clickable(enabled = canSend, onClick = onSend)
                            .testTag("gemini_chat_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (studio.isChatProcessing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Apply Refinement",
                                tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
        }
    }
}
