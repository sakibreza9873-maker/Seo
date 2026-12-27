package com.example.teleprompter

import android.content.Context
import androidx.core.content.edit

enum class TeleprompterTextAlign(val label: String) {
    START("Left"),
    CENTER("Center"),
    END("Right")
}

data class TeleprompterDocument(
    val id: String = "default_draft",
    val title: String = "Creator Script",
    val body: String = "",
    val language: String = "English"
)

data class TeleprompterSettings(
    val speedMultiplier: Float = 1.2f,
    val fontSizeSp: Int = 30,
    val lineSpacingMult: Float = 1.4f,
    val horizontalMarginDp: Int = 16,
    val textAlign: TeleprompterTextAlign = TeleprompterTextAlign.START,
    val showFocusBand: Boolean = true,
    val mirrorHorizontal: Boolean = false,
    val mirrorVertical: Boolean = false,
    val highContrastDark: Boolean = false,
    val narrowCameraMargins: Boolean = true,
    val offlineVoiceSync: Boolean = false,
    val countdownSeconds: Int = 3,
    val overlayWidthDp: Int = 300,
    val overlayHeightDp: Int = 240,
    val overlayX: Int = 28,
    val overlayY: Int = 140,
    val overlayOpacity: Float = 0.96f
) {
    fun clamped(): TeleprompterSettings = copy(
        speedMultiplier = (((speedMultiplier.coerceIn(0.1f, 5.0f)) * 10f).toInt() / 10f).coerceIn(0.1f, 5.0f),
        fontSizeSp = fontSizeSp.coerceIn(12, 60),
        lineSpacingMult = lineSpacingMult.coerceIn(1.1f, 2.0f),
        horizontalMarginDp = horizontalMarginDp.coerceIn(8, 48),
        countdownSeconds = when {
            countdownSeconds <= 0 -> 0
            countdownSeconds <= 3 -> 3
            else -> 5
        },
        overlayWidthDp = overlayWidthDp.coerceIn(210, 520),
        overlayHeightDp = overlayHeightDp.coerceIn(130, 460),
        overlayX = overlayX.coerceAtLeast(0),
        overlayY = overlayY.coerceAtLeast(0),
        overlayOpacity = overlayOpacity.coerceIn(0.35f, 1.0f)
    )
}

class TeleprompterPrefsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun loadSettings(): TeleprompterSettings {
        val alignName = prefs.getString(KEY_ALIGN, TeleprompterTextAlign.START.name)
        val align = runCatching { TeleprompterTextAlign.valueOf(alignName ?: "") }
            .getOrDefault(TeleprompterTextAlign.START)
        return TeleprompterSettings(
            speedMultiplier = prefs.getFloat(KEY_SPEED, 1.2f),
            fontSizeSp = prefs.getInt(KEY_FONT_SIZE, 30),
            lineSpacingMult = prefs.getFloat(KEY_LINE_SPACING, 1.4f),
            horizontalMarginDp = prefs.getInt(KEY_MARGIN_DP, 16),
            textAlign = align,
            showFocusBand = prefs.getBoolean(KEY_FOCUS_BAND, true),
            mirrorHorizontal = prefs.getBoolean(KEY_MIRROR_H, false),
            mirrorVertical = prefs.getBoolean(KEY_MIRROR_V, false),
            highContrastDark = prefs.getBoolean(KEY_HIGH_CONTRAST_DARK, false),
            narrowCameraMargins = prefs.getBoolean(KEY_NARROW_MARGINS, true),
            offlineVoiceSync = prefs.getBoolean(KEY_OFFLINE_VOICE_SYNC, false),
            countdownSeconds = prefs.getInt(KEY_COUNTDOWN_SEC, 3),
            overlayWidthDp = prefs.getInt(KEY_OVERLAY_W, 300),
            overlayHeightDp = prefs.getInt(KEY_OVERLAY_H, 240),
            overlayX = prefs.getInt(KEY_OVERLAY_X, 28),
            overlayY = prefs.getInt(KEY_OVERLAY_Y, 140),
            overlayOpacity = prefs.getFloat(KEY_OVERLAY_OPACITY, 0.96f)
        ).clamped()
    }

    fun saveSettings(settings: TeleprompterSettings) {
        val clean = settings.clamped()
        prefs.edit {
            putFloat(KEY_SPEED, clean.speedMultiplier)
            putInt(KEY_FONT_SIZE, clean.fontSizeSp)
            putFloat(KEY_LINE_SPACING, clean.lineSpacingMult)
            putInt(KEY_MARGIN_DP, clean.horizontalMarginDp)
            putString(KEY_ALIGN, clean.textAlign.name)
            putBoolean(KEY_FOCUS_BAND, clean.showFocusBand)
            putBoolean(KEY_MIRROR_H, clean.mirrorHorizontal)
            putBoolean(KEY_MIRROR_V, clean.mirrorVertical)
            putBoolean(KEY_HIGH_CONTRAST_DARK, clean.highContrastDark)
            putBoolean(KEY_NARROW_MARGINS, clean.narrowCameraMargins)
            putBoolean(KEY_OFFLINE_VOICE_SYNC, clean.offlineVoiceSync)
            putInt(KEY_COUNTDOWN_SEC, clean.countdownSeconds)
            putInt(KEY_OVERLAY_W, clean.overlayWidthDp)
            putInt(KEY_OVERLAY_H, clean.overlayHeightDp)
            putInt(KEY_OVERLAY_X, clean.overlayX)
            putInt(KEY_OVERLAY_Y, clean.overlayY)
            putFloat(KEY_OVERLAY_OPACITY, clean.overlayOpacity)
        }
    }

    fun getScrollOffset(scriptId: String): Int {
        val key = scrollKey(scriptId)
        return prefs.getInt(key, 0).coerceAtLeast(0)
    }

    fun saveScrollOffset(scriptId: String, offsetPx: Int) {
        val key = scrollKey(scriptId)
        prefs.edit {
            putInt(key, offsetPx.coerceAtLeast(0))
        }
    }

    private fun scrollKey(scriptId: String): String {
        val safe = scriptId.trim().ifBlank { "default_draft" }.take(64)
        return "scroll_offset_$safe"
    }

    companion object {
        private const val PREFS_NAME = "skripzo_teleprompter_prefs_v1"
        private const val KEY_SPEED = "speed_mult"
        private const val KEY_FONT_SIZE = "font_size_sp"
        private const val KEY_LINE_SPACING = "line_spacing_mult"
        private const val KEY_MARGIN_DP = "margin_dp"
        private const val KEY_ALIGN = "text_align"
        private const val KEY_FOCUS_BAND = "focus_band"
        private const val KEY_MIRROR_H = "mirror_h"
        private const val KEY_MIRROR_V = "mirror_v"
        private const val KEY_HIGH_CONTRAST_DARK = "high_contrast_dark"
        private const val KEY_NARROW_MARGINS = "narrow_camera_margins"
        private const val KEY_OFFLINE_VOICE_SYNC = "offline_voice_sync"
        private const val KEY_COUNTDOWN_SEC = "countdown_sec"
        private const val KEY_OVERLAY_W = "overlay_w_dp"
        private const val KEY_OVERLAY_H = "overlay_h_dp"
        private const val KEY_OVERLAY_X = "overlay_x"
        private const val KEY_OVERLAY_Y = "overlay_y"
        private const val KEY_OVERLAY_OPACITY = "overlay_opacity"
    }
}
