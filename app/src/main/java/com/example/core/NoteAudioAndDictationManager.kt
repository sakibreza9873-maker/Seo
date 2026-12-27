package com.example.core

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

enum class NoteDictationState {
    IDLE,
    LISTENING,
    PAUSED
}

enum class VoiceMemoState {
    IDLE,
    RECORDING,
    PAUSED
}

/**
 * Lightweight audio & continuous voice-to-text manager for Script Notes.
 * - Smooth continuous SpeechRecognizer dictation with explicit Pause/Resume/Stop (re-arms cleanly on natural pauses).
 * - Optional lightweight .m4a (MPEG_4 + AAC-LC) audio memo recording with Pause/Resume/Stop/Done/Restart.
 * - Instant MediaPlayer playback and deterministic file cleanup + hardware release on stop/background/exit.
 */
object NoteAudioAndDictationManager {

    private val mainHandler = Handler(Looper.getMainLooper())

    // --- Dictation state ---
    private val _dictationState = MutableStateFlow(NoteDictationState.IDLE)
    val dictationState: StateFlow<NoteDictationState> = _dictationState.asStateFlow()

    private val _dictationPartial = MutableStateFlow("")
    val dictationPartial: StateFlow<String> = _dictationPartial.asStateFlow()

    private val _dictationStatus = MutableStateFlow("")
    val dictationStatus: StateFlow<String> = _dictationStatus.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var dictationAppContext: Context? = null
    private var dictationLocaleTag: String = "en-IN"
    private var onDictationCommit: ((String) -> Unit)? = null
    private var onDictationErrorToast: ((String) -> Unit)? = null
    private var rearmRunnable: Runnable? = null

    // --- Voice memo recording state (.m4a) ---
    private val _memoState = MutableStateFlow(VoiceMemoState.IDLE)
    val memoState: StateFlow<VoiceMemoState> = _memoState.asStateFlow()

    private val _memoElapsedMs = MutableStateFlow(0L)
    val memoElapsedMs: StateFlow<Long> = _memoElapsedMs.asStateFlow()

    private var mediaRecorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null
    private var activeMemoNoteId: String = ""
    private var accumulatedRecordMs: Long = 0L
    private var segmentStartMs: Long = 0L
    private var timerRunnable: Runnable? = null

    // --- Voice memo playback state ---
    private val _isPlayingMemo = MutableStateFlow(false)
    val isPlayingMemo: StateFlow<Boolean> = _isPlayingMemo.asStateFlow()

    private val _playingMemoPath = MutableStateFlow<String?>(null)
    val playingMemoPath: StateFlow<String?> = _playingMemoPath.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null

    fun hasRecordAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    // =========================================================================
    // CONTINUOUS VOICE-TO-TEXT DICTATION (Pause / Resume / Stop)
    // =========================================================================

    fun startDictation(
        context: Context,
        localeTag: String = "en-IN",
        onCommitChunk: (String) -> Unit,
        onErrorToast: (String) -> Unit
    ) {
        if (!hasRecordAudioPermission(context)) {
            onErrorToast("Microphone permission is needed for voice dictation.")
            return
        }
        stopVoiceMemoRecording(discard = true)
        stopPlayingMemo()

        dictationAppContext = context.applicationContext
        dictationLocaleTag = localeTag
        onDictationCommit = onCommitChunk
        onDictationErrorToast = onErrorToast
        _dictationState.value = NoteDictationState.LISTENING
        _dictationPartial.value = ""
        _dictationStatus.value = "Listening continuously..."
        launchRecognizerSession()
    }

    fun pauseDictation() {
        if (_dictationState.value != NoteDictationState.LISTENING) return
        _dictationState.value = NoteDictationState.PAUSED
        _dictationStatus.value = "Dictation paused — tap Resume to continue"
        val partial = _dictationPartial.value.trim()
        if (partial.isNotBlank()) {
            onDictationCommit?.invoke(partial)
        }
        _dictationPartial.value = ""
        cancelRearm()
        destroyRecognizerOnly()
    }

    fun resumeDictation() {
        if (_dictationState.value != NoteDictationState.PAUSED) return
        val ctx = dictationAppContext ?: return
        if (!hasRecordAudioPermission(ctx)) {
            stopDictation()
            onDictationErrorToast?.invoke("Microphone permission required to resume dictation.")
            return
        }
        _dictationState.value = NoteDictationState.LISTENING
        _dictationPartial.value = ""
        _dictationStatus.value = "Listening continuously..."
        launchRecognizerSession()
    }

