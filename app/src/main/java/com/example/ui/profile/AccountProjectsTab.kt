package com.example.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.SkripzoTtsManager
import com.example.data.local.ProjectEntity
import com.example.data.local.ScriptNoteEntity
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ProjectsFilter(val label: String) {
    ALL("All"),
    SCRIPTS("Scripts"),
    NOTES("Notes"),
    DRAFTS("Drafts")
}

private sealed class AccountLibraryItem(
    val id: String,
    val title: String,
    val body: String,
    val updatedAt: Long,
    val formatBadge: String,
    val scanStatus: String,
    val language: String
) {
    class ScriptItem(val entity: ProjectEntity) : AccountLibraryItem(
        id = "proj_${entity.id}",
        title = entity.projectTitle.ifBlank { "Untitled Script" },
        body = entity.descriptionText.ifBlank { entity.scriptText },
        updatedAt = entity.updatedAtMillis,
        formatBadge = entity.platform.ifBlank { "Script" },
        scanStatus = when {
            entity.qualityNote.contains("self-verif", ignoreCase = true) -> "Self-Verified"
            entity.qualityNote.contains("fix", ignoreCase = true) -> "Fixed"
            entity.qualityScore >= 70 -> "Verified"
            else -> "Self-Verified"
        },
        language = entity.outputLanguage.ifBlank { "Hinglish" }
    )

    class NoteItem(val entity: ScriptNoteEntity) : AccountLibraryItem(
        id = "note_${entity.id}",
        title = entity.title.ifBlank { "Untitled Note" },
        body = entity.body,
        updatedAt = entity.updatedAtMillis,
        formatBadge = entity.tagLabel.ifBlank { "Note" },
        scanStatus = if (entity.archived) "Draft" else "Verified",
        language = "Hinglish"
    )
}

