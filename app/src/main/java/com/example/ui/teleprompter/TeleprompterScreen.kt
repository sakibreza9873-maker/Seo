package com.example.ui.teleprompter

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.SkripzoTtsManager
import com.example.data.local.ScriptNoteEntity
import com.example.teleprompter.TeleprompterDocument
import com.example.teleprompter.TeleprompterOverlayManager
import com.example.teleprompter.TeleprompterPrefsStore
import com.example.teleprompter.TeleprompterSettings
import com.example.teleprompter.TeleprompterTextAlign
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import com.example.ui.notes.MintNoteBottomSheet
import com.example.ui.notes.MintNoteSheetHeader
import com.example.ui.notes.MintNoteThreePartSheet
import com.example.ui.notes.MintPermissionDialog
import com.example.ui.notes.MintPrimaryEmeraldButton
import com.example.ui.notes.NoteBackArrowIcon
import com.example.ui.notes.NoteEyeIcon
import com.example.ui.notes.NoteEyeOffIcon
import com.example.ui.notes.NoteFlipVIcon
import com.example.ui.notes.NoteFloatWindowIcon
import com.example.ui.notes.NoteMicIcon
import com.example.ui.notes.NoteMirrorHIcon
import com.example.ui.notes.NotePauseFilledIcon
import com.example.ui.notes.NotePlayFilledIcon
import com.example.ui.notes.NoteRestartIcon
import com.example.ui.notes.NoteSlidersIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun TeleprompterScreen(
    document: TeleprompterDocument,
    availableNotes: List<ScriptNoteEntity>,
    currentCreateDraftScript: String,
    onUpdateActiveDocument: (TeleprompterDocument) -> Unit,
    onToast: (String) -> Unit,
    onClose: () -> Unit
) {
    SkripzoLightSystemBarsEffect()
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val prefsStore = remember(context) { TeleprompterPrefsStore(context) }

    var settings by remember { mutableStateOf(prefsStore.loadSettings()) }
    var isPlaying by remember { mutableStateOf(false) }
    var isHudMode by remember { mutableStateOf(false) }
    var countdownRemaining by remember { mutableIntStateOf(0) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showOverlayRationale by remember { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }
    var isVoiceDetected by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState(initial = remember(document.id) { prefsStore.getScrollOffset(document.id) })

    val wordCount = remember(document.body) {
        document.body.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val estSec = remember(wordCount, settings.speedMultiplier) {
        if (wordCount == 0) 0
        else ((wordCount * 60f) / (135f * settings.speedMultiplier.coerceAtLeast(0.1f))).roundToInt().coerceAtLeast(1)
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val next = settings.copy(offlineVoiceSync = true).clamped()
            settings = next
            prefsStore.saveSettings(next)
            onToast("Offline Voice-Sync enabled")
        } else {
            onToast("Microphone permission is needed for Voice-Sync Scroll.")
        }
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun toggleVoiceSync() {
        if (settings.offlineVoiceSync) {
            val next = settings.copy(offlineVoiceSync = false).clamped()
            settings = next
            prefsStore.saveSettings(next)
            isVoiceDetected = false
        } else if (hasMicPermission()) {
            val next = settings.copy(offlineVoiceSync = true).clamped()
            settings = next
            prefsStore.saveSettings(next)
            onToast("Voice-Sync Scroll active — speak to scroll")
        } else {
            showMicRationale = true
        }
    }

    fun startOrPause() {
        if (isPlaying || countdownRemaining > 0) {
            isPlaying = false
            countdownRemaining = 0
        } else if (settings.countdownSeconds > 0) {
            countdownRemaining = settings.countdownSeconds
        } else {
            isPlaying = true
        }
    }

    fun launchFloatingWindow() {
        if (!TeleprompterOverlayManager.canDrawOverlays(context)) {
            showOverlayRationale = true
            return
        }
        isPlaying = false
        countdownRemaining = 0
        val ok = TeleprompterOverlayManager.showOverlayWithService(
            context = context,
            document = document,
            settings = settings,
            initialScrollY = scrollState.value
        )
        onToast(if (ok) "Floating window opened" else "Enable 'Display over other apps' permission.")
    }

    fun adjustSpeed(delta: Float) {
        val next = settings.copy(speedMultiplier = settings.speedMultiplier + delta).clamped()
        settings = next
        prefsStore.saveSettings(next)
    }

    // Back handler exits cleanly
    BackHandler {
        isPlaying = false
        countdownRemaining = 0
        prefsStore.saveScrollOffset(document.id, scrollState.value)
        onClose()
    }

    // Keep screen awake strictly while playing or counting down
    DisposableEffect(isPlaying, countdownRemaining) {
        view.keepScreenOn = isPlaying || countdownRemaining > 0
        onDispose { view.keepScreenOn = false }
    }

    DisposableEffect(Unit) {
        onDispose {
            SkripzoTtsManager.stop()
            prefsStore.saveScrollOffset(document.id, scrollState.value)
        }
    }

    // 3-2-1 Countdown coroutine
    LaunchedEffect(countdownRemaining) {
        if (countdownRemaining > 0) {
            delay(950L)
            if (countdownRemaining == 1) {
                countdownRemaining = 0
                isPlaying = true
            } else {
                countdownRemaining -= 1
            }
        }
    }

    // Offline Voice-Sync Scroll: local AudioRecord RMS amplitude monitor (releases hardware cleanly on stop/dispose)
    LaunchedEffect(settings.offlineVoiceSync, isPlaying) {
        if (!settings.offlineVoiceSync || !isPlaying || !hasMicPermission()) {
            isVoiceDetected = false
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            var recorder: AudioRecord? = null
            try {
                val sampleRate = 16000
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)
                @SuppressLint("MissingPermission")
                val r = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
                if (r.state != AudioRecord.STATE_INITIALIZED) {
                    r.release()
                    return@withContext
                }
                recorder = r
                val buffer = ShortArray(minBuf / 2)
                r.startRecording()
                var lastSpeechAtMs = 0L
                while (isActive) {
                    val read = r.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val s = buffer[i].toDouble()
                            sumSq += s * s
                        }
                        val rms = sqrt(sumSq / read)
                        val now = System.currentTimeMillis()
                        if (rms >= 480.0) {
                            lastSpeechAtMs = now
                        }
                        isVoiceDetected = (now - lastSpeechAtMs) <= 450L
                    }
                    delay(40L)
                }
            } catch (_: Exception) {
                isVoiceDetected = false
            } finally {
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
                isVoiceDetected = false
            }
        }
    }

    // Smooth 60fps auto-scroll loop
    LaunchedEffect(isPlaying, settings.speedMultiplier, settings.offlineVoiceSync, isVoiceDetected) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        var carry = 0f
        while (isActive && isPlaying) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.06f)
                lastNanos = frameNanos
                val shouldAdvance = !settings.offlineVoiceSync || isVoiceDetected
                if (shouldAdvance) {
                    val pxPerSec = 58f * settings.speedMultiplier
                    carry += pxPerSec * dtSec
                    val step = carry.toInt()
                    if (step >= 1) {
                        carry -= step
                        val next = (scrollState.value + step).coerceAtMost(scrollState.maxValue)
                        scrollState.dispatchRawDelta((next - scrollState.value).toFloat())
                        if (next >= scrollState.maxValue && scrollState.maxValue > 0) {
                            isPlaying = false
                        }
                    }
                }
            }
        }
    }

    val fmtSpeed = "%.1fx".format(Locale.US, settings.speedMultiplier)
    val marginDp = if (settings.narrowCameraMargins) 42.dp else 18.dp
    val canvasBg = if (settings.highContrastDark) Color(0xFF0E1B16) else SkripzoNeuTokens.Canvas
    val canvasInk = if (settings.highContrastDark) Color(0xFFF3FBF8) else SkripzoNeuTokens.InkPrimary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBg)
    ) {
        if (!settings.highContrastDark) {
            SkripzoNeuCanvasBackground(modifier = Modifier.fillMaxSize()) {}
        }

        // Reading Viewport
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .clickable(enabled = isHudMode) { isHudMode = false }
        ) {
            val viewportHeight = maxHeight
            val eyeLineTop = viewportHeight * 0.25f

            // Lens-Proximity Eye-Line Marker band with emerald ◀ / ▶ side triangles
            if (settings.showFocusBand) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .offset { IntOffset(0, eyeLineTop.roundToPx()) }
                        .height(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SkripzoNeuTokens.MintAccentSoft.copy(alpha = if (settings.highContrastDark) 0.16f else 0.72f))
                ) {
                    val emeraldActive = SkripzoNeuTokens.EmeraldActive
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cy = size.height / 2f
                        val triW = 9.dp.toPx()
                        val triH = 7.dp.toPx()
                        val left = Path().apply {
                            moveTo(2.dp.toPx() + triW, cy)
                            lineTo(2.dp.toPx(), cy - triH)
                            lineTo(2.dp.toPx(), cy + triH)
                            close()
                        }
                        val right = Path().apply {
                            moveTo(size.width - 2.dp.toPx() - triW, cy)
                            lineTo(size.width - 2.dp.toPx(), cy - triH)
                            lineTo(size.width - 2.dp.toPx(), cy + triH)
                            close()
                        }
                        drawPath(left, emeraldActive)
                        drawPath(right, emeraldActive)
                    }
                }
            }

            // Scrollable script text with Mirror H / Flip V
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = if (settings.mirrorHorizontal) -1f else 1f
                        scaleY = if (settings.mirrorVertical) -1f else 1f
                    }
                    .verticalScroll(scrollState)
                    .padding(horizontal = marginDp)
                    .padding(top = eyeLineTop + 12.dp, bottom = viewportHeight * 0.65f)
            ) {
                Text(
                    text = document.body.ifBlank {
                        "No script loaded yet.\n\nOpen Script Notes to write a script or paste your draft in Create Studio, then tap Play to launch this teleprompter."
                    },
                    fontSize = settings.fontSizeSp.sp,
                    lineHeight = (settings.fontSizeSp * settings.lineSpacingMult).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = canvasInk,
                    textAlign = when (settings.textAlign) {
                        TeleprompterTextAlign.START -> TextAlign.Start
                        TeleprompterTextAlign.CENTER -> TextAlign.Center
                        TeleprompterTextAlign.END -> TextAlign.End
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Countdown overlay (3 -> 2 -> 1)
        if (countdownRemaining > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0E231C).copy(alpha = 0.25f))
                    .clickable { countdownRemaining = 0 },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 28f, darkOffsetYPx = 10f, darkAlpha = 0.30f)
                        .clip(CircleShape)
                        .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                        .border(3.dp, SkripzoNeuTokens.EmeraldActive, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = countdownRemaining.toString(),
                        fontSize = 54.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SkripzoNeuTokens.EmeraldActive
                    )
                }
            }
        }

        // IMAGE 4 TOP BAR (hidden in HUD mode)
        AnimatedVisibility(
            visible = !isHudMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .fillMaxWidth()
                .widthIn(max = 600.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(canvasBg.copy(alpha = 0.88f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TpCircleButton(
                    onClick = {
                        isPlaying = false
                        countdownRemaining = 0
                        prefsStore.saveScrollOffset(document.id, scrollState.value)
                        onClose()
                    },
                    testTag = "teleprompter_back_btn"
                ) {
                    NoteBackArrowIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(19.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = document.title.ifBlank { "Creator Script" },
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = canvasInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "~${estSec}s • $fmtSpeed • ${settings.fontSizeSp}sp" +
                            if (settings.offlineVoiceSync) " • Mic" else "",
                        fontSize = 11.5.sp,
                        color = if (isVoiceDetected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkSecondary,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(6.dp))
                TpCircleButton(
                    onClick = { launchFloatingWindow() },
                    testTag = "teleprompter_float_btn"
                ) {
                    NoteFloatWindowIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                TpCircleButton(
                    onClick = {
                        isHudMode = true
                        onToast("HUD Mode — tap screen to show controls")
                    },
                    testTag = "teleprompter_hud_btn"
                ) {
                    NoteEyeIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                TpCircleButton(
                    onClick = { showSettingsSheet = true },
                    testTag = "teleprompter_settings_btn"
                ) {
                    NoteSlidersIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(18.dp))
                }
            }
        }

        // IMAGE 4 BOTTOM DOCKED RAISED WHITE PILL BAR + MICRO-FOOTER BUFFER (hidden in HUD mode)
        val dockBottomClearance = com.example.ui.components.rememberSkripzoSheetBottomClearance(
            extraGesturePadding = 12.dp,
            extraThreeButtonPadding = 12.dp,
            extraImePadding = 8.dp,
            fallbackMinClearance = 18.dp
        )
        AnimatedVisibility(
            visible = !isHudMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = dockBottomClearance)
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 24f, darkOffsetYPx = 8f, darkAlpha = 0.28f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                        .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Restart
                    TpDockIconBtn(
                        testTag = "teleprompter_restart_btn",
                        onClick = {
                            isPlaying = false
                            countdownRemaining = 0
                            scope.launch { scrollState.animateScrollTo(0) }
                        }
                    ) {
                        NoteRestartIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(20.dp))
                    }

                    // Recessed speed stepper: − 1.2x +
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SkripzoNeuTokens.RecessedTrack)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) { adjustSpeed(-0.1f) }
                                .testTag("teleprompter_speed_minus"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("−", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.InkPrimary)
                        }
                        Text(
                            text = fmtSpeed,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SkripzoNeuTokens.InkPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) { adjustSpeed(+0.1f) }
                                .testTag("teleprompter_speed_plus"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.InkPrimary)
                        }
                    }

                    // Large circular emerald Play / Pause
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(56.dp)
                            .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 18f, darkOffsetYPx = 6f, darkAlpha = 0.34f, lightAlpha = 0f)
                            .clip(CircleShape)
                            .background(SkripzoNeuTokens.EmeraldActive)
                            .clickable(role = Role.Button) { startOrPause() }
                            .testTag("teleprompter_play_pause_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isPlaying || countdownRemaining > 0) {
                            NotePauseFilledIcon(Color.White, Modifier.size(22.dp))
                        } else {
                            NotePlayFilledIcon(Color.White, Modifier.size(22.dp))
                        }
                    }

                    // Mirror H
                    TpDockIconBtn(
                        isActive = settings.mirrorHorizontal,
                        testTag = "teleprompter_mirror_h_btn",
                        onClick = {
                            val next = settings.copy(mirrorHorizontal = !settings.mirrorHorizontal).clamped()
                            settings = next
                            prefsStore.saveSettings(next)
                        }
                    ) {
                        NoteMirrorHIcon(
                            color = if (settings.mirrorHorizontal) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Voice-Sync Mic
                    TpDockIconBtn(
                        isActive = settings.offlineVoiceSync,
                        testTag = "teleprompter_voice_sync_btn",
                        onClick = { toggleVoiceSync() }
                    ) {
                        NoteMicIcon(
                            color = if (settings.offlineVoiceSync) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                com.example.ui.components.SkripzoBrandingMicroFooter(
                    text = com.example.ui.components.SKRIPZO_FOOTER_COMPACT,
                    topSpacing = 6.dp,
                    textColor = canvasInk.copy(alpha = 0.55f),
                    tag = "teleprompter_dock_micro_footer"
                )
            }
        }
    }

    // IMAGE 5 — Teleprompter Settings Bottom Sheet
    if (showSettingsSheet) {
        TeleprompterSettingsSheet(
            initialSettings = settings,
            onApply = { updated ->
                val needsMicPerm = updated.offlineVoiceSync && !hasMicPermission()
                val safeUpdated = if (needsMicPerm) updated.copy(offlineVoiceSync = false) else updated
                settings = safeUpdated.clamped()
                prefsStore.saveSettings(settings)
                showSettingsSheet = false
                if (needsMicPerm) showMicRationale = true
            },
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showOverlayRationale) {
        MintPermissionDialog(
            title = "Floating Window Permission",
            message = "Allow 'Display over other apps' so your script floats smoothly above your Camera app, Instagram Reels, or YouTube Shorts.",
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

    if (showMicRationale) {
        MintPermissionDialog(
            title = "Offline Voice-Sync Scroll",
            message = "Allow microphone access so SKRIPZO detects when you speak and automatically pauses scrolling during silent breaks. Audio never leaves your device.",
            confirmLabel = "Allow Microphone",
            icon = { NoteMicIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(24.dp)) },
            onConfirm = {
                showMicRationale = false
                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = { showMicRationale = false }
        )
    }
}

@Composable
private fun TeleprompterSettingsSheet(
    initialSettings: TeleprompterSettings,
    onApply: (TeleprompterSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(initialSettings) { mutableStateOf(initialSettings) }

    MintNoteThreePartSheet(
        onDismiss = onDismiss,
        maxHeightFraction = 0.92f,
        header = {
            MintNoteSheetHeader(
                icon = { NoteSlidersIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(20.dp)) },
                title = "Teleprompter Settings",
                subtitle = "Adjust scrolling and display preferences",
                onClose = onDismiss,
                closeTag = "tp_settings_close_btn"
            )
        },
        footer = {
            MintPrimaryEmeraldButton(
                text = "Apply Settings",
                onClick = { onApply(draft) },
                modifier = Modifier.testTag("tp_settings_apply_btn")
            )
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Scroll Speed card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .skripzoNeuShadow(cornerRadius = 18.dp, darkBlurPx = 14f, darkOffsetYPx = 4f, darkAlpha = 0.20f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                    .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Scroll Speed", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.InkPrimary)
                    StepperPill(
                        valueLabel = "%.1fx".format(Locale.US, draft.speedMultiplier),
                        onMinus = { draft = draft.copy(speedMultiplier = draft.speedMultiplier - 0.1f).clamped() },
                        onPlus = { draft = draft.copy(speedMultiplier = draft.speedMultiplier + 0.1f).clamped() }
                    )
                }
                Slider(
                    value = draft.speedMultiplier,
                    onValueChange = { draft = draft.copy(speedMultiplier = it).clamped() },
                    valueRange = 0.1f..5.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = SkripzoNeuTokens.EmeraldActive,
                        activeTrackColor = SkripzoNeuTokens.EmeraldActive,
                        inactiveTrackColor = SkripzoNeuTokens.RecessedTrack
                    )
                )
            }

            // Script Font Size card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .skripzoNeuShadow(cornerRadius = 18.dp, darkBlurPx = 14f, darkOffsetYPx = 4f, darkAlpha = 0.20f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                    .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Script Font Size", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.InkPrimary)
                    StepperPill(
                        valueLabel = "${draft.fontSizeSp} sp",
                        onMinus = { draft = draft.copy(fontSizeSp = draft.fontSizeSp - 2).clamped() },
                        onPlus = { draft = draft.copy(fontSizeSp = draft.fontSizeSp + 2).clamped() }
                    )
                }
                Slider(
                    value = draft.fontSizeSp.toFloat(),
                    onValueChange = { draft = draft.copy(fontSizeSp = it.roundToInt()).clamped() },
                    valueRange = 12f..60f,
                    colors = SliderDefaults.colors(
                        thumbColor = SkripzoNeuTokens.EmeraldActive,
                        activeTrackColor = SkripzoNeuTokens.EmeraldActive,
                        inactiveTrackColor = SkripzoNeuTokens.RecessedTrack
                    )
                )
            }

            // Side-by-side Mirror H & Flip V toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MirrorToggleCard(
                    label = "Mirror H",
                    active = draft.mirrorHorizontal,
                    modifier = Modifier.weight(1f),
                    icon = {
                        NoteMirrorHIcon(
                            color = if (draft.mirrorHorizontal) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = { draft = draft.copy(mirrorHorizontal = !draft.mirrorHorizontal) }
                )
                MirrorToggleCard(
                    label = "Flip V",
                    active = draft.mirrorVertical,
                    modifier = Modifier.weight(1f),
                    icon = {
                        NoteFlipVIcon(
                            color = if (draft.mirrorVertical) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = { draft = draft.copy(mirrorVertical = !draft.mirrorVertical) }
                )
            }

            // 4 Switch rows inside crisp white card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .skripzoNeuShadow(cornerRadius = 18.dp, darkBlurPx = 14f, darkOffsetYPx = 4f, darkAlpha = 0.20f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                    .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                SettingSwitchRow(
                    title = "Lens-Proximity Eye-Line Marker",
                    checked = draft.showFocusBand,
                    onCheckedChange = { draft = draft.copy(showFocusBand = it) }
                )
                HorizontalDivider(color = SkripzoNeuTokens.Divider)
                SettingSwitchRow(
                    title = "Narrow Camera Margins",
                    checked = draft.narrowCameraMargins,
                    onCheckedChange = { draft = draft.copy(narrowCameraMargins = it) }
                )
                HorizontalDivider(color = SkripzoNeuTokens.Divider)
                SettingSwitchRow(
                    title = "3-Second Countdown Cue",
                    checked = draft.countdownSeconds > 0,
                    onCheckedChange = { draft = draft.copy(countdownSeconds = if (it) 3 else 0) }
                )
                HorizontalDivider(color = SkripzoNeuTokens.Divider)
                SettingSwitchRow(
                    title = "Offline Voice-Sync Scroll",
                    checked = draft.offlineVoiceSync,
                    onCheckedChange = { draft = draft.copy(offlineVoiceSync = it) }
                )
            }
        }
    }
}

