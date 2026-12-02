package com.example.ui.studio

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatEditMessage
import com.example.data.model.EditTarget
import com.example.data.model.StudioGenerationResult
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafSectionHeader
import com.example.ui.components.MinesafTabSpec
import com.example.ui.components.MinesafUnderlineTabBar
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafBrandGradient
import com.example.viewmodel.StudioUiState

private val RESULT_TABS = listOf(
    EditTarget.TITLE,
    EditTarget.DESCRIPTION,
    EditTarget.HASHTAGS,
    EditTarget.KEYWORDS
)

/**
 * Viewport-Optimized Google / YouTube Studio Tabbed Results Pane.
 * Single unified action bar + crisp underline tabs + focused content viewport (zero long scrolling).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioResultsSection(
    result: StudioGenerationResult,
    activeTab: EditTarget,
    isTranslating: Boolean,
    onEditSetup: () -> Unit,
    onNewProject: () -> Unit,
    onSelectTab: (EditTarget) -> Unit,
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

    val resolvedTab = if (activeTab in RESULT_TABS) activeTab else EditTarget.TITLE
    val tabs = remember(result.titles.size, result.hashtags.size, result.keywords.size) {
        RESULT_TABS.map { tab ->
            val suffix = when (tab) {
                EditTarget.TITLE -> if (result.titles.isNotEmpty()) " (${result.titles.size})" else ""
                EditTarget.HASHTAGS -> if (result.hashtags.isNotEmpty()) " (${result.hashtags.size})" else ""
                EditTarget.KEYWORDS -> if (result.keywords.isNotEmpty()) " (${result.keywords.size})" else ""
                else -> ""
            }
            MinesafTabSpec(
                key = tab.name,
                label = "${tab.shortLabel}$suffix",
                testTag = "results_tab_${tab.shortLabel.lowercase()}"
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Sleek YouTube-Studio Results Control Strip (Score + Language + Pack Actions)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Verified,
                                    contentDescription = "SEO Score",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${result.qualityAlignmentScore}% SEO",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(enabled = !isTranslating, onClick = onOpenLanguageSwitch)
                                .testTag("instant_language_switch_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isTranslating) {
                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Translate,
                                        contentDescription = "Switch Language",
                                        modifier = Modifier.size(13.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = result.outputLanguage,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onEditSetup,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("results_edit_inputs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Edit Setup",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = onNewProject,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("results_new_project_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "New Project",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Copy Full Pack + Save Project inline strip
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
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("copy_full_seo_pack_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Copy Pack", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    Button(
                        onClick = onSaveToProjects,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("save_to_projects_button")
                    ) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Save Project", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outline)

        // 2. Crisp Google / YouTube Underline Output Tabs
        MinesafUnderlineTabBar(
            tabs = tabs,
            selectedKey = resolvedTab.name,
            onSelect = { key ->
                RESULT_TABS.firstOrNull { it.name == key }?.let(onSelectTab)
            }
        )

        // 3. Focused Active Tab Viewport (cleanly sized to remaining screen height)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            when (resolvedTab) {
                EditTarget.TITLE -> {
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 8.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MinesafSectionHeader(
                            title = "Titles (${result.titles.size})",
                            subtitle = "Primary topic upfront • Tap copy or edit",
                            icon = Icons.Outlined.Title,
                            trailing = {
                                IconButton(
                                    onClick = onRegenerateTitles,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("regen_titles_button")
                                ) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Titles")
                                }
                            }
                        )
                        if (result.titles.isEmpty()) {
                            EmptyResultSectionBanner(
                                label = "Titles not generated in this pack yet.",
                                buttonLabel = "Generate Titles",
                                onAction = onRegenerateTitles
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                result.titles.forEachIndexed { idx, title ->
                                    val isFav = result.favoriteTitleIndex == idx
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isFav) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                        },
                                        border = if (isFav) {
                                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                                        } else null,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.bodyMedium,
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
                                                    IconButton(onClick = { onFavoriteTitle(idx) }, modifier = Modifier.size(36.dp)) {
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
                                                        modifier = Modifier.size(36.dp)
                                                    ) {
                                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit Title", modifier = Modifier.size(17.dp))
                                                    }
                                                    IconButton(onClick = { onCopy("Title", title) }, modifier = Modifier.size(36.dp)) {
                                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Title", modifier = Modifier.size(17.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                EditTarget.DESCRIPTION -> {
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 8.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MinesafSectionHeader(
                            title = "Description",
                            subtitle = "Summary hook, takeaways & topic alignment",
                            icon = Icons.Outlined.TextFields,
                            trailing = {
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingDescDraft = result.description
                                            editingDescriptionDialog = true
                                        },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit Description", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onCopy("Description", result.description) },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy Description", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = onRegenerateDescription,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Description", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        )
                        if (result.description.isBlank()) {
                            EmptyResultSectionBanner(
                                label = "Description not generated in this pack yet.",
                                buttonLabel = "Generate Description",
                                onAction = onRegenerateDescription
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                Text(
                                    text = result.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
                        }
                    }
                }

                EditTarget.HASHTAGS -> {
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 8.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MinesafSectionHeader(
                            title = "Hashtags (${result.hashtags.size})",
                            subtitle = "Tap any tag to copy",
                            icon = Icons.Outlined.Tag,
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { onCopy("Hashtags", result.hashtags.joinToString(" ")) }) {
                                        Text("Copy All")
                                    }
                                    IconButton(onClick = onRegenerateHashtags, modifier = Modifier.size(38.dp)) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Hashtags", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        )
                        if (result.hashtags.isEmpty()) {
                            EmptyResultSectionBanner(
                                label = "Hashtags not generated in this pack yet.",
                                buttonLabel = "Generate Hashtags",
                                onAction = onRegenerateHashtags
                            )
                        } else {
                            FlowRow(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                result.hashtags.forEach { tag ->
                                    InputChip(
                                        selected = true,
                                        onClick = { onCopy("Hashtag", tag) },
                                        label = { Text(text = tag, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                }

                EditTarget.KEYWORDS,
                EditTarget.SCRIPT -> {
                    val usedChars = remember(result.keywords) { result.keywords.joinToString(", ").length }
                    MinesafCard(
                        contentPadding = 12.dp,
                        contentSpacing = 8.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MinesafSectionHeader(
                            title = "Keywords / Tags",
                            subtitle = "$usedChars / 500 chars used • Deduplicated",
                            icon = Icons.Outlined.Tag,
                            iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { onCopy("Keywords", result.keywords.joinToString(", ")) }) {
                                        Text("Copy All")
                                    }
                                    IconButton(onClick = onRegenerateKeywords, modifier = Modifier.size(38.dp)) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate Keywords", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        )

                        LinearProgressIndicator(
                            progress = { (usedChars / 500f).coerceIn(0f, 1f) },
                            color = if (usedChars > 480) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )

                        if (result.keywords.isEmpty()) {
                            EmptyResultSectionBanner(
                                label = "Keywords not generated in this pack yet.",
                                buttonLabel = "Generate Keywords",
                                onAction = onRegenerateKeywords
                            )
                        } else {
                            FlowRow(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                result.keywords.forEach { kw ->
                                    InputChip(
                                        selected = false,
                                        onClick = { onCopy("Keyword", kw) },
                                        label = { Text(text = kw, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
private fun EmptyResultSectionBanner(
    label: String,
    buttonLabel: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(42.dp)
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(buttonLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/**
 * 1. Collapsed Floating Dock directly above the docked bottom navigation bar.
 * Slim 1-line dark floating bar ("Refine with AI... ▲") so it never blocks results or overlaps toasts.
 */