@Composable
internal fun AccountProjectsTab(
    projects: List<ProjectEntity>,
    notes: List<ScriptNoteEntity>,
    onOpenProject: (ProjectEntity) -> Unit,
    onDuplicateProject: (ProjectEntity) -> Unit,
    onDeleteProject: (ProjectEntity) -> Unit,
    onOpenNotesEditor: () -> Unit,
    onDuplicateNote: (ScriptNoteEntity) -> Unit,
    onDeleteNote: (ScriptNoteEntity) -> Unit,
    onCreateNew: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ProjectsFilter.ALL) }
    val activeTtsKey by SkripzoTtsManager.activeUtteranceKey.collectAsStateWithLifecycle()
    val isSpeaking by SkripzoTtsManager.isSpeaking.collectAsStateWithLifecycle()
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

    val items = remember(projects, notes, query, filter) {
        val merged = buildList {
            if (filter == ProjectsFilter.ALL || filter == ProjectsFilter.SCRIPTS) {
                projects.filter { filter != ProjectsFilter.DRAFTS && it.qualityScore >= 0 }
                    .forEach { add(AccountLibraryItem.ScriptItem(it)) }
            } else if (filter == ProjectsFilter.DRAFTS) {
                projects.filter { it.qualityScore < 70 || it.descriptionText.isBlank() }
                    .forEach { add(AccountLibraryItem.ScriptItem(it)) }
            }

            if (filter == ProjectsFilter.ALL || filter == ProjectsFilter.NOTES) {
                notes.filter { !it.archived }.forEach { add(AccountLibraryItem.NoteItem(it)) }
            } else if (filter == ProjectsFilter.DRAFTS) {
                notes.filter { it.archived || it.body.length < 40 }.forEach { add(AccountLibraryItem.NoteItem(it)) }
            }
        }
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) {
            merged.sortedByDescending { it.updatedAt }
        } else {
            merged.filter {
                it.title.lowercase(Locale.ROOT).contains(q) ||
                    it.body.lowercase(Locale.ROOT).contains(q) ||
                    it.formatBadge.lowercase(Locale.ROOT).contains(q)
            }.sortedByDescending { it.updatedAt }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Recessed Soft Neumorphic Search Input
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SkripzoNeuTokens.RecessedTrack)
                .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Search projects",
                    tint = SkripzoNeuTokens.InkMuted,
                    modifier = Modifier.size(20.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search scripts, notes, drafts...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SkripzoNeuTokens.InkMuted
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = SkripzoNeuTokens.InkPrimary),
                        cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                        modifier = Modifier.fillMaxWidth().testTag("account_projects_search_input")
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { query = "" },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear search",
                            tint = SkripzoNeuTokens.InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Filter Chips: All | Scripts | Notes | Drafts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProjectsFilter.entries.forEach { chip ->
                val selected = filter == chip
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.CardSurface,
                    border = BorderStroke(
                        1.dp,
                        if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.Divider
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { filter = chip }
                        .testTag("account_projects_filter_${chip.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = chip.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else SkripzoNeuTokens.InkSecondary
                        )
                    }
                }
            }
        }

        if (items.isEmpty()) {
            SkripzoNeuCard(cornerRadius = 24.dp, darkBlurPx = 28f, darkOffsetYPx = 10f, darkAlpha = 0.40f) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SkripzoNeuTokens.MintAccentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        NeuFolderIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(24.dp))
                    }
                    Text(
                        text = if (query.isNotBlank()) "No matching items" else "No saved projects yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = SkripzoNeuTokens.InkPrimary
                    )
                    Text(
                        text = if (query.isNotBlank()) {
                            "Try another keyword or switch filters."
                        } else {
                            "Create your first script or note to see it organized here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SkripzoNeuTokens.InkSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    SkripzoNeuButton(
                        onClick = onCreateNew,
                        isAccent = true,
                        height = 48.dp,
                        modifier = Modifier.testTag("account_empty_create_cta")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Create New Script",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        } else {
            items.forEach { item ->
                val isReadingThis = isSpeaking && activeTtsKey == item.id
                SkripzoNeuCard(cornerRadius = 22.dp, darkBlurPx = 26f, darkOffsetYPx = 10f, darkAlpha = 0.40f) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = SkripzoNeuTokens.InkPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = dateFmt.format(Date(item.updatedAt)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkripzoNeuTokens.InkMuted
                                )
                            }
                            ScanIqStatusPill(status = item.scanStatus)
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SkripzoNeuTokens.MintAccentSoft
                            ) {
                                Text(
                                    text = item.formatBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SkripzoNeuTokens.EmeraldDeep,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (item.body.isNotBlank()) {
                                Text(
                                    text = item.body.replace("\n", " "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkripzoNeuTokens.InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        HorizontalDivider(color = SkripzoNeuTokens.Divider)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProjectActionChip(
                                label = "Open",
                                highlight = true,
                                onClick = {
                                    when (item) {
                                        is AccountLibraryItem.ScriptItem -> onOpenProject(item.entity)
                                        is AccountLibraryItem.NoteItem -> onOpenNotesEditor()
                                    }
                                }
                            )
                            ProjectActionChip(
                                label = "Edit",
                                onClick = {
                                    when (item) {
                                        is AccountLibraryItem.ScriptItem -> onOpenProject(item.entity)
                                        is AccountLibraryItem.NoteItem -> onOpenNotesEditor()
                                    }
                                }
                            )
                            ProjectActionChip(
                                label = "Duplicate",
                                onClick = {
                                    when (item) {
                                        is AccountLibraryItem.ScriptItem -> onDuplicateProject(item.entity)
                                        is AccountLibraryItem.NoteItem -> onDuplicateNote(item.entity)
                                    }
                                    onToast("Duplicated")
                                }
                            )
                            ProjectActionChip(
                                label = if (isReadingThis) "Mute" else "Listen",
                                leadingIcon = {
                                    NeuSpeakerIcon(
                                        color = if (isReadingThis) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkSecondary,
                                        muted = isReadingThis,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                onClick = {
                                    val spokenText = item.body.ifBlank { item.title }
                                    SkripzoTtsManager.toggleSpeak(
                                        context = context,
                                        utteranceKey = item.id,
                                        text = spokenText,
                                        languageLabel = item.language,
                                        isPublicSeoField = false,
                                        selfVerified = true,
                                        onBlockedByScanIq = { verdict -> onToast(verdict.message) },
                                        onStatusMessage = onToast
                                    )
                                }
                            )
                            IconButton(
                                onClick = {
                                    when (item) {
                                        is AccountLibraryItem.ScriptItem -> onDeleteProject(item.entity)
                                        is AccountLibraryItem.NoteItem -> onDeleteNote(item.entity)
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Delete item",
                                    tint = SkripzoNeuTokens.Danger,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanIqStatusPill(status: String) {
    val (bg, ink) = when (status) {
        "Verified" -> SkripzoNeuTokens.MintAccentSoft to SkripzoNeuTokens.EmeraldDeep
        "Fixed" -> SkripzoNeuTokens.InfoBg to SkripzoNeuTokens.InfoInk
        else -> SkripzoNeuTokens.WarningBg to SkripzoNeuTokens.WarningInk
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            fontWeight = FontWeight.SemiBold,
            color = ink,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ProjectActionChip(
    label: String,
    highlight: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlight) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.RaisedPill,
        border = BorderStroke(
            1.dp,
            if (highlight) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.Divider
        ),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            leadingIcon?.invoke()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (highlight) Color.White else SkripzoNeuTokens.InkPrimary,
                maxLines = 1
            )
        }
    }
}
