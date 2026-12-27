package com.example.core

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.ai.ScanIqEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class TtsSafetyVerdict(
    val allowed: Boolean,
    val hardBlocked: Boolean = false,
    val ruleIds: List<String> = emptyList(),
    val message: String = ""
)

/**
 * Universal, single-mutex TextToSpeech engine for SKRIPZO ("Listen" / "Mute (Band)").
 * - Enforces ScanIQ hard safety guardrails before reading public SEO assets or unverified scripts.
 * - Supports Hindi, Hinglish, and English locale mapping and playback speed presets (0.85x, 1.0x, 1.2x).
 * - Guarantees zero overlapping audio and immediate release on pause, mute, background, or screen exit.
 */
object SkripzoTtsManager {

    val SPEECH_RATES = listOf(0.85f, 1.0f, 1.2f)

    private val _activeUtteranceKey = MutableStateFlow<String?>(null)
    val activeUtteranceKey: StateFlow<String?> = _activeUtteranceKey.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _speechRate = MutableStateFlow(1.0f)
    val speechRate: StateFlow<Float> = _speechRate.asStateFlow()

    @Volatile
    private var tts: TextToSpeech? = null
    @Volatile
    private var isEngineReady: Boolean = false
    @Volatile
    private var pendingSpeak: PendingUtterance? = null

    private data class PendingUtterance(
        val key: String,
        val spokenText: String,
        val locale: Locale
    )

    fun evaluateTtsSafety(
        text: String,
        isPublicSeoField: Boolean,
        selfVerified: Boolean
    ): TtsSafetyVerdict {
        val clean = text.trim()
        if (clean.isBlank()) {
            return TtsSafetyVerdict(
                allowed = false,
                message = "Nothing to read aloud yet."
            )
        }

        val findings = ScanIqEngine.scanFindings(
            rawScript = if (isPublicSeoField) "" else clean,
            draftTitles = if (isPublicSeoField) listOf(clean) else emptyList(),
            draftDescription = "",
            draftHashtags = emptyList(),
            draftKeywords = emptyList()
        )
        val hardFindings = findings.filter { it.isHardBlock }
        if (hardFindings.isNotEmpty()) {
            val rules = hardFindings.map { it.ruleId.ifBlank { it.categoryId } }.distinct()
            if (isPublicSeoField || !selfVerified) {
                return TtsSafetyVerdict(
                    allowed = false,
                    hardBlocked = true,
                    ruleIds = rules,
                    message = "Audio readback blocked by ScanIQ (${rules.joinToString(", ")}). Fix risky phrases or review in ScanIQ."
                )
            }
        }

        val medFindings = findings.filter { it.ruleId == "MED_CLAIM_04" }
        if (medFindings.isNotEmpty() && isPublicSeoField && !selfVerified) {
            return TtsSafetyVerdict(
                allowed = false,
                hardBlocked = false,
                ruleIds = listOf("MED_CLAIM_04"),
                message = "Unverified medical claim detected by ScanIQ. Fix or Self-Verify in ScanIQ before audio readback."
            )
        }

        return TtsSafetyVerdict(allowed = true)
    }

    fun resolveTtsLocale(languageLabel: String): Locale {
        val normalized = languageLabel.trim().lowercase(Locale.ROOT)
        return when {
            normalized.contains("hindi") && !normalized.contains("hinglish") -> Locale("hi", "IN")
            normalized.contains("hinglish") -> Locale("en", "IN")
            normalized.contains("english (us)") || normalized == "us english" -> Locale.US
            else -> Locale("en", "IN")
        }
    }

    fun formatTextForSpeech(rawText: String): String {
        return rawText
            .replace(Regex("""\[(\d{1,2}:\d{2}(?::\d{2})?)\]"""), " ")
            .replace("#", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(3600)
    }

    fun toggleMute(onMessage: ((String) -> Unit)? = null): Boolean {
        val nextMuted = !_isMuted.value
        _isMuted.value = nextMuted
        if (nextMuted) {
            stop()
            onMessage?.invoke("Audio muted (Band)")
        } else {
            onMessage?.invoke("Audio unmuted")
        }
        return nextMuted
    }

    fun setMuted(muted: Boolean) {
        _isMuted.value = muted
        if (muted) stop()
    }

    fun cycleSpeechRate(): Float {
        val current = _speechRate.value
        val idx = SPEECH_RATES.indexOfFirst { kotlin.math.abs(it - current) < 0.05f }
        val next = SPEECH_RATES[(idx + 1) % SPEECH_RATES.size]
        _speechRate.value = next
        runCatching { tts?.setSpeechRate(next) }
        return next
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.75f, 1.5f)
        _speechRate.value = clamped
        runCatching { tts?.setSpeechRate(clamped) }
    }

