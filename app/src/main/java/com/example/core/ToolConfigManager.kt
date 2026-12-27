package com.example.core

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Remote configuration for a single tool controlled from Admin Panel -> Tools & Feature Manager.
 * Backed by Firestore `app_tools_config/{toolId}`.
 */
data class AppToolRemoteConfig(
    val toolId: String,
    val displayName: String,
    val category: String = "utility",
    val isEnabled: Boolean = true,
    val visibilityMode: String = "locked", // "locked" | "hidden"
    val disabledMessage: String = "This tool is temporarily paused for an upgrade — back soon!",
    val accessTier: String = "free_ads", // "free_ads" | "rewarded_unlock" | "paid_only"
    val sortOrder: Int = 100
) {
    val isHiddenWhenDisabled: Boolean
        get() = !isEnabled && visibilityMode.equals("hidden", ignoreCase = true)

    val isLockedWhenDisabled: Boolean
        get() = !isEnabled && !visibilityMode.equals("hidden", ignoreCase = true)

    companion object {
        fun fromSnapshot(snap: DocumentSnapshot): AppToolRemoteConfig? {
            val id = snap.getString("tool_id").orEmpty().ifBlank { snap.id }.trim().lowercase(Locale.US)
            if (id.isBlank()) return null
            val visRaw = snap.getString("visibility_mode").orEmpty().trim().lowercase(Locale.US)
            val tierRaw = snap.getString("access_tier").orEmpty().trim().lowercase(Locale.US)
            return AppToolRemoteConfig(
                toolId = id,
                displayName = snap.getString("display_name").orEmpty().trim().ifBlank { id }.take(80),
                category = snap.getString("category").orEmpty().trim().ifBlank { "utility" }.take(40),
                isEnabled = snap.getBoolean("is_enabled") != false,
                visibilityMode = if (visRaw == "hidden") "hidden" else "locked",
                disabledMessage = snap.getString("disabled_message").orEmpty().trim()
                    .ifBlank { "This tool is temporarily paused for an upgrade — back soon!" }
                    .take(240),
                accessTier = if (tierRaw in setOf("free_ads", "rewarded_unlock", "paid_only")) tierRaw else "free_ads",
                sortOrder = ((snap.get("sort_order") as? Number)?.toInt() ?: 100).coerceIn(0, 1000)
            )
        }
    }
}

sealed class ToolAccessDecision {
    data object Allowed : ToolAccessDecision()
    data class Blocked(val title: String, val message: String, val isPaidGate: Boolean = false) : ToolAccessDecision()
}

/**
 * Pure, unit-testable evaluator for Master Admin Tool ON/OFF & access-tier gating.
 */
object ToolAccessEvaluator {
    fun evaluate(
        config: AppToolRemoteConfig?,
        fallbackTitle: String,
        isSubscribed: Boolean
    ): ToolAccessDecision {
        if (config == null) {
            return ToolAccessDecision.Allowed
        }
        if (!config.isEnabled) {
            return ToolAccessDecision.Blocked(
                title = config.displayName.ifBlank { fallbackTitle },
                message = config.disabledMessage.ifBlank {
                    "This tool is temporarily paused for an upgrade — back soon!"
                },
                isPaidGate = false
            )
        }
        if (config.accessTier == "paid_only" && !isSubscribed) {
            return ToolAccessDecision.Blocked(
                title = config.displayName.ifBlank { fallbackTitle },
                message = "This tool is currently available for active paid subscribers. Upgrade in Plans to unlock instant access.",
                isPaidGate = true
            )
        }
        return ToolAccessDecision.Allowed
    }
}

/**
 * Live Firestore sync manager for `app_tools_config/{toolId}` with local SharedPreferences cache.
 */
object ToolConfigManager {
    private const val TAG = "ToolConfigManager"
    private const val PREFS_NAME = "skripzo_tools_config_cache"
    private const val KEY_JSON = "tools_json"

    private val _configs = MutableStateFlow<Map<String, AppToolRemoteConfig>>(emptyMap())
    val configs: StateFlow<Map<String, AppToolRemoteConfig>> = _configs.asStateFlow()

    private var listener: ListenerRegistration? = null

    fun initializeFromLocalCache(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JSON, null) ?: return
        runCatching {
            val arr = JSONArray(raw)
            val map = linkedMapOf<String, AppToolRemoteConfig>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("tool_id").trim().lowercase(Locale.US)
                if (id.isNotBlank()) {
                    map[id] = AppToolRemoteConfig(
                        toolId = id,
                        displayName = obj.optString("display_name", id),
                        category = obj.optString("category", "utility"),
                        isEnabled = obj.optBoolean("is_enabled", true),
                        visibilityMode = obj.optString("visibility_mode", "locked"),
                        disabledMessage = obj.optString("disabled_message", "This tool is temporarily paused for an upgrade — back soon!"),
                        accessTier = obj.optString("access_tier", "free_ads"),
                        sortOrder = obj.optInt("sort_order", 100)
                    )
                }
            }
            if (map.isNotEmpty()) _configs.value = map
        }
    }

    fun attachLiveSync(context: Context) {
        if (listener != null) return
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) return
        val db = runCatching {
            FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
        }.getOrElse { return }

        listener = db.collection("app_tools_config")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "app_tools_config sync error: ${err.message}")
                    return@addSnapshotListener
                }
                if (snap == null) return@addSnapshotListener
                val map = linkedMapOf<String, AppToolRemoteConfig>()
                snap.documents.forEach { doc ->
                    AppToolRemoteConfig.fromSnapshot(doc)?.let { cfg ->
                        map[cfg.toolId] = cfg
                    }
                }
                _configs.value = map
                persistCache(appCtx, map.values.toList())
            }
    }

    fun detachLiveSync() {
        listener?.remove()
        listener = null
    }

    fun getConfig(toolId: String): AppToolRemoteConfig? {
        return _configs.value[toolId.trim().lowercase(Locale.US)]
    }

    fun shouldHideFromStudio(toolId: String): Boolean {
        return getConfig(toolId)?.isHiddenWhenDisabled == true
    }

    fun evaluateAccess(toolId: String, fallbackTitle: String, isSubscribed: Boolean): ToolAccessDecision {
        return ToolAccessEvaluator.evaluate(getConfig(toolId), fallbackTitle, isSubscribed)
    }

    private fun persistCache(context: Context, items: List<AppToolRemoteConfig>) {
        val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray()
        items.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("tool_id", c.toolId)
                    put("display_name", c.displayName)
                    put("category", c.category)
                    put("is_enabled", c.isEnabled)
                    put("visibility_mode", c.visibilityMode)
                    put("disabled_message", c.disabledMessage)
                    put("access_tier", c.accessTier)
                    put("sort_order", c.sortOrder)
                }
            )
        }
        prefs.edit().putString(KEY_JSON, arr.toString()).apply()
    }
}