    fun stopDictation() {
        val partial = _dictationPartial.value.trim()
        if (partial.isNotBlank()) {
            onDictationCommit?.invoke(partial)
        }
        _dictationState.value = NoteDictationState.IDLE
        _dictationPartial.value = ""
        _dictationStatus.value = ""
        cancelRearm()
        destroyRecognizerOnly()
        onDictationCommit = null
        onDictationErrorToast = null
    }

    private fun cancelRearm() {
        rearmRunnable?.let { mainHandler.removeCallbacks(it) }
        rearmRunnable = null
    }

    private fun destroyRecognizerOnly() {
        runCatching { speechRecognizer?.stopListening() }
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }

    private fun scheduleRearm(delayMs: Long = 180L) {
        cancelRearm()
        if (_dictationState.value != NoteDictationState.LISTENING) return
        val runnable = Runnable {
            if (_dictationState.value == NoteDictationState.LISTENING) {
                launchRecognizerSession()
            }
        }
        rearmRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun launchRecognizerSession() {
        val ctx = dictationAppContext ?: return
        destroyRecognizerOnly()

        if (!runCatching { SpeechRecognizer.isRecognitionAvailable(ctx) }.getOrDefault(false)) {
            _dictationState.value = NoteDictationState.IDLE
            _dictationStatus.value = ""
            onDictationErrorToast?.invoke("Speech recognition service is not installed on this device.")
            return
        }

        val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(ctx) }.getOrNull()
        if (recognizer == null) {
            _dictationState.value = NoteDictationState.IDLE
            _dictationStatus.value = ""
            onDictationErrorToast?.invoke("Unable to initialize microphone speech recognizer.")
            return
        }

        speechRecognizer = recognizer
        var sessionPartial = ""

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (_dictationState.value == NoteDictationState.LISTENING) {
                    _dictationStatus.value = "Listening continuously..."
                }
            }

            override fun onBeginningOfSpeech() {
                if (_dictationState.value == NoteDictationState.LISTENING) {
                    _dictationStatus.value = "Capturing voice..."
                }
            }

            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                if (_dictationState.value == NoteDictationState.LISTENING) {
                    _dictationStatus.value = "Processing phrase..."
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val p = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (p.isNotBlank() && _dictationState.value == NoteDictationState.LISTENING) {
                    sessionPartial = p
                    _dictationPartial.value = p
                }
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                    .ifBlank { sessionPartial }
                _dictationPartial.value = ""
                if (text.isNotBlank()) {
                    onDictationCommit?.invoke(text)
                }
                if (_dictationState.value == NoteDictationState.LISTENING) {
                    scheduleRearm(180L)
                }
            }

