package com.example.ui.notes

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.DraftSavedMicroIndicator
import com.example.core.NoteAudioAndDictationManager
import com.example.core.NoteDictationState
import com.example.core.SkripzoTtsManager
import com.example.core.VoiceMemoState
import com.example.data.local.ScriptNoteEntity
import com.example.teleprompter.TeleprompterDocument
import com.example.teleprompter.TeleprompterOverlayManager
import com.example.teleprompter.TeleprompterPrefsStore
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import kotlinx.coroutines.delay
import java.io.File
import java.util.UUID

private enum class PendingAudioAction { DICTATION, VOICE_MEMO }

@Composable
fun ScriptNotesWorkspace(
    notes: List<ScriptNoteEntity>,
    ownerUid: String,
    defaultLanguage: String = "English",
    unreadNotificationCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    onUpsertNote: (ScriptNoteEntity) -> Unit,
    onTogglePin: (String, Boolean) -> Unit,
    onSetArchived: (String, Boolean) -> Unit,
    onDuplicateNote: (String) -> Unit,
    onDeleteNotePermanently: (ScriptNoteEntity) -> Unit,
    onSendToTeleprompter: (title: String, body: String, noteId: String) -> Unit,
    onSendToCreate: (body: String) -> Unit,
    onToast: (String) -> Unit,
    onClose: () -> Unit
) {
    var editingNoteId by rememberSaveable { mutableStateOf<String?>(null) }
    var autoStartDictationForId by rememberSaveable { mutableStateOf<String?>(null) }
    var extrasRefreshKey by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose {
            NoteAudioAndDictationManager.releaseAll(discardActiveMemoRecording = true)
            SkripzoTtsManager.stop()
        }
    }

    val activeNote = remember(notes, editingNoteId) {
        editingNoteId?.let { id -> notes.firstOrNull { it.id == id } }
    }

    if (activeNote != null) {
        BackHandler {
            NoteAudioAndDictationManager.releaseAll(discardActiveMemoRecording = false)
            SkripzoTtsManager.stop()
            extrasRefreshKey++
            autoStartDictationForId = null
            editingNoteId = null
        }
        ScriptNoteEditorPane(
            initialNote = activeNote,
            defaultLanguage = defaultLanguage,
            autoStartDictation = activeNote.id == autoStartDictationForId,
            onConsumedAutoStartDictation = { autoStartDictationForId = null },
            onSave = onUpsertNote,
            onTogglePin = { pinned -> onTogglePin(activeNote.id, pinned) },
            onMoveToTrash = {
                onSetArchived(activeNote.id, true)
                extrasRefreshKey++
                autoStartDictationForId = null
                editingNoteId = null
            },
            onSendToTeleprompter = { title, body ->
                NoteAudioAndDictationManager.releaseAll(discardActiveMemoRecording = false)
                SkripzoTtsManager.stop()
                onSendToTeleprompter(title, body, activeNote.id)
            },
            onToast = onToast,
            onBackToList = {
                NoteAudioAndDictationManager.releaseAll(discardActiveMemoRecording = false)
                SkripzoTtsManager.stop()
                extrasRefreshKey++
                autoStartDictationForId = null
                editingNoteId = null
            }
        )
    } else {
        BackHandler(onBack = onClose)
        val createDraft: (Boolean) -> Unit = { startVoice ->
            val now = System.currentTimeMillis()
            val newId = "note_${UUID.randomUUID().toString().take(10)}"
            val draft = ScriptNoteEntity(
                id = newId,
                ownerUid = ownerUid,
                title = "",
                body = "",
                tagLabel = "Note",
                colorHex = "#0F9D6E",
                createdAtMillis = now,
                updatedAtMillis = now
            )
            onUpsertNote(draft)
            autoStartDictationForId = if (startVoice) newId else null
            editingNoteId = newId
        }
        ScriptNotesListPane(
            notes = notes,
            extrasRefreshKey = extrasRefreshKey,
            unreadNotificationCount = unreadNotificationCount,
            onOpenNotifications = onOpenNotifications,
            onCreateNewNote = { createDraft(false) },
            onCreateVoiceNote = { createDraft(true) },
            onOpenNote = { note ->
                autoStartDictationForId = null
                editingNoteId = note.id
            },
            onTogglePin = onTogglePin,
            onRestoreFromTrash = { note ->
                onSetArchived(note.id, false)
                extrasRefreshKey++
            },
            onDeleteNotePermanently = onDeleteNotePermanently,
            onSendToTeleprompter = onSendToTeleprompter,
            onToast = onToast,
            onClose = onClose
        )
    }
}

