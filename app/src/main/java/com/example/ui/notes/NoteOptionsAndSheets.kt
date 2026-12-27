package com.example.ui.notes

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.NoteAudioAndDictationManager
import com.example.core.VoiceMemoState
import com.example.data.local.ScriptNoteTag
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow

/**
 * Exact Image 3 Note Options Popup Menu anchored top-right in Mint Breeze • Light Soft Neumorphism.
 */
@Composable
fun NoteOptionsPopupMenu(
    inVault: Boolean,
    hasReminder: Boolean,
    onPageStyle: () -> Unit,
    onRecordVoiceNote: () -> Unit,
    onGenerateNoteCard: () -> Unit,
    onOpenTeleprompter: () -> Unit,
    onOpenFloatingWindow: () -> Unit,
    onLiveHtmlPreview: () -> Unit,
    onExportPdf: () -> Unit,
    onExportMarkdown: () -> Unit,
    onExportPlainText: () -> Unit,
    onVersionHistory: () -> Unit,
    onReminder: () -> Unit,
    onToggleVault: () -> Unit,
    onMoveToTrash: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        com.example.ui.components.ConfigureSkripzoDialogWindow(lightNavIcons = true)
        BackHandler(onBack = onDismiss)
        val safeBottom = com.example.ui.components.rememberSkripzoSheetBottomClearance()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E231C).copy(alpha = 0.14f))
                .clickable(onClick = onDismiss)
                .statusBarsPadding()
                .padding(bottom = safeBottom)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
            contentAlignment = Alignment.TopEnd
        ) {
            Column(
                modifier = Modifier
                    .padding(top = 60.dp, end = 14.dp, bottom = 20.dp)
                    .widthIn(min = 258.dp, max = 286.dp)
                    .skripzoNeuShadow(
                        cornerRadius = 20.dp,
                        darkBlurPx = 30f,
                        darkOffsetXPx = 0f,
                        darkOffsetYPx = 12f,
                        darkAlpha = 0.30f,
                        lightAlpha = 0.55f
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                    .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(20.dp))
                    .clickable(enabled = false) {}
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp)
            ) {
                NotePopupRow(
                    icon = { NotePaletteIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp)) },
                    label = "Page Style (28 styles)",
                    onClick = { onDismiss(); onPageStyle() },
                    testTag = "note_menu_page_style"
                )
                NotePopupRow(
                    icon = { NoteMicIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp)) },
                    label = "Record Voice Note (.m4a)",
                    onClick = { onDismiss(); onRecordVoiceNote() },
                    testTag = "note_menu_voice_note"
                )
                NotePopupRow(
                    icon = { NoteCardIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp)) },
                    label = "Generate Note Card",
                    onClick = { onDismiss(); onGenerateNoteCard() },
                    testTag = "note_menu_note_card"
                )
                NotePopupRow(
                    icon = { NoteMonitorIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp)) },
                    label = "Virtual Teleprompter",
                    onClick = { onDismiss(); onOpenTeleprompter() },
                    testTag = "note_menu_teleprompter"
                )
                NotePopupRow(
                    icon = { NoteFloatWindowIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp)) },
                    label = "Floating Small Window",
                    onClick = { onDismiss(); onOpenFloatingWindow() },
                    testTag = "note_menu_float_window"
                )
                NotePopupRow(
                    icon = { NoteGlobeIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp)) },
                    label = "Live HTML Preview",
                    onClick = { onDismiss(); onLiveHtmlPreview() },
                    testTag = "note_menu_html_preview"
                )

                HorizontalDivider(
                    color = SkripzoNeuTokens.Divider,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )

                NotePopupRow(
                    icon = { NoteDocLinesIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp)) },
                    label = "Export PDF",
                    onClick = { onDismiss(); onExportPdf() },
                    testTag = "note_menu_export_pdf"
                )
                NotePopupRow(
                    icon = { NoteDocLinesIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp)) },
                    label = "Export Markdown (.md)",
                    onClick = { onDismiss(); onExportMarkdown() },
                    testTag = "note_menu_export_md"
                )
                NotePopupRow(
                    icon = { NoteDocLinesIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp)) },
                    label = "Export Plain Text (.txt)",
                    onClick = { onDismiss(); onExportPlainText() },
                    testTag = "note_menu_export_txt"
                )

                HorizontalDivider(
                    color = SkripzoNeuTokens.Divider,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )

                NotePopupRow(
                    icon = { NoteHistoryIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp)) },
                    label = "Version History",
                    onClick = { onDismiss(); onVersionHistory() },
                    testTag = "note_menu_version_history"
                )
                NotePopupRow(
                    icon = { NoteClockIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp)) },
                    label = if (hasReminder) "Reminder / Due Date •" else "Reminder / Due Date",
                    onClick = { onDismiss(); onReminder() },
                    testTag = "note_menu_reminder"
                )
                NotePopupRow(
                    icon = { NoteLockIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp)) },
                    label = if (inVault) "Remove from Private Vault" else "Move to Private Vault",
                    onClick = { onDismiss(); onToggleVault() },
                    testTag = "note_menu_vault"
                )

                HorizontalDivider(
                    color = SkripzoNeuTokens.Divider,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )

                NotePopupRow(
                    icon = { NoteTrashIcon(SkripzoNeuTokens.Danger, Modifier.size(18.dp)) },
                    label = "Move to Trash",
                    isDanger = true,
                    onClick = { onDismiss(); onMoveToTrash() },
                    testTag = "note_menu_trash"
                )
            }
        }
    }
}