            override fun onError(error: Int) {
                val fallback = sessionPartial.trim()
                _dictationPartial.value = ""
                if (fallback.isNotBlank()) {
                    onDictationCommit?.invoke(fallback)
                }
                if (_dictationState.value != NoteDictationState.LISTENING) return

                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        // Continuous dictation: seamlessly re-arm during brief silent pauses
                        _dictationStatus.value = "Listening (waiting for voice)..."
                        scheduleRearm(220L)
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        scheduleRearm(400L)
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        stopDictation()
                        onDictationErrorToast?.invoke("Microphone permission is required for voice dictation.")
                    }
                    else -> {
                        _dictationState.value = NoteDictationState.PAUSED
                        _dictationStatus.value = "Paused — tap Resume to continue speaking"
                        destroyRecognizerOnly()
                    }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, dictationLocaleTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { recognizer.startListening(intent) }.onFailure {
            stopDictation()
            onDictationErrorToast?.invoke("Voice recognition could not start.")
        }
    }

    // =========================================================================
    // LIGHTWEIGHT .M4A VOICE MEMO (Record / Pause / Resume / Stop / Done / Restart)
    // =========================================================================

    fun startVoiceMemoRecording(
        context: Context,
        noteId: String,
        onError: (String) -> Unit
    ) {
        if (!hasRecordAudioPermission(context)) {
            onError("Microphone permission is needed to record an audio memo.")
            return
        }
        stopDictation()
        stopPlayingMemo()
        stopVoiceMemoRecording(discard = true)

        val dir = File(context.applicationContext.filesDir, "voice_memos")
        if (!dir.exists()) dir.mkdirs()
        val outFile = File(dir, "memo_${noteId.take(18)}_${System.currentTimeMillis()}.m4a")

        val recorder = runCatching {
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context.applicationContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(44100)
            r.setAudioEncodingBitRate(64_000)
            r.setOutputFile(outFile.absolutePath)
            r.prepare()
            r.start()
            r
        }.getOrElse { err ->
            runCatching { outFile.delete() }
            onError(err.localizedMessage ?: "Unable to start audio memo recorder.")
            return
        }

        mediaRecorder = recorder
        activeRecordingFile = outFile
        activeMemoNoteId = noteId
        accumulatedRecordMs = 0L
        segmentStartMs = System.currentTimeMillis()
        _memoElapsedMs.value = 0L
        _memoState.value = VoiceMemoState.RECORDING
        startTimerTicker()
    }

    fun pauseVoiceMemoRecording() {
        if (_memoState.value != VoiceMemoState.RECORDING) return
        runCatching {
            mediaRecorder?.pause()
            accumulatedRecordMs += (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L)
            _memoElapsedMs.value = accumulatedRecordMs
            _memoState.value = VoiceMemoState.PAUSED
            stopTimerTicker()
        }
    }

    fun resumeVoiceMemoRecording() {
        if (_memoState.value != VoiceMemoState.PAUSED) return
        runCatching {
            mediaRecorder?.resume()
            segmentStartMs = System.currentTimeMillis()
            _memoState.value = VoiceMemoState.RECORDING
            startTimerTicker()
        }
    }

    fun restartVoiceMemoRecording(
        context: Context,
        noteId: String,
        onError: (String) -> Unit
    ) {
        stopVoiceMemoRecording(discard = true)
        startVoiceMemoRecording(context, noteId, onError)
    }

    /**
     * Stops the current .m4a recording and returns (filePath, durationMs) when kept,
     * or null if discarded/empty.
     */
    fun stopVoiceMemoRecording(discard: Boolean = false): Pair<String, Long>? {
        stopTimerTicker()
        val finalElapsed = when (_memoState.value) {
            VoiceMemoState.RECORDING -> accumulatedRecordMs + (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L)
            VoiceMemoState.PAUSED -> accumulatedRecordMs
            VoiceMemoState.IDLE -> 0L
        }
        val rec = mediaRecorder
        val file = activeRecordingFile
        mediaRecorder = null
        activeRecordingFile = null
        accumulatedRecordMs = 0L
        _memoElapsedMs.value = 0L
        _memoState.value = VoiceMemoState.IDLE

        if (rec != null) {
            runCatching { rec.stop() }
            runCatching { rec.reset() }
            runCatching { rec.release() }
        }

        if (discard || file == null || !file.exists() || file.length() <= 0L) {
            runCatching { file?.delete() }
            return null
        }
        return file.absolutePath to finalElapsed.coerceAtLeast(500L)
    }

    private fun startTimerTicker() {
        stopTimerTicker()
        val ticker = object : Runnable {
            override fun run() {
                if (_memoState.value == VoiceMemoState.RECORDING) {
                    val elapsed = accumulatedRecordMs + (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L)
                    _memoElapsedMs.value = elapsed
                    mainHandler.postDelayed(this, 200L)
                }
            }
        }
        timerRunnable = ticker
        mainHandler.post(ticker)
    }

    private fun stopTimerTicker() {
        timerRunnable?.let { mainHandler.removeCallbacks(it) }
        timerRunnable = null
    }

    // =========================================================================
    // VOICE MEMO PLAYBACK + CLEANUP
    // =========================================================================

    fun togglePlayMemo(path: String, onError: (String) -> Unit) {
        if (path.isBlank()) return
        val file = File(path)
        if (!file.exists()) {
            onError("Saved audio memo file could not be found.")
            return
        }

        if (_isPlayingMemo.value && _playingMemoPath.value == path) {
            stopPlayingMemo()
            return
        }

        stopDictation()
        stopPlayingMemo()

        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayingMemo()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayingMemo()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            _playingMemoPath.value = path
            _isPlayingMemo.value = true
        }.onFailure {
            stopPlayingMemo()
            onError("Unable to play audio memo.")
        }
    }

    fun stopPlayingMemo() {
        val mp = mediaPlayer
        mediaPlayer = null
        _isPlayingMemo.value = false
        _playingMemoPath.value = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    fun deleteAudioFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        if (_playingMemoPath.value == path) {
            stopPlayingMemo()
        }
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    fun formatMillis(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "${mins}:${secs.toString().padStart(2, '0')}"
    }

    /**
     * Strict cleanup called on Pause, Stop, Close, backgrounding, or screen exit.
     */
    fun releaseAll(discardActiveMemoRecording: Boolean = false) {
        stopDictation()
        if (_memoState.value != VoiceMemoState.IDLE) {
            stopVoiceMemoRecording(discard = discardActiveMemoRecording)
        }
        stopPlayingMemo()
    }
}