@Composable
private fun ScriptNoteEditorPane(
    initialNote: ScriptNoteEntity,
    defaultLanguage: String,
    autoStartDictation: Boolean = false,
    onConsumedAutoStartDictation: () -> Unit = {},
    onSave: (ScriptNoteEntity) -> Unit,
    onTogglePin: (Boolean) -> Unit,
    onMoveToTrash: () -> Unit,
    onSendToTeleprompter: (title: String, body: String) -> Unit,
    onToast: (String) -> Unit,
    onBackToList: () -> Unit
) {
    SkripzoLightSystemBarsEffect()
    val context = LocalContext.current
    val extrasStore = remember(context) { NoteExtrasStore(context) }
    val teleprompterPrefs = remember(context) { TeleprompterPrefsStore(context) }

    var title by remember(initialNote.id) { mutableStateOf(initialNote.title) }
    var bodyValue by remember(initialNote.id) {
        mutableStateOf(TextFieldValue(initialNote.body, TextRange(initialNote.body.length)))
    }
    var tagLabel by remember(initialNote.id) { mutableStateOf(initialNote.tagLabel) }
    var colorHex by remember(initialNote.id) { mutableStateOf(initialNote.colorHex) }
    var pinned by remember(initialNote.id) { mutableStateOf(initialNote.pinned) }
    var audioMemoPath by remember(initialNote.id) { mutableStateOf(initialNote.audioMemoPath) }
    var audioDurationMs by remember(initialNote.id) { mutableStateOf(initialNote.audioDurationMs) }
    var extra by remember(initialNote.id) { mutableStateOf(extrasStore.get(initialNote.id)) }

    var isPreviewMode by remember { mutableStateOf(false) }
    var showTypePicker by remember { mutableStateOf(false) }
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showPageStylesSheet by remember { mutableStateOf(false) }
    var showSlashSheet by remember { mutableStateOf(false) }
    var showVoiceMemoSheet by remember { mutableStateOf(false) }
    var showHtmlPreview by remember { mutableStateOf(false) }
    var showVersionHistory by remember { mutableStateOf(false) }
    var showReminderSheet by remember { mutableStateOf(false) }
    var showVaultPinSheet by remember { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }
    var showOverlayRationale by remember { mutableStateOf(false) }
    var pendingAudioAction by remember { mutableStateOf<PendingAudioAction?>(null) }
    var draftSavedVisible by remember(initialNote.id) { mutableStateOf(false) }

    val undoStack = remember(initialNote.id) { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember(initialNote.id) { mutableStateListOf<TextFieldValue>() }

    val dictationState by NoteAudioAndDictationManager.dictationState.collectAsStateWithLifecycle()
    val dictationPartial by NoteAudioAndDictationManager.dictationPartial.collectAsStateWithLifecycle()
    val memoState by NoteAudioAndDictationManager.memoState.collectAsStateWithLifecycle()
    val memoElapsedMs by NoteAudioAndDictationManager.memoElapsedMs.collectAsStateWithLifecycle()
    val isPlayingMemo by NoteAudioAndDictationManager.isPlayingMemo.collectAsStateWithLifecycle()
    val playingMemoPath by NoteAudioAndDictationManager.playingMemoPath.collectAsStateWithLifecycle()

    val bodyText = bodyValue.text
    val wordCount = remember(bodyText) { ScriptNoteEntity.computeMetrics(bodyText).first }
    val readSec = remember(wordCount) { if (wordCount == 0) 0 else ((wordCount * 60) / 200).coerceAtLeast(1) }
    val speakSec = remember(wordCount) { if (wordCount == 0) 0 else ((wordCount * 60) / 135).coerceAtLeast(1) }

    val activeStyle = remember(extra.styleId) {
        NOTE_PAGE_STYLES.firstOrNull { it.id == extra.styleId } ?: NOTE_PAGE_STYLES.first()
    }
    val hasCustomBg = remember(extra.customImagePath) {
        extra.customImagePath.isNotBlank() && File(extra.customImagePath).exists()
    }
    val paperInk = if (hasCustomBg) {
        if (extra.customImageDarkInk) com.example.ui.components.SkripzoNeuTokens.InkPrimary else Color.White
    } else activeStyle.inkColor
    val paperMutedInk = if (hasCustomBg) {
        if (extra.customImageDarkInk) Color(0xFF476359) else Color.White.copy(alpha = 0.72f)
    } else activeStyle.mutedInkColor
    val paperFontFamily = if (!hasCustomBg && activeStyle.useMonospace) FontFamily.Monospace else FontFamily.Default

    fun pushBodyChange(next: TextFieldValue, recordUndo: Boolean = true) {
        if (recordUndo && next.text != bodyValue.text) {
            undoStack.add(bodyValue)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
        bodyValue = next
    }

    fun insertAtCursor(snippet: String, padLeadingSpace: Boolean = false) {
        val current = bodyValue
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(0, current.text.length)
        val before = current.text.substring(0, start)
        val after = current.text.substring(end)
        val prefix = if (padLeadingSpace && before.isNotEmpty() && !before.endsWith(" ") && !before.endsWith("\n")) " " else ""
        val inserted = prefix + snippet
        val updated = before + inserted + after
        pushBodyChange(TextFieldValue(updated, TextRange(before.length + inserted.length)))
    }

    fun wrapSelectionOrInsert(marker: String, placeholder: String) {
        val current = bodyValue
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(0, current.text.length)
        if (end > start) {
            val selected = current.text.substring(start, end)
            val wrapped = "$marker$selected$marker"
            val updated = current.text.replaceRange(start, end, wrapped)
            pushBodyChange(TextFieldValue(updated, TextRange(start + wrapped.length)))
        } else {
            val token = "$marker$placeholder$marker"
            val updated = current.text.replaceRange(start, end, token)
            pushBodyChange(TextFieldValue(updated, TextRange(start + marker.length, start + marker.length + placeholder.length)))
        }
    }

    fun toggleLinePrefix(prefix: String) {
        val current = bodyValue
        val text = current.text
        val cursor = current.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it == -1 || cursor == 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', cursor).let { if (it == -1) text.length else it }
        val line = text.substring(lineStart, lineEnd)
        val nextLine = if (line.startsWith(prefix)) line.removePrefix(prefix) else prefix + line
        val updated = text.replaceRange(lineStart, lineEnd, nextLine)
        val newCursor = (cursor + (nextLine.length - line.length)).coerceIn(0, updated.length)
        pushBodyChange(TextFieldValue(updated, TextRange(newCursor)))
    }

    fun startDictationNow() {
        val localeTag = when {
            defaultLanguage.contains("Hindi", ignoreCase = true) -> "hi-IN"
            defaultLanguage.contains("Hinglish", ignoreCase = true) -> "en-IN"
            else -> "en-IN"
        }
        NoteAudioAndDictationManager.startDictation(
            context = context,
            localeTag = localeTag,
            onCommitChunk = { chunk -> insertAtCursor(chunk, padLeadingSpace = true) },
            onErrorToast = onToast
        )
    }

    fun launchFloatingWindow() {
        if (!TeleprompterOverlayManager.canDrawOverlays(context)) {
            showOverlayRationale = true
            return
        }
        val doc = TeleprompterDocument(
            id = initialNote.id,
            title = title.ifBlank { "Script Note" },
            body = bodyText,
            language = defaultLanguage
        )
        val settings = teleprompterPrefs.loadSettings()
        val ok = TeleprompterOverlayManager.showOverlayWithService(
            context = context,
            document = doc,
            settings = settings,
            initialScrollY = teleprompterPrefs.getScrollOffset(doc.id)
        )
        onToast(if (ok) "Floating Teleprompter launched" else "Enable 'Display over other apps' permission.")
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pendingAudioAction
        pendingAudioAction = null
        if (!granted) {
            onToast("Microphone permission is needed for voice input.")
            return@rememberLauncherForActivityResult
        }
        when (action) {
            PendingAudioAction.DICTATION -> startDictationNow()
            PendingAudioAction.VOICE_MEMO -> {
                showVoiceMemoSheet = true
                NoteAudioAndDictationManager.startVoiceMemoRecording(context, initialNote.id, onToast)
            }
            null -> Unit
        }
    }

    fun requestAudioAction(action: PendingAudioAction) {
        if (NoteAudioAndDictationManager.hasRecordAudioPermission(context)) {
            if (action == PendingAudioAction.DICTATION) startDictationNow()
            else {
                showVoiceMemoSheet = true
                NoteAudioAndDictationManager.startVoiceMemoRecording(context, initialNote.id, onToast)
            }
        } else {
            pendingAudioAction = action
            showMicRationale = true
        }
    }

    LaunchedEffect(initialNote.id, autoStartDictation) {
        if (autoStartDictation) {
            onConsumedAutoStartDictation()
            delay(180L)
            requestAudioAction(PendingAudioAction.DICTATION)
        }
    }

    // Persist note edits cleanly (debounced) + snapshot history
    LaunchedEffect(title, bodyText, tagLabel, colorHex, pinned, audioMemoPath, audioDurationMs) {
        delay(320L)
        val (wc, cc, estSec) = ScriptNoteEntity.computeMetrics(bodyText)
        onSave(
            initialNote.copy(
                title = title,
                body = bodyText,
                tagLabel = tagLabel,
                colorHex = colorHex,
                pinned = pinned,
                audioMemoPath = audioMemoPath,
                audioDurationMs = audioDurationMs,
                wordCount = wc,
                charCount = cc,
                estimatedSeconds = estSec,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        if (title.isNotBlank() || bodyText.isNotBlank()) {
            draftSavedVisible = true
            delay(2000L)
            draftSavedVisible = false
        }
    }

    LaunchedEffect(title, bodyText) {
        if (bodyText.length >= 12) {
            delay(2500L)
            extrasStore.recordSnapshot(initialNote.id, title, bodyText, wordCount)
            extra = extrasStore.get(initialNote.id)
        }
    }

    SkripzoNeuCanvasBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            // 1. IMAGE 1 HEADER: Back | Note ▾ + subtitle | Play | Eye | Pin | More
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorCircleButton(
                    onClick = onBackToList,
                    testTag = "note_editor_back_btn"
                ) {
                    NoteBackArrowIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(19.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .skripzoNeuShadow(cornerRadius = 12.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.24f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                            .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { showTypePicker = true }
                            .testTag("note_type_dropdown_btn")
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = tagLabel,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = SkripzoNeuTokens.InkPrimary,
                                maxLines = 1
                            )
                            NoteChevronDownFilled(SkripzoNeuTokens.InkPrimary, Modifier.size(9.dp))
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "$wordCount words • ${speakSec}s",
                            fontSize = 11.sp,
                            color = SkripzoNeuTokens.InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        DraftSavedMicroIndicator(visible = draftSavedVisible)
                    }
                }
                Spacer(Modifier.width(6.dp))
                // Play -> Teleprompter (solid emerald)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 14f, darkOffsetYPx = 5f, darkAlpha = 0.30f, lightAlpha = 0f)
                        .clip(CircleShape)
                        .background(SkripzoNeuTokens.EmeraldActive)
                        .clickable(role = Role.Button) { onSendToTeleprompter(title, bodyText) }
                        .testTag("note_editor_play_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    NotePlayFilledIcon(Color.White, Modifier.size(16.dp))
                }
                Spacer(Modifier.width(4.dp))
                EditorCircleButton(
                    isActive = isPreviewMode,
                    onClick = { isPreviewMode = !isPreviewMode },
                    testTag = "note_editor_preview_btn"
                ) {
                    if (isPreviewMode) {
                        NoteEyeOffIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(18.dp))
                    } else {
                        NoteEyeIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.width(4.dp))
                EditorCircleButton(
                    isActive = pinned,
                    onClick = {
                        pinned = !pinned
                        onTogglePin(pinned)
                    },
                    testTag = "note_editor_pin_btn"
                ) {
                    NotePinIcon(
                        color = if (pinned) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkPrimary,
                        filled = pinned,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
                EditorCircleButton(
                    onClick = { showOptionsMenu = true },
                    testTag = "note_editor_more_btn"
                ) {
                    NoteMoreDotsIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(17.dp))
                }
            }

            HorizontalDivider(color = SkripzoNeuTokens.Divider.copy(alpha = 0.7f), thickness = 1.dp)

            // 2. STANDALONE PILL STRIP: Theme Default | Type: Note | Teleprompter | Float
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StandaloneNoteChip(
                    label = if (hasCustomBg) "Custom Photo" else activeStyle.name,
                    icon = { NotePaletteIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(14.dp)) },
                    onClick = { showPageStylesSheet = true },
                    testTag = "note_chip_style"
                )
                StandaloneNoteChip(
                    label = "Type: $tagLabel",
                    icon = { NoteEditTypeIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(14.dp)) },
                    onClick = { showTypePicker = true },
                    testTag = "note_chip_type"
                )
                StandaloneNoteChip(
                    label = "Teleprompter",
                    isMintHighlight = true,
                    icon = { NotePlayFilledIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(11.dp)) },
                    onClick = { onSendToTeleprompter(title, bodyText) },
                    testTag = "note_chip_teleprompter"
                )
                StandaloneNoteChip(
                    label = "Float",
                    icon = { NoteFloatWindowIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(14.dp)) },
                    onClick = { launchFloatingWindow() },
                    testTag = "note_chip_float"
                )
            }

            // 3. CENTER PAPER CARD (crisp raised white or selected style / custom image)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp)
                    .skripzoNeuShadow(cornerRadius = 20.dp, darkBlurPx = 18f, darkOffsetYPx = 6f, darkAlpha = 0.22f)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(20.dp))
            ) {
                if (hasCustomBg) {
                    AsyncImage(
                        model = File(extra.customImagePath),
                        contentDescription = "Custom note page background",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = extra.customImageDim.coerceIn(0f, 0.8f)))
                    )
                } else {
                    NotePageStyleBackground(style = activeStyle, modifier = Modifier.fillMaxSize())
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 18.dp)
                ) {
                    // Voice memo attachment pill (if attached)
                    if (audioMemoPath.isNotBlank() && File(audioMemoPath).exists()) {
                        val playingThis = isPlayingMemo && playingMemoPath == audioMemoPath
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(SkripzoNeuTokens.MintAccentSoft)
                                .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(SkripzoNeuTokens.EmeraldActive)
                                    .clickable {
                                        NoteAudioAndDictationManager.togglePlayMemo(audioMemoPath, onToast)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (playingThis) {
                                    NotePauseFilledIcon(Color.White, Modifier.size(11.dp))
                                } else {
                                    NotePlayFilledIcon(Color.White, Modifier.size(11.dp))
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Voice Note • ${NoteAudioAndDictationManager.formatMillis(audioDurationMs)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkripzoNeuTokens.InkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        NoteAudioAndDictationManager.deleteAudioFileQuietly(audioMemoPath)
                                        audioMemoPath = ""
                                        audioDurationMs = 0L
                                        onToast("Voice note removed")
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                NoteCloseIcon(SkripzoNeuTokens.InkSecondary, Modifier.size(12.dp))
                            }
                        }
                    }

                    // Active continuous dictation status strip
                    if (dictationState != NoteDictationState.IDLE) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                                .border(1.dp, SkripzoNeuTokens.EmeraldActive.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (dictationState == NoteDictationState.LISTENING) SkripzoNeuTokens.Danger else SkripzoNeuTokens.WarningInk)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = dictationPartial.ifBlank {
                                    if (dictationState == NoteDictationState.LISTENING) "Listening... speak into mic" else "Dictation paused"
                                },
                                fontSize = 12.sp,
                                color = SkripzoNeuTokens.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (dictationState == NoteDictationState.LISTENING) "Pause" else "Resume",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier
                                    .clickable {
                                        if (dictationState == NoteDictationState.LISTENING) {
                                            NoteAudioAndDictationManager.pauseDictation()
                                        } else {
                                            NoteAudioAndDictationManager.resumeDictation()
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                            Text(
                                text = "Stop",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkripzoNeuTokens.Danger,
                                modifier = Modifier
                                    .clickable { NoteAudioAndDictationManager.stopDictation() }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Note Title
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (title.isEmpty()) {
                            Text(
                                text = "Note Title...",
                                fontSize = 25.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = paperInk.copy(alpha = if (hasCustomBg) 0.72f else 0.90f),
                                fontFamily = paperFontFamily
                            )
                        }
                        if (isPreviewMode) {
                            Text(
                                text = title.ifBlank { "Untitled Note" },
                                fontSize = 25.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = paperInk,
                                fontFamily = paperFontFamily
                            )
                        } else {
                            BasicTextField(
                                value = title,
                                onValueChange = { title = it },
                                textStyle = TextStyle(
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = paperInk,
                                    fontFamily = paperFontFamily,
                                    lineHeight = 31.sp
                                ),
                                cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("note_editor_title_input")
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Body (Edit vs Live Preview)
                    if (isPreviewMode) {
                        FormattedNotePreviewBody(
                            body = bodyText,
                            ink = paperInk,
                            muted = paperMutedInk,
                            accent = if (hasCustomBg) Color(0xFF34D399) else activeStyle.accentColor,
                            fontFamily = paperFontFamily,
                            onToggleChecklistLine = { lineIdx ->
                                val lines = bodyText.lines().toMutableList()
                                if (lineIdx in lines.indices) {
                                    val l = lines[lineIdx]
                                    lines[lineIdx] = when {
                                        l.trimStart().startsWith("☐ ") -> l.replaceFirst("☐ ", "☑ ")
                                        l.trimStart().startsWith("☑ ") -> l.replaceFirst("☑ ", "☐ ")
                                        else -> l
                                    }
                                    val updated = lines.joinToString("\n")
                                    pushBodyChange(TextFieldValue(updated, TextRange(updated.length)))
                                }
                            }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 260.dp)
                        ) {
                            if (bodyText.isEmpty()) {
                                Text(
                                    text = "Start writing your script, hook, or creator ideas...",
                                    fontSize = 15.5.sp,
                                    color = paperMutedInk,
                                    fontFamily = paperFontFamily,
                                    lineHeight = 24.sp
                                )
                            }
                            BasicTextField(
                                value = bodyValue,
                                onValueChange = { next ->
                                    if (next.text != bodyValue.text) {
                                        undoStack.add(bodyValue)
                                        if (undoStack.size > 40) undoStack.removeAt(0)
                                        redoStack.clear()
                                    }
                                    bodyValue = next
                                },
                                textStyle = TextStyle(
                                    fontSize = 15.5.sp,
                                    color = paperInk,
                                    fontFamily = paperFontFamily,
                                    lineHeight = 24.sp
                                ),
                                cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 260.dp)
                                    .testTag("note_editor_body_input")
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 4. BOTTOM FLOATING FORMATTING BAR (exact Image 1!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .skripzoNeuShadow(cornerRadius = 20.dp, darkBlurPx = 18f, darkOffsetYPx = 6f, darkAlpha = 0.26f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                    .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(20.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Solid emerald Mic circle
                val micActive = dictationState != NoteDictationState.IDLE
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (micActive) SkripzoNeuTokens.Danger else SkripzoNeuTokens.EmeraldActive)
                        .clickable(role = Role.Button) {
                            if (micActive) NoteAudioAndDictationManager.stopDictation()
                            else requestAudioAction(PendingAudioAction.DICTATION)
                        }
                        .testTag("note_toolbar_mic"),
                    contentAlignment = Alignment.Center
                ) {
                    NoteMicIcon(Color.White, Modifier.size(19.dp))
                }
                ToolbarDivider()
                ToolbarGlyphButton("/", "Slash insert", "note_toolbar_slash") { showSlashSheet = true }
                ToolbarGlyphButton("B", "Bold", "note_toolbar_bold", bold = true) { wrapSelectionOrInsert("**", "bold") }
                ToolbarGlyphButton("I", "Italic", "note_toolbar_italic", italic = true) { wrapSelectionOrInsert("*", "italic") }
                ToolbarGlyphButton("H1", "Heading 1", "note_toolbar_h1", bold = true) { toggleLinePrefix("# ") }
                ToolbarIconButton("Bullets", "note_toolbar_bullets", { toggleLinePrefix("• ") }) {
                    NoteBulletListIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(17.dp))
                }
                ToolbarIconButton("Checklist", "note_toolbar_checklist", { toggleLinePrefix("☐ ") }) {
                    NoteChecklistBoxIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(17.dp))
                }
                ToolbarDivider()
                ToolbarIconButton(
                    desc = "Undo",
                    testTag = "note_toolbar_undo",
                    enabled = undoStack.isNotEmpty(),
                    onClick = {
                        if (undoStack.isNotEmpty()) {
                            redoStack.add(bodyValue)
                            bodyValue = undoStack.removeAt(undoStack.lastIndex)
                        }
                    }
                ) {
                    NoteUndoIcon(
                        color = if (undoStack.isNotEmpty()) SkripzoNeuTokens.InkPrimary else SkripzoNeuTokens.InkMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(17.dp)
                    )
                }
                ToolbarIconButton(
                    desc = "Redo",
                    testTag = "note_toolbar_redo",
                    enabled = redoStack.isNotEmpty(),
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            undoStack.add(bodyValue)
                            bodyValue = redoStack.removeAt(redoStack.lastIndex)
                        }
                    }
                ) {
                    NoteRedoIcon(
                        color = if (redoStack.isNotEmpty()) SkripzoNeuTokens.InkPrimary else SkripzoNeuTokens.InkMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // 5. SLIM META STRIP
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$wordCount words • Read: ${readSec}s",
                    fontSize = 11.5.sp,
                    color = SkripzoNeuTokens.InkSecondary
                )
                Text(
                    text = "${speakSec}s speaking pace",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SkripzoNeuTokens.EmeraldActive
                )
            }
            com.example.ui.components.SkripzoBrandingMicroFooter(
                text = com.example.ui.components.SKRIPZO_FOOTER_COMPACT,
                topSpacing = 0.dp,
                bottomPadding = 6.dp,
                tag = "note_editor_micro_footer"
            )
        }
    }

    // --- Popups & Bottom Sheets ---
    if (showTypePicker) {
        NoteTypePickerPopup(
            selectedLabel = tagLabel,
            onSelect = { label, hex ->
                tagLabel = label
                colorHex = hex
            },
            onDismiss = { showTypePicker = false }
        )
    }

    if (showOptionsMenu) {
        NoteOptionsPopupMenu(
            inVault = extra.inVault,
            hasReminder = extra.reminderAtMillis > 0L,
            onPageStyle = { showPageStylesSheet = true },
            onRecordVoiceNote = { requestAudioAction(PendingAudioAction.VOICE_MEMO) },
            onGenerateNoteCard = { generateAndShareNoteCard(context, title, bodyText, activeStyle, onToast) },
            onOpenTeleprompter = { onSendToTeleprompter(title, bodyText) },
            onOpenFloatingWindow = { launchFloatingWindow() },
            onLiveHtmlPreview = { showHtmlPreview = true },
            onExportPdf = { exportNoteAsPdf(context, title, bodyText, onToast) },
            onExportMarkdown = { exportNoteAsMarkdown(context, title, bodyText, onToast) },
            onExportPlainText = { exportNoteAsPlainText(context, title, bodyText, onToast) },
            onVersionHistory = {
                extra = extrasStore.get(initialNote.id)
                showVersionHistory = true
            },
            onReminder = { showReminderSheet = true },
            onToggleVault = {
                if (extra.inVault) {
                    val next = extra.copy(inVault = false)
                    extrasStore.put(initialNote.id, next)
                    extra = next
                    onToast("Removed from Private Vault")
                } else if (extrasStore.hasVaultPin()) {
                    val next = extra.copy(inVault = true)
                    extrasStore.put(initialNote.id, next)
                    extra = next
                    onToast("Moved to Private Vault")
                } else {
                    showVaultPinSheet = true
                }
            },
            onMoveToTrash = {
                val next = extra.copy(inTrash = true)
                extrasStore.put(initialNote.id, next)
                extra = next
                onToast("Moved to Trash")
                onMoveToTrash()
            },
            onDismiss = { showOptionsMenu = false }
        )
    }

    if (showPageStylesSheet) {
        PageStylesPickerSheet(
            selectedStyleId = extra.styleId,
            customImagePath = extra.customImagePath,
            customImageDim = extra.customImageDim,
            customImageDarkInk = extra.customImageDarkInk,
            onSelectStyle = { styleId ->
                val next = extra.copy(styleId = styleId, customImagePath = "")
                extrasStore.put(initialNote.id, next)
                extra = next
            },
            onApplyCustomImage = { savedPath, dim, darkInk ->
                val next = extra.copy(
                    styleId = "custom_image",
                    customImagePath = savedPath,
                    customImageDim = dim,
                    customImageDarkInk = darkInk
                )
                extrasStore.put(initialNote.id, next)
                extra = next
            },
            onDismiss = { showPageStylesSheet = false },
            onToast = onToast
        )
    }

    if (showSlashSheet) {
        SlashCommandSheet(
            onInsertSnippet = { insertAtCursor(it) },
            onDismiss = { showSlashSheet = false }
        )
    }

    if (showVoiceMemoSheet) {
        VoiceNoteRecorderSheet(
            memoState = memoState,
            memoElapsedMs = memoElapsedMs,
            onStart = { NoteAudioAndDictationManager.startVoiceMemoRecording(context, initialNote.id, onToast) },
            onPause = { NoteAudioAndDictationManager.pauseVoiceMemoRecording() },
            onResume = { NoteAudioAndDictationManager.resumeVoiceMemoRecording() },
            onRestart = { NoteAudioAndDictationManager.restartVoiceMemoRecording(context, initialNote.id, onToast) },
            onSaveAndClose = {
                val res = NoteAudioAndDictationManager.stopVoiceMemoRecording(discard = false)
                if (res != null) {
                    if (audioMemoPath.isNotBlank()) NoteAudioAndDictationManager.deleteAudioFileQuietly(audioMemoPath)
                    audioMemoPath = res.first
                    audioDurationMs = res.second
                    onToast("Voice note attached")
                }
                showVoiceMemoSheet = false
            },
            onDiscardAndClose = {
                NoteAudioAndDictationManager.stopVoiceMemoRecording(discard = true)
                showVoiceMemoSheet = false
            }
        )
    }

    if (showHtmlPreview) {
        LiveHtmlPreviewSheet(title = title, body = bodyText, style = activeStyle, onDismiss = { showHtmlPreview = false })
    }

    if (showVersionHistory) {
        VersionHistorySheet(
            versions = extra.versions,
            onRestore = { snap ->
                title = snap.title
                pushBodyChange(TextFieldValue(snap.body, TextRange(snap.body.length)))
                showVersionHistory = false
                onToast("Snapshot restored")
            },
            onDismiss = { showVersionHistory = false }
        )
    }

    if (showReminderSheet) {
        NoteReminderSheet(
            currentReminderAt = extra.reminderAtMillis,
            onSetReminder = { ts ->
                val next = extra.copy(reminderAtMillis = ts)
                extrasStore.put(initialNote.id, next)
                extra = next
                showReminderSheet = false
                onToast(if (ts > 0L) "Reminder saved" else "Reminder cleared")
            },
            onDismiss = { showReminderSheet = false }
        )
    }

    if (showVaultPinSheet) {
        VaultPinSheet(
            isSetupMode = true,
            onSubmitPin = { pin ->
                extrasStore.setVaultPin(pin)
                true
            },
            onSuccess = {
                val next = extra.copy(inVault = true)
                extrasStore.put(initialNote.id, next)
                extra = next
                showVaultPinSheet = false
                onToast("Vault PIN created & note moved")
            },
            onDismiss = { showVaultPinSheet = false }
        )
    }

    if (showMicRationale) {
        MintPermissionDialog(
            title = "Microphone Access",
            message = "Allow microphone access so SKRIPZO can dictate your script directly into the editor or record a .m4a voice note.",
            confirmLabel = "Allow Microphone",
            icon = { NoteMicIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(24.dp)) },
            onConfirm = {
                showMicRationale = false
                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = {
                showMicRationale = false
                pendingAudioAction = null
            }
        )
    }

    if (showOverlayRationale) {
        MintPermissionDialog(
            title = "Floating Window Permission",
            message = "Allow 'Display over other apps' so your script can float cleanly above your Camera app, Instagram Reels, or YouTube Shorts.",
            confirmLabel = "Open Settings",
            icon = { NoteFloatWindowIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(24.dp)) },
            onConfirm = {
                showOverlayRationale = false
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            },
            onDismiss = { showOverlayRationale = false }
        )
    }
}

@Composable
private fun EditorCircleButton(
    isActive: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(38.dp)
            .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.24f)
            .clip(CircleShape)
            .background(if (isActive) SkripzoNeuTokens.MintAccentSoft else com.example.ui.components.SkripzoNeuTokens.CardSurface)
            .border(1.dp, if (isActive) SkripzoNeuTokens.EmeraldActive else com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun StandaloneNoteChip(
    label: String,
    isMintHighlight: Boolean = false,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 10f, darkOffsetYPx = 3f, darkAlpha = 0.18f)
            .clip(RoundedCornerShape(999.dp))
            .background(if (isMintHighlight) SkripzoNeuTokens.MintAccentSoft else com.example.ui.components.SkripzoNeuTokens.CardSurface)
            .border(
                1.dp,
                if (isMintHighlight) SkripzoNeuTokens.MintRing else com.example.ui.components.SkripzoNeuTokens.Divider,
                RoundedCornerShape(999.dp)
            )
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            icon()
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = if (isMintHighlight) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isMintHighlight) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ToolbarDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(22.dp)
            .background(SkripzoNeuTokens.Divider)
    )
}