    fun toggleSpeak(
        context: Context,
        utteranceKey: String,
        text: String,
        languageLabel: String = "English",
        isPublicSeoField: Boolean = true,
        selfVerified: Boolean = false,
        onBlockedByScanIq: (TtsSafetyVerdict) -> Unit = {},
        onStatusMessage: (String) -> Unit = {}
    ) {
        if (_activeUtteranceKey.value == utteranceKey && _isSpeaking.value) {
            stop()
            return
        }

        if (_isMuted.value) {
            onStatusMessage("Audio is muted. Tap Unmute to listen.")
            return
        }

        val safety = evaluateTtsSafety(
            text = text,
            isPublicSeoField = isPublicSeoField,
            selfVerified = selfVerified
        )
        if (!safety.allowed) {
            stop()
            onBlockedByScanIq(safety)
            return
        }

        val spoken = formatTextForSpeech(text)
        if (spoken.isBlank()) {
            onStatusMessage("Nothing to read aloud.")
            return
        }

        val locale = resolveTtsLocale(languageLabel)
        stop()
        speakInternal(context.applicationContext, utteranceKey, spoken, locale, onStatusMessage)
    }

    @Synchronized
    private fun speakInternal(
        appContext: Context,
        utteranceKey: String,
        spokenText: String,
        locale: Locale,
        onStatusMessage: (String) -> Unit
    ) {
        val existing = tts
        if (existing != null && isEngineReady) {
            dispatchUtterance(existing, utteranceKey, spokenText, locale, onStatusMessage)
            return
        }

        pendingSpeak = PendingUtterance(utteranceKey, spokenText, locale)
        if (existing == null) {
            runCatching {
                var createdRef: TextToSpeech? = null
                val engine = TextToSpeech(appContext) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        isEngineReady = true
                        createdRef?.let { readyEngine ->
                            attachProgressListener(readyEngine)
                            val pending = pendingSpeak
                            pendingSpeak = null
                            if (pending != null && !_isMuted.value) {
                                dispatchUtterance(readyEngine, pending.key, pending.spokenText, pending.locale, onStatusMessage)
                            }
                        }
                    } else {
                        isEngineReady = false
                        pendingSpeak = null
                        _activeUtteranceKey.value = null
                        _isSpeaking.value = false
                        onStatusMessage("Text-to-Speech engine unavailable on this device.")
                    }
                }
                createdRef = engine
                tts = engine
            }.onFailure {
                isEngineReady = false
                pendingSpeak = null
                _activeUtteranceKey.value = null
                _isSpeaking.value = false
                onStatusMessage("Unable to initialize Text-to-Speech.")
            }
        }
    }

    private fun attachProgressListener(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                _activeUtteranceKey.value = null
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                _activeUtteranceKey.value = null
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
                _activeUtteranceKey.value = null
            }
        })
    }

    private fun dispatchUtterance(
        engine: TextToSpeech,
        utteranceKey: String,
        spokenText: String,
        locale: Locale,
        onStatusMessage: (String) -> Unit
    ) {
        runCatching {
            val langResult = engine.setLanguage(locale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                // Graceful fallback to US English or device default
                engine.setLanguage(Locale.US)
            }
            engine.setSpeechRate(_speechRate.value)
            val uid = "${utteranceKey}_${UUID.randomUUID().toString().take(6)}"
            _activeUtteranceKey.value = utteranceKey
            _isSpeaking.value = true
            val code = engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, uid)
            if (code == TextToSpeech.ERROR) {
                _isSpeaking.value = false
                _activeUtteranceKey.value = null
                onStatusMessage("Playback could not start.")
            }
        }.onFailure {
            _isSpeaking.value = false
            _activeUtteranceKey.value = null
        }
    }

    @Synchronized
    fun stop() {
        pendingSpeak = null
        _isSpeaking.value = false
        _activeUtteranceKey.value = null
        runCatching { tts?.stop() }
    }

    @Synchronized
    fun shutdown() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        isEngineReady = false
    }
}
