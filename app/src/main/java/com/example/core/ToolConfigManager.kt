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

/**
 * Granular 3-state access entry synced from Admin Panel -> Tools Manager (`app_config/tools_access`).
 */
data class ToolsAccessEntry(
    val toolId: String,
    val displayName: String = "",
    val mode: String = MODE_FREE, // "free" | "pro_only" | "disabled"
    val customMessage: String = "",
    val dailyFreeLimit: Int = 0, // 0 = unlimited
    val hideWhenDisabled: Boolean = false,
    val audienceMode: String = "all", // "all" | "selected"
    val targetUsers: List<String> = emptyList()
) {
    val isDisabled: Boolean get() = mode == MODE_DISABLED
    val isProOnly: Boolean get() = mode == MODE_PRO_ONLY
    val isFree: Boolean get() = mode == MODE_FREE

    fun matchesAudience(userEmail: String, uid: String): Boolean {
        if (!audienceMode.equals("selected", ignoreCase = true)) return true
        if (targetUsers.isEmpty()) return false
        val normEmail = userEmail.trim().lowercase(Locale.US)
        val normUid = uid.trim().lowercase(Locale.US)
        return targetUsers.any { raw ->
            val t = raw.trim().lowercase(Locale.US)
            t.isNotBlank() && (t == normEmail || t == normUid)
        }
    }

    companion object {
        const val MODE_FREE = "free"
        const val MODE_PRO_ONLY = "pro_only"
        const val MODE_DISABLED = "disabled"

        fun normalizeMode(raw: String?): String {
            return when (raw?.trim()?.lowercase(Locale.US)) {
                "pro", "pro_only", "paid", "paid_only" -> MODE_PRO_ONLY
                "disabled", "off", "paused", "locked" -> MODE_DISABLED
                else -> MODE_FREE
            }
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

    fun evaluateFeatureEntry(
        entry: ToolsAccessEntry?,
        fallbackConfig: AppToolRemoteConfig?,
        fallbackTitle: String,
        isSubscribed: Boolean,
        userEmail: String = "",
        uid: String = ""
    ): ToolAccessDecision {
        if (entry != null && entry.matchesAudience(userEmail, uid)) {
            val title = entry.displayName.ifBlank { fallbackConfig?.displayName ?: fallbackTitle }
            when (entry.mode) {
                ToolsAccessEntry.MODE_DISABLED -> {
                    return ToolAccessDecision.Blocked(
                        title = title,
                        message = entry.customMessage.ifBlank {
                            "This feature is temporarily paused for an upgrade — back soon!"
                        },
                        isPaidGate = false
                    )
                }
                ToolsAccessEntry.MODE_PRO_ONLY -> {
                    if (!isSubscribed) {
                        return ToolAccessDecision.Blocked(
                            title = title,
                            message = entry.customMessage.ifBlank {
                                "Upgrade to SKRIPZO Pro to unlock $title with faster creator workflows."
                            },
                            isPaidGate = true
                        )
                    }
                    return ToolAccessDecision.Allowed
                }
                else -> return ToolAccessDecision.Allowed
            }
        }
        return evaluate(fallbackConfig, fallbackTitle, isSubscribed)
    }
}

/**
 * Live Firestore sync manager for `app_tools_config/{toolId}` AND `app_config/tools_access`
 * with local SharedPreferences caches.
 */
object ToolConfigManager {
    private const val TAG = "ToolConfigManager"
    private const val PREFS_NAME = "skripzo_tools_config_cache"
    private const val KEY_JSON = "tools_json"
    private const val KEY_ACCESS_JSON = "tools_access_json"

    // Dedicated Content SEO Hub input-mode keys controlled from Admin -> Tools Manager
    const val SEO_AUDIO_UPLOAD = "seo_audio_upload"
    const val SEO_VIDEO_UPLOAD = "seo_video_upload"
    const val SEO_MIC_INPUT = "seo_mic_input"
    const val SEO_PASTE_LINK = "seo_paste_link"
    const val SEO_GENERATE_PACK = "seo_generate_pack"

    private val _configs = MutableStateFlow<Map<String, AppToolRemoteConfig>>(emptyMap())
    val configs: StateFlow<Map<String, AppToolRemoteConfig>> = _configs.asStateFlow()

    private val _featureAccess = MutableStateFlow<Map<String, ToolsAccessEntry>>(emptyMap())
    val featureAccess: StateFlow<Map<String, ToolsAccessEntry>> = _featureAccess.asStateFlow()

    private var listener: ListenerRegistration? = null
    private var accessListener: ListenerRegistration? = null

    fun initializeFromLocalCache(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getString(KEY_JSON, null)?.let { raw ->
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
        prefs.getString(KEY_ACCESS_JSON, null)?.let { raw ->
            runCatching {
                val obj = JSONObject(raw)
                val map = linkedMapOf<String, ToolsAccessEntry>()
                obj.keys().forEach { k ->
                    val entryObj = obj.optJSONObject(k) ?: return@forEach
                    val id = k.trim().lowercase(Locale.US)
                    val users = mutableListOf<String>()
                    entryObj.optJSONArray("targetUsers")?.let { uArr ->
                        for (j in 0 until uArr.length()) {
                            uArr.optString(j).trim().takeIf { it.isNotBlank() }?.let(users::add)
                        }
                    }
                    map[id] = ToolsAccessEntry(
                        toolId = id,
                        displayName = entryObj.optString("displayName", ""),
                        mode = ToolsAccessEntry.normalizeMode(entryObj.optString("mode", "free")),
                        customMessage = entryObj.optString("customMessage", ""),
                        dailyFreeLimit = entryObj.optInt("dailyFreeLimit", 0).coerceAtLeast(0),
                        hideWhenDisabled = entryObj.optBoolean("hideWhenDisabled", false),
                        audienceMode = entryObj.optString("audienceMode", "all"),
                        targetUsers = users
                    )
                }
                if (map.isNotEmpty()) _featureAccess.value = map
            }
        }
    }

    fun attachLiveSync(context: Context) {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) return
        val db = runCatching {
            FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
        }.getOrElse { return }

        if (listener == null) {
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

        if (accessListener == null) {
            accessListener = db.collection("app_config").document("tools_access")
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "app_config/tools_access sync error: ${err.message}")
                        return@addSnapshotListener
                    }
                    if (snap == null || !snap.exists()) return@addSnapshotListener
                    val rawData = snap.data ?: return@addSnapshotListener
                    val payload = (rawData["payload"] as? Map<*, *>) ?: rawData
                    val toolsMap = (payload["tools"] as? Map<*, *>) ?: emptyMap<Any?, Any?>()
                    val parsed = linkedMapOf<String, ToolsAccessEntry>()
                    toolsMap.forEach { (key, value) ->
                        val id = key?.toString()?.trim()?.lowercase(Locale.US).orEmpty()
                        val entry = value as? Map<*, *> ?: return@forEach
                        if (id.isNotBlank()) {
                            val users = (entry["targetUsers"] as? List<*>)
                                ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
                                ?: emptyList()
                            parsed[id] = ToolsAccessEntry(
                                toolId = id,
                                displayName = entry["displayName"]?.toString()?.trim().orEmpty().take(80),
                                mode = ToolsAccessEntry.normalizeMode(entry["mode"]?.toString()),
                                customMessage = entry["customMessage"]?.toString()?.trim().orEmpty().take(240),
                                dailyFreeLimit = ((entry["dailyFreeLimit"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                                hideWhenDisabled = entry["hideWhenDisabled"] == true,
                                audienceMode = entry["audienceMode"]?.toString()?.trim().orEmpty().ifBlank { "all" },
                                targetUsers = users
                            )
                        }
                    }
                    _featureAccess.value = parsed
                    persistAccessCache(appCtx, parsed)
                }
        }
    }

    fun detachLiveSync() {
        listener?.remove()
        listener = null
        accessListener?.remove()
        accessListener = null
    }

    fun getConfig(toolId: String): AppToolRemoteConfig? {
        return _configs.value[toolId.trim().lowercase(Locale.US)]
    }

    fun getFeatureEntry(featureId: String): ToolsAccessEntry? {
        return _featureAccess.value[featureId.trim().lowercase(Locale.US)]
    }

    fun shouldHideFromStudio(toolId: String): Boolean {
        val norm = toolId.trim().lowercase(Locale.US)
        val entry = _featureAccess.value[norm]
        if (entry != null && entry.isDisabled && entry.hideWhenDisabled) return true
        return _configs.value[norm]?.isHiddenWhenDisabled == true
    }

    fun evaluateAccess(toolId: String, fallbackTitle: String, isSubscribed: Boolean): ToolAccessDecision {
        val norm = toolId.trim().lowercase(Locale.US)
        return ToolAccessEvaluator.evaluateFeatureEntry(
            entry = _featureAccess.value[norm],
            fallbackConfig = _configs.value[norm],
            fallbackTitle = fallbackTitle,
            isSubscribed = isSubscribed
        )
    }

    fun evaluateFeatureAccess(
        featureId: String,
        fallbackTitle: String,
        isSubscribed: Boolean,
        userEmail: String = "",
        uid: String = ""
    ): ToolAccessDecision {
        val norm = featureId.trim().lowercase(Locale.US)
        return ToolAccessEvaluator.evaluateFeatureEntry(
            entry = _featureAccess.value[norm],
            fallbackConfig = _configs.value[norm],
            fallbackTitle = fallbackTitle,
            isSubscribed = isSubscribed,
            userEmail = userEmail,
            uid = uid
        )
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

    private fun persistAccessCache(context: Context, items: Map<String, ToolsAccessEntry>) {
        val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val root = JSONObject()
        items.forEach { (id, e) ->
            root.put(
                id,
                JSONObject().apply {
                    put("displayName", e.displayName)
                    put("mode", e.mode)
                    put("customMessage", e.customMessage)
                    put("dailyFreeLimit", e.dailyFreeLimit)
                    put("hideWhenDisabled", e.hideWhenDisabled)
                    put("audienceMode", e.audienceMode)
                    put("targetUsers", JSONArray(e.targetUsers))
                }
            )
        }
        prefs.edit().putString(KEY_ACCESS_JSON, root.toString()).apply()
    }
}
