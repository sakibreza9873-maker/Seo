package com.example.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ScriptNoteEntity
import com.example.ui.components.LocalGlobalFestivalThemeState
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NotesListScope(val label: String) {
    ACTIVE("Active"),
    PINNED("Pinned"),
    VAULT("Vault"),
    TRASH("Trash")
}

@Composable
internal fun ScriptNotesListPane(
    notes: List<ScriptNoteEntity>,
    extrasRefreshKey: Int,
    unreadNotificationCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    onCreateNewNote: () -> Unit,
    onCreateVoiceNote: () -> Unit = onCreateNewNote,
    onOpenNote: (ScriptNoteEntity) -> Unit,
    onTogglePin: (String, Boolean) -> Unit,
    onRestoreFromTrash: (ScriptNoteEntity) -> Unit,
    onDeleteNotePermanently: (ScriptNoteEntity) -> Unit,
    onSendToTeleprompter: (String, String, String) -> Unit,
    onToast: (String) -> Unit,
    onClose: () -> Unit
) {
    SkripzoLightSystemBarsEffect()
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val festivalActive = LocalGlobalFestivalThemeState.current.isFestivalActive
    val extrasStore = remember(context) { NoteExtrasStore(context) }
    var localRefresh by remember { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var visibleNoteCount by remember { mutableIntStateOf(25) }
    var scopeFilter by rememberSaveable { mutableStateOf(NotesListScope.ACTIVE) }
    var vaultUnlocked by rememberSaveable { mutableStateOf(false) }
    var showVaultPinDialog by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(300L)
            debouncedQuery = searchQuery.trim()
        }
    }

    LaunchedEffect(scopeFilter, debouncedQuery) {
        visibleNoteCount = 25
    }

    val extrasById = remember(notes, extrasRefreshKey, localRefresh) {
        notes.associate { it.id to extrasStore.get(it.id) }
    }

    val filteredNotes = remember(notes, extrasById, debouncedQuery, scopeFilter) {
        val q = debouncedQuery.trim().lowercase(Locale.ROOT)
        notes.filter { note ->
            val extra = extrasById[note.id] ?: NoteExtraMetadata()
            val matchesScope = when (scopeFilter) {
                NotesListScope.ACTIVE -> !extra.inTrash && !extra.inVault && !note.archived
                NotesListScope.PINNED -> !extra.inTrash && !extra.inVault && note.pinned
                NotesListScope.VAULT -> !extra.inTrash && extra.inVault
                NotesListScope.TRASH -> extra.inTrash || note.archived
            }
            val matchesQuery = q.isEmpty() ||
                note.title.lowercase(Locale.ROOT).contains(q) ||
                note.body.lowercase(Locale.ROOT).contains(q) ||
                note.tagLabel.lowercase(Locale.ROOT).contains(q)
            matchesScope && matchesQuery
        }.sortedWith(compareByDescending<ScriptNoteEntity> { it.pinned }.thenByDescending { it.updatedAtMillis })
    }

    val scopeCounts = remember(notes, extrasById) {
        mapOf(
            NotesListScope.ACTIVE to notes.count { n ->
                val e = extrasById[n.id] ?: NoteExtraMetadata()
                !e.inTrash && !e.inVault && !n.archived
            },
            NotesListScope.PINNED to notes.count { n ->
                val e = extrasById[n.id] ?: NoteExtraMetadata()
                !e.inTrash && !e.inVault && n.pinned
            },
            NotesListScope.VAULT to notes.count { n ->
                val e = extrasById[n.id] ?: NoteExtraMetadata()
                !e.inTrash && e.inVault
            },
            NotesListScope.TRASH to notes.count { n ->
                val e = extrasById[n.id] ?: NoteExtraMetadata()
                e.inTrash || n.archived
            }
        )
    }

    SkripzoNeuCanvasBackground(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .widthIn(max = 600.dp)
                    .align(Alignment.TopCenter)
            ) {
                // Frosted-White Header Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .skripzoNeuShadow(cornerRadius = 22.dp, darkBlurPx = 14f, darkOffsetYPx = 4f, darkAlpha = 0.20f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(scheme.surface.copy(alpha = if (festivalActive) 0.90f else 0.96f))
                        .border(1.dp, SkripzoNeuTokens.Divider.copy(alpha = 0.9f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(SkripzoNeuTokens.CardSurface)
                            .border(1.dp, SkripzoNeuTokens.Divider, CircleShape)
                            .clickable(role = Role.Button, onClick = onClose)
                            .testTag("notes_list_back_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        NoteBackArrowIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Script Notes",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SkripzoNeuTokens.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${scopeCounts[NotesListScope.ACTIVE] ?: 0} active • ${notes.size} total",
                            fontSize = 11.sp,
                            color = SkripzoNeuTokens.InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    // Circular Notification Bell Icon
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(SkripzoNeuTokens.CardSurface)
                            .border(1.dp, SkripzoNeuTokens.Divider, CircleShape)
                            .clickable(role = Role.Button, onClick = onOpenNotifications)
                            .testTag("notes_notifications_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Notifications",
                            tint = SkripzoNeuTokens.InkPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                        if (unreadNotificationCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 7.dp, end = 8.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(SkripzoNeuTokens.Danger)
                                    .border(1.dp, SkripzoNeuTokens.CardSurface, CircleShape)
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 38.dp)
                            .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 14f, darkOffsetYPx = 4f, darkAlpha = 0.24f, lightAlpha = 0f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Brush.horizontalGradient(listOf(SkripzoNeuTokens.EmeraldActive, Color(0xFF10B981))))
                            .clickable(role = Role.Button, onClick = onCreateNewNote)
                            .testTag("notes_new_btn")
                            .padding(horizontal = 13.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+ New", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, softWrap = false)
                    }
                }

                // Search Bar (clean rounded white pill)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .heightIn(min = 46.dp)
                        .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 10f, darkOffsetYPx = 3f, darkAlpha = 0.14f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(scheme.surface.copy(alpha = if (festivalActive) 0.94f else 1f))
                        .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(999.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search scripts, hooks, tags...",
                                fontSize = 13.sp,
                                color = SkripzoNeuTokens.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.5.sp, color = SkripzoNeuTokens.InkPrimary),
                            cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notes_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { searchQuery = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            NoteCloseIcon(SkripzoNeuTokens.InkSecondary, Modifier.size(13.dp))
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // All 4 Filter Chips cleanly on ONE row with ZERO clipping at ~360dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NotesListScope.entries.forEach { scope ->
                        val selected = scopeFilter == scope
                        val count = scopeCounts[scope] ?: 0
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 36.dp)
                                .skripzoNeuShadow(
                                    cornerRadius = 999.dp,
                                    darkBlurPx = if (selected) 10f else 6f,
                                    darkOffsetYPx = if (selected) 3f else 2f,
                                    darkAlpha = if (selected) 0.20f else 0.12f
                                )
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (selected) SkripzoNeuTokens.MintAccentSoft
                                    else scheme.surface.copy(alpha = if (festivalActive) 0.92f else 1f)
                                )
                                .border(
                                    1.dp,
                                    if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.Divider,
                                    RoundedCornerShape(999.dp)
                                )
                                .clickable(role = Role.Button) {
                                    if (scope == NotesListScope.VAULT && !vaultUnlocked) {
                                        showVaultPinDialog = true
                                    } else {
                                        scopeFilter = scope
                                    }
                                }
                                .testTag("notes_scope_${scope.name.lowercase(Locale.ROOT)}")
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (scope == NotesListScope.VAULT) {
                                    NoteLockIcon(
                                        color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkSecondary,
                                        modifier = Modifier.size(10.5.dp)
                                    )
                                    Spacer(Modifier.width(2.5.dp))
                                } else if (scope == NotesListScope.TRASH) {
                                    NoteTrashIcon(
                                        color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkSecondary,
                                        modifier = Modifier.size(10.5.dp)
                                    )
                                    Spacer(Modifier.width(2.5.dp))
                                }
                                Text(
                                    text = "${scope.label} ($count)",
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (filteredNotes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 72.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .skripzoNeuShadow(cornerRadius = 22.dp, darkBlurPx = 18f, darkOffsetYPx = 6f, darkAlpha = 0.22f)
                                .clip(RoundedCornerShape(22.dp))
                                .background(scheme.surface.copy(alpha = if (festivalActive) 0.94f else 1f))
                                .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(22.dp))
                                .padding(horizontal = 22.dp, vertical = 26.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(SkripzoNeuTokens.MintAccentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                when (scopeFilter) {
                                    NotesListScope.VAULT -> NoteLockIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(25.dp))
                                    NotesListScope.TRASH -> NoteTrashIcon(SkripzoNeuTokens.InkSecondary, Modifier.size(25.dp))
                                    else -> NoteDocLinesIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(25.dp))
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = when (scopeFilter) {
                                    NotesListScope.ACTIVE -> "No script notes yet"
                                    NotesListScope.PINNED -> "No pinned scripts"
                                    NotesListScope.VAULT -> "Private Vault is empty"
                                    NotesListScope.TRASH -> "Trash is clean"
                                },
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkripzoNeuTokens.InkPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = when (scopeFilter) {
                                    NotesListScope.ACTIVE -> "Tap + New to draft a script, hook, or creator note with voice dictation."
                                    NotesListScope.PINNED -> "Pin important notes from the editor header to keep them handy."
                                    NotesListScope.VAULT -> "Move sensitive scripts here via the editor menu (⋮)."
                                    NotesListScope.TRASH -> "Deleted notes appear here so you can restore them anytime."
                                },
                                fontSize = 13.sp,
                                color = SkripzoNeuTokens.InkSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp
                            )
                            if (scopeFilter == NotesListScope.ACTIVE) {
                                Spacer(Modifier.height(18.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Brush.horizontalGradient(listOf(SkripzoNeuTokens.EmeraldActive, Color(0xFF10B981))))
                                            .clickable(role = Role.Button, onClick = onCreateNewNote)
                                            .testTag("notes_empty_write_btn")
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "+ Write Note",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(SkripzoNeuTokens.MintAccentSoft)
                                            .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                                            .clickable(role = Role.Button, onClick = onCreateVoiceNote)
                                            .testTag("notes_empty_voice_btn")
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            NoteMicIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(14.dp))
                                            Text(
                                                text = "Voice Note",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SkripzoNeuTokens.EmeraldActive,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val visibleNotes = remember(filteredNotes, visibleNoteCount) {
                        filteredNotes.take(visibleNoteCount)
                    }
                    val remainingNotes = (filteredNotes.size - visibleNotes.size).coerceAtLeast(0)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    items(visibleNotes, key = { it.id }) { note ->
                        val extra = extrasById[note.id] ?: NoteExtraMetadata()
                        val isTrash = scopeFilter == NotesListScope.TRASH
                        val style = NOTE_PAGE_STYLES.firstOrNull { it.id == extra.styleId } ?: NOTE_PAGE_STYLES.first()
                        val wordCount = ScriptNoteEntity.computeMetrics(note.body).first
                        val speakSec = ((wordCount * 60) / 135).coerceAtLeast(if (wordCount > 0) 1 else 0)
                        val updatedLabel = SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(note.updatedAtMillis))

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .skripzoNeuShadow(cornerRadius = 18.dp, darkBlurPx = 16f, darkOffsetYPx = 5f, darkAlpha = 0.22f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                                .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(18.dp))
                                .clickable {
                                    if (!isTrash) onOpenNote(note)
                                }
                                .testTag("note_card_${note.id}")
                                .padding(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(SkripzoNeuTokens.MintAccentSoft)
                                        .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = note.tagLabel,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SkripzoNeuTokens.EmeraldActive
                                    )
                                }
                                if (style.id != "theme_default" || extra.customImagePath.isNotBlank()) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (extra.customImagePath.isNotBlank()) "Custom" else style.name,
                                        fontSize = 10.5.sp,
                                        color = SkripzoNeuTokens.InkMuted,
                                        maxLines = 1
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                if (extra.reminderAtMillis > 0L) {
                                    NoteClockIcon(SkripzoNeuTokens.WarningInk, Modifier.size(13.dp))
                                    Spacer(Modifier.width(6.dp))
                                }
                                if (note.audioMemoPath.isNotBlank()) {
                                    NoteMicIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(13.dp))
                                    Spacer(Modifier.width(6.dp))
                                }
                                if (!isTrash) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable { onTogglePin(note.id, !note.pinned) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        NotePinIcon(
                                            color = if (note.pinned) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkMuted,
                                            filled = note.pinned,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = note.title.ifBlank { "Untitled Note" },
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkripzoNeuTokens.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (note.body.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = note.body,
                                    fontSize = 12.5.sp,
                                    color = SkripzoNeuTokens.InkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 18.sp
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$wordCount words • ${speakSec}s • $updatedLabel",
                                    fontSize = 11.sp,
                                    color = SkripzoNeuTokens.InkMuted,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isTrash) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(SkripzoNeuTokens.MintAccentSoft)
                                                .clickable {
                                                    extrasStore.put(note.id, extra.copy(inTrash = false))
                                                    onRestoreFromTrash(note)
                                                    localRefresh++
                                                    onToast("Note restored")
                                                }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text("Restore", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.EmeraldActive)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(SkripzoNeuTokens.DangerSoft)
                                                .clickable {
                                                    onDeleteNotePermanently(note)
                                                    localRefresh++
                                                }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text("Delete", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.Danger)
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(SkripzoNeuTokens.MintAccentSoft)
                                            .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                                            .clickable { onSendToTeleprompter(note.title, note.body, note.id) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            NotePlayFilledIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(9.dp))
                                            Text("Prompt", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.EmeraldActive)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (remainingNotes > 0) {
                        item(key = "notes_load_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 10f, darkOffsetYPx = 3f, darkAlpha = 0.20f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                                    .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                                    .clickable(role = Role.Button) { visibleNoteCount += 25 }
                                    .testTag("notes_load_more_btn")
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Load More Notes ($remainingNotes more)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SkripzoNeuTokens.EmeraldActive
                                )
                            }
                        }
                    }
                }
            }
            }

            // Single Circular Emerald Microphone FAB in bottom-right
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(end = 18.dp, bottom = 18.dp)
                    .size(56.dp)
                    .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 18f, darkOffsetYPx = 6f, darkAlpha = 0.30f, lightAlpha = 0f)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(SkripzoNeuTokens.EmeraldActive, Color(0xFF10B981))))
                    .clickable(role = Role.Button, onClick = onCreateVoiceNote)
                    .testTag("notes_voice_fab"),
                contentAlignment = Alignment.Center
            ) {
                NoteMicIcon(Color.White, Modifier.size(24.dp))
            }
        }
    }

    if (showVaultPinDialog) {
        val isSetup = !extrasStore.hasVaultPin()
        VaultPinSheet(
            isSetupMode = isSetup,
            onSubmitPin = { pin ->
                if (isSetup) {
                    extrasStore.setVaultPin(pin)
                    true
                } else {
                    extrasStore.verifyVaultPin(pin)
                }
            },
            onSuccess = {
                vaultUnlocked = true
                scopeFilter = NotesListScope.VAULT
                showVaultPinDialog = false
            },
            onDismiss = { showVaultPinDialog = false }
        )
    }
}
