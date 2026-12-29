package com.example.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight local store tracking the user's most recently opened Studio tools.
 */
object RecentToolsStore {
    private const val PREFS_NAME = "skripzo_recent_tools"
    private const val KEY_TOOL_IDS = "recent_tool_ids_csv"
    private const val MAX_RECENT = 6

    private val _recentToolIds = MutableStateFlow<List<String>>(emptyList())
    val recentToolIds: StateFlow<List<String>> = _recentToolIds.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): List<String> {
        if (loaded && _recentToolIds.value.isNotEmpty()) return _recentToolIds.value
        val raw = runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_TOOL_IDS, "")
                .orEmpty()
        }.getOrDefault("")
        val parsed = raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_RECENT)
        _recentToolIds.value = parsed
        loaded = true
        return parsed
    }

    fun record(context: Context, toolId: String) {
        val clean = toolId.trim()
        if (clean.isBlank()) return
        val current = if (loaded) _recentToolIds.value else load(context)
        val updated = (listOf(clean) + current.filterNot { it == clean }).take(MAX_RECENT)
        _recentToolIds.value = updated
        loaded = true
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_TOOL_IDS, updated.joinToString(","))
                .apply()
        }
    }
}