@Composable
private fun NotePopupRow(
    icon: @Composable () -> Unit,
    label: String,
    isDanger: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isDanger) SkripzoNeuTokens.DangerSoft else SkripzoNeuTokens.MintAccentSoft),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = if (isDanger) SkripzoNeuTokens.Danger else SkripzoNeuTokens.InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        NoteChevronRightIcon(
            color = if (isDanger) SkripzoNeuTokens.Danger.copy(alpha = 0.65f) else SkripzoNeuTokens.InkMuted,
            modifier = Modifier.size(12.dp)
        )
    }
}

/**
 * Compact Mint Breeze dropdown for selecting Note type ("Note", "Script", "Hook", "Idea", "Shorts", "Sponsor").
 */
@Composable
fun NoteTypePickerPopup(
    selectedLabel: String,
    onSelect: (label: String, colorHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        "Note" to "#0F9D6E",
        ScriptNoteTag.SCRIPT.label to ScriptNoteTag.SCRIPT.colorHex,
        ScriptNoteTag.HOOK.label to ScriptNoteTag.HOOK.colorHex,
        ScriptNoteTag.IDEA.label to ScriptNoteTag.IDEA.colorHex,
        ScriptNoteTag.SHORTS.label to ScriptNoteTag.SHORTS.colorHex,
        ScriptNoteTag.SPONSOR.label to ScriptNoteTag.SPONSOR.colorHex
    )
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        com.example.ui.components.ConfigureSkripzoDialogWindow(lightNavIcons = true)
        BackHandler(onBack = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E231C).copy(alpha = 0.14f))
                .clickable(onClick = onDismiss)
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
            contentAlignment = Alignment.TopStart
        ) {
            Column(
                modifier = Modifier
                    .padding(top = 64.dp, start = 64.dp)
                    .width(190.dp)
                    .skripzoNeuShadow(cornerRadius = 18.dp, darkBlurPx = 24f, darkOffsetYPx = 10f, darkAlpha = 0.28f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                    .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(18.dp))
                    .clickable(enabled = false) {}
                    .padding(vertical = 6.dp)
            ) {
                options.forEach { (label, hex) ->
                    val isSelected = selectedLabel.equals(label, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .background(if (isSelected) SkripzoNeuTokens.MintAccentSoft else Color.Transparent)
                            .clickable(role = Role.Button) {
                                onSelect(label, hex)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(SkripzoNeuTokens.EmeraldActive))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            NoteCheckIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Slash "/" quick-insert menu sheet for fast creator script formatting.
 */
@Composable
fun SlashCommandSheet(
    onInsertSnippet: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val commands = listOf(
        Triple("Heading", "H1 section title", "# "),
        Triple("Bullet List", "Add bulleted point", "• "),
        Triple("Checklist Item", "Add tappable checkbox", "☐ "),
        Triple("Hook Prompt", "Attention opener line", "HOOK: Stop scrolling — here is the truth about "),
        Triple("CTA Line", "Closing creator action", "CTA: Save this post and follow for part 2!"),
        Triple("Section Divider", "Clean visual break", "\n──────────\n")
    )
    MintNoteThreePartSheet(
        onDismiss = onDismiss,
        header = {
            MintNoteSheetHeader(
                icon = { Text("/", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = SkripzoNeuTokens.EmeraldActive) },
                title = "Quick Insert",
                subtitle = "Insert formatting or script blocks at cursor",
                onClose = onDismiss
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            commands.forEach { (title, sub, snippet) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                        .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(15.dp))
                        .clickable(role = Role.Button) {
                            onInsertSnippet(snippet)
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.InkPrimary)
                        Text(sub, fontSize = 11.5.sp, color = SkripzoNeuTokens.InkSecondary)
                    }
                    NoteChevronRightIcon(SkripzoNeuTokens.InkMuted, Modifier.size(12.dp))
                }
            }
        }
    }
}

/**
 * Lightweight .m4a voice note recorder sheet wired to NoteAudioAndDictationManager.
 */
@Composable
fun VoiceNoteRecorderSheet(
    memoState: VoiceMemoState,
    memoElapsedMs: Long,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSaveAndClose: () -> Unit,
    onDiscardAndClose: () -> Unit
) {
    val isActive = memoState == VoiceMemoState.RECORDING || memoState == VoiceMemoState.PAUSED
    MintNoteBottomSheet(onDismiss = {
        if (isActive) onDiscardAndClose() else onDiscardAndClose()
    }) {
        MintNoteSheetHeader(
            icon = { NoteMicIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(20.dp)) },
            title = "Voice Note (.m4a)",
            subtitle = when (memoState) {
                VoiceMemoState.IDLE -> "Record lightweight AAC audio attached to this note"
                VoiceMemoState.RECORDING -> "Recording live audio memo..."
                VoiceMemoState.PAUSED -> "Paused — resume or save to note"
            },
            onClose = onDiscardAndClose
        )
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(20.dp))
                .padding(vertical = 22.dp, horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            when (memoState) {
                                VoiceMemoState.RECORDING -> SkripzoNeuTokens.Danger
                                VoiceMemoState.PAUSED -> SkripzoNeuTokens.WarningInk
                                VoiceMemoState.IDLE -> SkripzoNeuTokens.EmeraldActive
                            }
                        )
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = NoteAudioAndDictationManager.formatMillis(memoElapsedMs),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SkripzoNeuTokens.InkPrimary
                )
                Text(
                    text = when (memoState) {
                        VoiceMemoState.IDLE -> "Ready • 64 kbps AAC (.m4a)"
                        VoiceMemoState.RECORDING -> "Recording"
                        VoiceMemoState.PAUSED -> "Paused"
                    },
                    fontSize = 12.sp,
                    color = SkripzoNeuTokens.InkSecondary
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        if (!isActive) {
            MintPrimaryEmeraldButton(
                text = "Start Recording",
                onClick = onStart,
                modifier = Modifier.testTag("voice_memo_start_btn")
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                        .border(1.dp, SkripzoNeuTokens.ChipBorder, RoundedCornerShape(15.dp))
                        .clickable(role = Role.Button, onClick = onRestart)
                        .testTag("voice_memo_restart_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Restart", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.InkPrimary)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(SkripzoNeuTokens.MintAccentSoft)
                        .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(15.dp))
                        .clickable(role = Role.Button) {
                            if (memoState == VoiceMemoState.RECORDING) onPause() else onResume()
                        }
                        .testTag("voice_memo_pause_resume_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (memoState == VoiceMemoState.RECORDING) "Pause" else "Resume",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkripzoNeuTokens.EmeraldActive
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            MintPrimaryEmeraldButton(
                text = "Done & Attach to Note",
                onClick = onSaveAndClose,
                modifier = Modifier.testTag("voice_memo_done_btn")
            )
        }
    }
}

/**
 * Reusable Mint Breeze rationale dialog for Microphone and Floating Overlay permissions.
 */
@Composable
fun MintPermissionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String = "Not Now",
    icon: @Composable () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E231C).copy(alpha = 0.42f))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .skripzoNeuShadow(cornerRadius = 24.dp, darkBlurPx = 28f, darkOffsetYPx = 12f, darkAlpha = 0.30f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                    .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(24.dp))
                    .clickable(enabled = false) {}
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SkripzoNeuTokens.MintAccentSoft)
                        .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    icon()
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SkripzoNeuTokens.InkPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    fontSize = 13.5.sp,
                    color = SkripzoNeuTokens.InkSecondary,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(18.dp))
                MintPrimaryEmeraldButton(
                    text = confirmLabel,
                    onClick = onConfirm,
                    modifier = Modifier.testTag("permission_dialog_confirm")
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .testTag("permission_dialog_dismiss"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dismissLabel,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SkripzoNeuTokens.InkSecondary
                    )
                }
            }
        }
    }
}
