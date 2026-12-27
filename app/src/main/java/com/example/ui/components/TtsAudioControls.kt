package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.SkripzoTtsManager
import com.example.core.TtsSafetyVerdict

/**
 * Compact 48dp touch-target Listen / Stop Speaker button for cards, titles, descriptions,
 * poll items, scripts, notes, and teleprompter readers.
 */
@Composable
fun TtsListenIconButton(
    utteranceKey: String,
    text: String,
    languageLabel: String = "English",
    isPublicSeoField: Boolean = true,
    selfVerified: Boolean = false,
    onBlockedByScanIq: (TtsSafetyVerdict) -> Unit = {},
    onStatusMessage: (String) -> Unit = {},
    contentDescription: String = "Listen aloud",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeKey by SkripzoTtsManager.activeUtteranceKey.collectAsStateWithLifecycle()
    val isSpeaking by SkripzoTtsManager.isSpeaking.collectAsStateWithLifecycle()
    val isMuted by SkripzoTtsManager.isMuted.collectAsStateWithLifecycle()

    val isThisPlaying = isSpeaking && activeKey == utteranceKey
    val pulseAlpha = if (isThisPlaying) {
        val transition = rememberInfiniteTransition(label = "tts_pulse_$utteranceKey")
        val a by transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
            label = "tts_pulse_val"
        )
        a
    } else {
        1f
    }

    IconButton(
        onClick = {
            SkripzoTtsManager.toggleSpeak(
                context = context,
                utteranceKey = utteranceKey,
                text = text,
                languageLabel = languageLabel,
                isPublicSeoField = isPublicSeoField,
                selfVerified = selfVerified,
                onBlockedByScanIq = onBlockedByScanIq,
                onStatusMessage = onStatusMessage
            )
        },
        modifier = modifier.testTag("tts_listen_btn_$utteranceKey")
    ) {
        Icon(
            imageVector = when {
                isMuted -> Icons.Outlined.VolumeOff
                isThisPlaying -> Icons.Outlined.Stop
                else -> Icons.Outlined.VolumeUp
            },
            contentDescription = if (isThisPlaying) "Stop playback" else contentDescription,
            tint = when {
                isMuted -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                isThisPlaying -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            },
            modifier = Modifier
                .size(19.dp)
                .alpha(pulseAlpha)
        )
    }
}

/**
 * Compact 48dp touch-target Pill combining "Listen / Stop" + Global "Mute (Band)" + Speed toggle.
 */
@Composable
fun TtsCompactControlStrip(
    utteranceKey: String,
    text: String,
    languageLabel: String = "English",
    isPublicSeoField: Boolean = false,
    selfVerified: Boolean = false,
    showSpeedChip: Boolean = true,
    onBlockedByScanIq: (TtsSafetyVerdict) -> Unit = {},
    onStatusMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeKey by SkripzoTtsManager.activeUtteranceKey.collectAsStateWithLifecycle()
    val isSpeaking by SkripzoTtsManager.isSpeaking.collectAsStateWithLifecycle()
    val isMuted by SkripzoTtsManager.isMuted.collectAsStateWithLifecycle()
    val speechRate by SkripzoTtsManager.speechRate.collectAsStateWithLifecycle()

    val isThisPlaying = isSpeaking && activeKey == utteranceKey

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (isThisPlaying) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            },
            border = BorderStroke(
                0.75.dp,
                if (isThisPlaying) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 34.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable {
                    SkripzoTtsManager.toggleSpeak(
                        context = context,
                        utteranceKey = utteranceKey,
                        text = text,
                        languageLabel = languageLabel,
                        isPublicSeoField = isPublicSeoField,
                        selfVerified = selfVerified,
                        onBlockedByScanIq = onBlockedByScanIq,
                        onStatusMessage = onStatusMessage
                    )
                }
                .testTag("tts_listen_pill_$utteranceKey")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isThisPlaying) Icons.Outlined.Stop else Icons.Outlined.VolumeUp,
                    contentDescription = if (isThisPlaying) "Stop Audio" else "Listen",
                    tint = if (isThisPlaying) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isThisPlaying) "Stop" else "Listen",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isThisPlaying) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (isMuted) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(
                0.75.dp,
                if (isMuted) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 34.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable {
                    SkripzoTtsManager.toggleMute(onStatusMessage)
                }
                .testTag("tts_global_mute_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                    contentDescription = if (isMuted) "Sound Off (Band)" else "Mute Sound",
                    tint = if (isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isMuted) "Muted" else "Sound On",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = if (isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (showSpeedChip) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                        val next = SkripzoTtsManager.cycleSpeechRate()
                        onStatusMessage("Voice speed: ${next}x")
                    }
                    .testTag("tts_speed_chip")
            ) {
                Text(
                    text = "${speechRate}x",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}