@Composable
fun RefineWithAiFloatingDock(
    activeScope: EditTarget,
    onOpenSheet: () -> Unit
) {
    val dockShape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = dockShape,
            color = Color(0xFF0F172A),
            border = BorderStroke(1.dp, Color(0x40E11D48)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .shadow(6.dp, dockShape, ambientColor = Color(0x280F172A), spotColor = Color(0x280F172A))
                .clip(dockShape)
                .clickable(onClick = onOpenSheet)
                .testTag("chat_expand_toggle")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(minesafBrandGradient()),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = "Refine with AI... ▲",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = Color(0x33E11D48),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = activeScope.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFDA4AF),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.ExpandLess,
                        contentDescription = "Open Refine with AI Drawer",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * 2. Expanded "Minesaf AI Chat" Modal Bottom Sheet Drawer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefineWithAiBottomSheet(
    studio: StudioUiState,
    onSelectTarget: (EditTarget) -> Unit,
    onPromptChange: (String) -> Unit,
    onQuickChipClick: (String) -> Unit,
    onSend: () -> Unit,
    onApplyProposal: (String) -> Unit,
    onRetryMessage: (ChatEditMessage) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val isDark = LocalMinesafDarkTheme.current

    val quickActions = remember(studio.chatTarget) {
        if (studio.chatTarget == EditTarget.SCRIPT) {
            listOf("Check Hook Strength", "Recheck Keywords", "Fix Pacing", "Policy Safe Check")
        } else {
            listOf("Shorter & Punchier", "Keyword First", "Add Curiosity", "Check CTR Score")
        }
    }

    val threadBg = if (isDark) Color(0xFF131520) else Color(0xFFF8FAFC)
    val dynamicPlaceholder = if (studio.chatTarget == EditTarget.SCRIPT) {
        "Ask about your script..."
    } else {
        "Ask AI to edit ${studio.chatTarget.shortLabel}..."
    }

    LaunchedEffect(studio.chatMessages.size) {
        if (studio.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(studio.chatMessages.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: "Minesaf AI Chat" + Green "On-Device" Badge + Close (✕) Button
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(minesafBrandGradient()),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "Minesaf AI Chat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = if (isDark) Color(0x3316A34A) else Color(0xFFDCFCE7),
                        border = BorderStroke(0.75.dp, Color(0x5515803D)),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "On-Device",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color(0xFF86EFAC) else Color(0xFF15803D),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close AI Chat",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Target Scope Bar with 5 tabs: Title | Desc | Tags | Keys | Script
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EditTarget.entries.forEach { target ->
                        val selected = studio.chatTarget == target
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { onSelectTarget(target) }
                                .testTag("chat_target_${target.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = target.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // Chat Thread Container (#F8FAFC in Light Mode)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = threadBg,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 170.dp, max = 270.dp),
                    contentPadding = PaddingValues(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(studio.chatMessages, key = { it.id }) { msg ->
                        ChatDrawerMessageRow(
                            message = msg,
                            isDark = isDark,
                            isProcessing = studio.isChatProcessing,
                            onApply = { onApplyProposal(msg.id) },
                            onRetry = { onRetryMessage(msg) }
                        )
                    }
                }
            }

            // Clean 2x2 Quick-Action Chip Grid (Zero Text Truncation)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                quickActions.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { chip ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !studio.isChatProcessing) { onQuickChipClick(chip) }
                                    .testTag("chat_quick_${chip.lowercase().replace(" ", "_").replace("&", "and")}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = chip,
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Pill-Shaped Input Bar + Circular Rose Send Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = studio.chatPrompt,
                    onValueChange = onPromptChange,
                    placeholder = {
                        Text(
                            text = dynamicPlaceholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = minesafGlassTextFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gemini_chat_prompt_input")
                )

                val canSend = studio.chatPrompt.isNotBlank() && !studio.isChatProcessing
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) {
                                Brush.linearGradient(listOf(Color(0xFFE11D48), Color(0xFFBE123C)))
                            } else {
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        MaterialTheme.colorScheme.surfaceVariant
                                    )
                                )
                            }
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
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send AI Prompt",
                            tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatDrawerMessageRow(
    message: ChatEditMessage,
    isDark: Boolean,
    isProcessing: Boolean,
    onApply: () -> Unit,
    onRetry: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
    ) {
        if (message.fromUser) {
            Surface(
                shape = RoundedCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomStart = 14.dp, bottomEnd = 14.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(0.84f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "You • ${message.target.shortLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                }
            }
        } else {
            val hasPreview = message.previewBody.isNotBlank() || message.proposedItems.isNotEmpty()
            Surface(
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomStart = 14.dp, bottomEnd = 14.dp),
                color = if (isDark) Color(0xFF1D2030) else Color.White,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(0.94f)
            ) {
                Column(
                    modifier = Modifier.padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Minesaf AI • ${message.target.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (message.applied) {
                            Text(
                                text = "✓ Applied",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF15803D)
                            )
                        }
                    }

                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (hasPreview) {
                        val previewCardBg = if (isDark) Color(0xFF16241F) else Color(0xFFF0FDF4)
                        val previewBorder = if (isDark) Color(0x4522C55E) else Color(0x5516A34A)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = previewCardBg,
                            border = BorderStroke(0.85.dp, previewBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (message.previewHeadline.isNotBlank()) {
                                    Text(
                                        text = message.previewHeadline,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) Color(0xFF86EFAC) else Color(0xFF166534)
                                    )
                                }
                                if (message.previewBody.isNotBlank()) {
                                    Text(
                                        text = message.previewBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onApply,
                                        enabled = !message.applied && message.proposedItems.isNotEmpty() && !isProcessing,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF16A34A),
                                            contentColor = Color.White,
                                            disabledContainerColor = Color(0xFF16A34A).copy(alpha = 0.45f),
                                            disabledContentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(9.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .weight(0.92f)
                                            .height(42.dp)
                                            .testTag("chat_apply_button_${message.id}")
                                    ) {
                                        Text(
                                            text = if (message.applied) "✓ Applied" else "✓ Apply",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = onRetry,
                                        enabled = !isProcessing,
                                        shape = RoundedCornerShape(9.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .weight(1.08f)
                                            .height(42.dp)
                                            .testTag("chat_retry_button_${message.id}")
                                    ) {
                                        Text(
                                            text = "↻ Retry / Recheck",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