@Composable
private fun ToolbarGlyphButton(
    glyph: String,
    desc: String,
    testTag: String,
    bold: Boolean = false,
    italic: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = glyph,
            fontSize = if (glyph.length > 1) 13.5.sp else 15.5.sp,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            color = SkripzoNeuTokens.InkPrimary
        )
    }
}

@Composable
private fun ToolbarIconButton(
    desc: String,
    testTag: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun FormattedNotePreviewBody(
    body: String,
    ink: Color,
    muted: Color,
    accent: Color,
    fontFamily: FontFamily,
    onToggleChecklistLine: (Int) -> Unit
) {
    if (body.isBlank()) {
        Text("Nothing written yet.", fontSize = 15.sp, color = muted, fontFamily = fontFamily)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        body.lines().forEachIndexed { idx, raw ->
            val trimmed = raw.trimStart()
            when {
                trimmed.startsWith("# ") -> Text(
                    text = trimmed.removePrefix("# "),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                    fontFamily = fontFamily
                )
                trimmed.startsWith("☐ ") || trimmed.startsWith("☑ ") -> {
                    val checked = trimmed.startsWith("☑ ")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleChecklistLine(idx) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(19.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (checked) accent else Color.Transparent)
                                .border(1.5.dp, if (checked) accent else muted, RoundedCornerShape(5.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (checked) NoteCheckIcon(Color.White, Modifier.size(11.dp))
                        }
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = parseInlineMarkdown(trimmed.drop(2), ink),
                            fontSize = 15.sp,
                            fontFamily = fontFamily,
                            color = if (checked) muted else ink,
                            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                        )
                    }
                }
                trimmed.isEmpty() -> Spacer(Modifier.height(6.dp))
                else -> Text(
                    text = parseInlineMarkdown(raw, ink),
                    fontSize = 15.5.sp,
                    lineHeight = 24.sp,
                    color = ink,
                    fontFamily = fontFamily
                )
            }
        }
    }
}