@Composable
private fun StepperPill(
    valueLabel: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(SkripzoNeuTokens.RecessedTrack)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(30.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onMinus),
            contentAlignment = Alignment.Center
        ) {
            Text("−", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.InkPrimary)
        }
        Text(
            text = valueLabel,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = SkripzoNeuTokens.InkPrimary,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(30.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onPlus),
            contentAlignment = Alignment.Center
        ) {
            Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.InkPrimary)
        }
    }
}

@Composable
private fun MirrorToggleCard(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .skripzoNeuShadow(cornerRadius = 16.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.20f)
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) SkripzoNeuTokens.MintAccentSoft else com.example.ui.components.SkripzoNeuTokens.CardSurface)
            .border(1.5.dp, if (active) SkripzoNeuTokens.EmeraldActive else com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        icon()
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkPrimary
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = SkripzoNeuTokens.InkPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SkripzoNeuTokens.EmeraldActive,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = SkripzoNeuTokens.RecessedTrack,
                uncheckedBorderColor = SkripzoNeuTokens.ChipBorder
            )
        )
    }
}

@Composable
private fun TpCircleButton(
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.24f)
            .clip(CircleShape)
            .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
            .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun TpDockIconBtn(
    isActive: Boolean = false,
    testTag: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(42.dp)
            .clip(CircleShape)
            .background(if (isActive) SkripzoNeuTokens.MintAccentSoft else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
