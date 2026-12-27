package com.example.core

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Silent, zero-permission local draft store for creator text-input tools.
 * Persists unsaved text across app closes/background switches using SharedPreferences
 * and clears cleanly when the user taps Trash/Clear.
 */
object CreatorDraftStore {
    private const val PREFS_NAME = "skripzo_creator_drafts_v1"
    private const val MAX_DRAFT_CHARS = 120_000

    fun loadDraft(context: Context, key: String): String {
        if (key.isBlank()) return ""
        return runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("draft_$key", "")
                .orEmpty()
        }.getOrDefault("")
    }

    fun saveDraft(context: Context, key: String, text: String) {
        if (key.isBlank()) return
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (text.isBlank()) {
                prefs.edit().remove("draft_$key").apply()
            } else {
                prefs.edit().putString("draft_$key", text.take(MAX_DRAFT_CHARS)).apply()
            }
        }
    }

    fun clearDraft(context: Context, key: String) {
        if (key.isBlank()) return
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("draft_$key")
                .apply()
        }
    }
}

/**
 * Debounced (1.5s) auto-save Compose helper. Returns true briefly after each save
 * so screens can show a subtle "Draft saved" micro-indicator.
 */
@Composable
fun rememberAutoSavedDraftState(
    draftKey: String,
    currentText: String,
    debounceMillis: Long = 1500L
): Boolean {
    val context = LocalContext.current
    var savedVisible by remember(draftKey) { mutableStateOf(false) }
    var lastSavedHash by remember(draftKey) {
        mutableLongStateOf(CreatorDraftStore.loadDraft(context, draftKey).hashCode().toLong())
    }

    LaunchedEffect(draftKey, currentText) {
        val currentHash = currentText.hashCode().toLong()
        if (currentHash == lastSavedHash) return@LaunchedEffect
        delay(debounceMillis)
        CreatorDraftStore.saveDraft(context, draftKey, currentText)
        lastSavedHash = currentHash
        if (currentText.isNotBlank()) {
            savedVisible = true
            delay(2200L)
            savedVisible = false
        } else {
            savedVisible = false
        }
    }

    return savedVisible
}

@Composable
fun DraftSavedMicroIndicator(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "Draft saved",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