private fun parseInlineMarkdown(line: String, ink: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < line.length) {
        when {
            line.startsWith("**", i) -> {
                val close = line.indexOf("**", i + 2)
                if (close > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = ink))
                    append(line.substring(i + 2, close))
                    pop()
                    i = close + 2
                } else {
                    append(line[i]); i++
                }
            }
            line[i] == '*' -> {
                val close = line.indexOf('*', i + 1)
                if (close > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic, color = ink))
                    append(line.substring(i + 1, close))
                    pop()
                    i = close + 1
                } else {
                    append(line[i]); i++
                }
            }
            else -> {
                append(line[i]); i++
            }
        }
    }
}

fun toggleChecklistOrBullets(text: String): String {
    if (text.isBlank()) return "☐ "
    val lines = text.lines()
    val allChecklist = lines.filter { it.isNotBlank() }.all { it.trimStart().startsWith("☐ ") || it.trimStart().startsWith("☑ ") }
    val allBullets = lines.filter { it.isNotBlank() }.all { it.trimStart().startsWith("• ") }
    return when {
        !allChecklist && !allBullets -> lines.joinToString("\n") { line ->
            if (line.isBlank()) line else "☐ ${line.trimStart()}"
        }
        allChecklist -> lines.joinToString("\n") { line ->
            if (line.isBlank()) line else "• ${line.trimStart().removePrefix("☐ ").removePrefix("☑ ")}"
        }
        else -> lines.joinToString("\n") { line ->
            if (line.isBlank()) line else line.trimStart().removePrefix("• ")
        }
    }
}
