package com.example.core

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.R
import com.example.data.model.AiEngineConfig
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
 * Safe public UI metadata synced from Firestore `ai_models_public`.
 * Strictly contains NO API keys, NO system prompts, and NO raw provider model IDs.
 */
data class DynamicAiModel(
    val moduleId: String,
    val displayName: String,
    val subtitle: String,
    val badge: String = "AI",
    val isEnabled: Boolean = true,
    val isVisible: Boolean = true,
    val isHidden: Boolean = false,
    val rolloutMode: String = "all_users", // "off" | "selected_users" | "all_users"
    val targetTestUids: List<String> = emptyList(),
    val requiresSubscription: Boolean = false,
    val creditCost: Int = 1,
    val freeDailyLimit: Int = 10,
    val paidDailyLimit: Int = 100,
    val sortOrder: Int = 10,
    val disabledReason: String = ""
) {
    val canonicalEngineId: String
        get() = AiModelRolloutEligibility.mapSlugToEngineId(moduleId)

    fun toAiEngineConfig(): AiEngineConfig = AiEngineConfig(
        id = canonicalEngineId,
        displayName = displayName,
        badge = badge.ifBlank { "AI" },
        description = subtitle,
        textModelId = "skripzo-managed", // White-label: never exposes raw model IDs
        creditCost = creditCost.coerceIn(1, 20),
        enabled = isEnabled,
        requiresSubscription = requiresSubscription,
        disabledReason = disabledReason
    )

    companion object {
        fun fromSnapshot(snap: DocumentSnapshot): DynamicAiModel? {
            val moduleId = snap.getString("module_id").orEmpty()
                .ifBlank { snap.id }
                .trim()
                .lowercase(Locale.US)
            if (moduleId.isBlank()) return null

            @Suppress("UNCHECKED_CAST")
            val rawTestUids = snap.get("target_test_uids") as? List<Any?>
            val testUids = rawTestUids
                ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
                ?.take(500)
                ?: emptyList()

            val rawRollout = snap.getString("rollout_mode").orEmpty().trim().lowercase(Locale.US)
            val safeRollout = if (rawRollout in listOf("off", "selected_users", "all_users")) rawRollout else "all_users"

            return DynamicAiModel(
                moduleId = moduleId.take(48),
                displayName = snap.getString("display_name").orEmpty().trim().ifBlank { moduleId }.take(60),
                subtitle = snap.getString("subtitle").orEmpty().trim().take(160),
                badge = snap.getString("badge").orEmpty().trim().ifBlank { "AI" }.take(24),
                isEnabled = snap.getBoolean("is_enabled") != false,
                isVisible = snap.getBoolean("is_visible") != false,
                isHidden = snap.getBoolean("is_hidden") == true,
                rolloutMode = safeRollout,
                targetTestUids = testUids,
                requiresSubscription = snap.getBoolean("requires_subscription") == true,
                creditCost = ((snap.get("credit_cost") as? Number)?.toInt() ?: 1).coerceIn(1, 20),
                freeDailyLimit = ((snap.get("free_daily_limit") as? Number)?.toInt() ?: 10).coerceIn(0, 10000),
                paidDailyLimit = ((snap.get("paid_daily_limit") as? Number)?.toInt() ?: 100).coerceIn(0, 100000),
                sortOrder = ((snap.get("sort_order") as? Number)?.toInt() ?: 10).coerceIn(0, 1000),
                disabledReason = snap.getString("disabled_reason").orEmpty().trim().take(160)
            )
        }
    }
}

/**
 * Pure, unit-testable staged rollout & white-label visibility rules for `ai_models_public`.
 */
object AiModelRolloutEligibility {
    private val HIDDEN_ENGINE_SLUGS = setOf("voxiq")

    fun mapSlugToEngineId(moduleId: String): String {
        return when (moduleId.trim().lowercase(Locale.US)) {
            "rankiq" -> "msr_seo"
            "hookiq" -> "msr_hook"
            "cutiq" -> "msr_shorts"
            "scaniq" -> "msr_verify"
            else -> moduleId.trim().lowercase(Locale.US)
        }
    }

    /**
     * Never shows hidden core engines (e.g. VoxIQ), disabled models, or beta-only models
     * to users outside `target_test_uids`.
     */
    fun isVisibleToUser(model: DynamicAiModel, currentUid: String?): Boolean {
        if (model.isHidden || !model.isVisible || !model.isEnabled) return false
        val cleanSlug = model.moduleId.trim().lowercase(Locale.US)
        if (cleanSlug in HIDDEN_ENGINE_SLUGS) return false
        if (model.displayName.contains("voxiq", ignoreCase = true)) return false

        return when (model.rolloutMode) {
            "all_users" -> true
            "selected_users" -> !currentUid.isNullOrBlank() && model.targetTestUids.contains(currentUid.trim())
            else -> false
        }
    }

    fun filterVisibleModels(
        allModels: List<DynamicAiModel>,
        currentUid: String?
    ): List<DynamicAiModel> {
        return allModels
            .filter { isVisibleToUser(it, currentUid) }
            .sortedWith(compareBy<DynamicAiModel> { it.sortOrder }.thenBy { it.displayName.lowercase(Locale.US) })
    }
}

/**
 * Live Firestore sync manager + local metadata cache for `ai_models_public`.
 * Zero API keys and zero system prompts are ever stored on device.
 */
object AiModelManagerSync {
    private const val TAG = "AiModelManagerSync"
    private const val PREFS_NAME = "skripzo_model_manager_cache_v1"
    private const val KEY_MODELS_JSON = "cached_public_models_json"

    private val _allPublicModels = MutableStateFlow<List<DynamicAiModel>>(emptyList())
    private val _visibleModels = MutableStateFlow<List<DynamicAiModel>>(emptyList())
    val visibleModels: StateFlow<List<DynamicAiModel>> = _visibleModels.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null
    private var activeUid: String? = null

    fun initializeFromLocalCache(context: Context, currentUid: String? = null) {
        activeUid = currentUid
        val prefs = prefs(context)
        val rawJson = prefs.getString(KEY_MODELS_JSON, null).orEmpty()
        if (rawJson.isNotBlank()) {
            val cached = decodeModelsJson(rawJson)
            _allPublicModels.value = cached
            _visibleModels.value = AiModelRolloutEligibility.filterVisibleModels(cached, currentUid)
        }
    }

    fun attachLiveSync(context: Context, currentUid: String?) {
        detachLiveSync()
        activeUid = currentUid
        if (currentUid.isNullOrBlank()) {
            _visibleModels.value = AiModelRolloutEligibility.filterVisibleModels(_allPublicModels.value, null)
            return
        }
        val appContext = context.applicationContext
        if (FirebaseApp.getApps(appContext).isEmpty()) return

        runCatching {
            val dbId = appContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)
            listenerRegistration = db.collection("ai_models_public")
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "Public model sync paused: ${err.message}")
                        return@addSnapshotListener
                    }
                    if (snap == null) return@addSnapshotListener
                    val parsed = snap.documents.mapNotNull { DynamicAiModel.fromSnapshot(it) }
                    if (parsed.isNotEmpty() || _allPublicModels.value.isNotEmpty()) {
                        _allPublicModels.value = parsed
                        _visibleModels.value = AiModelRolloutEligibility.filterVisibleModels(parsed, activeUid)
                        saveModelsCache(appContext, parsed)
                    }
                }
        }.onFailure {
            Log.w(TAG, "Could not attach model sync listener: ${it.message}")
        }
    }

    fun detachLiveSync() {
        listenerRegistration?.remove()
        listenerRegistration = null
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun saveModelsCache(context: Context, models: List<DynamicAiModel>) {
        runCatching {
            val arr = JSONArray()
            for (m in models) {
                val obj = JSONObject().apply {
                    put("module_id", m.moduleId)
                    put("display_name", m.displayName)
                    put("subtitle", m.subtitle)
                    put("badge", m.badge)
                    put("is_enabled", m.isEnabled)
                    put("is_visible", m.isVisible)
                    put("is_hidden", m.isHidden)
                    put("rollout_mode", m.rolloutMode)
                    put("target_test_uids", JSONArray(m.targetTestUids))
                    put("requires_subscription", m.requiresSubscription)
                    put("credit_cost", m.creditCost)
                    put("free_daily_limit", m.freeDailyLimit)
                    put("paid_daily_limit", m.paidDailyLimit)
                    put("sort_order", m.sortOrder)
                    put("disabled_reason", m.disabledReason)
                }
                arr.put(obj)
            }
            prefs(context).edit().putString(KEY_MODELS_JSON, arr.toString()).apply()
        }
    }

    private fun decodeModelsJson(raw: String): List<DynamicAiModel> {
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("module_id").trim().lowercase(Locale.US)
                    if (id.isBlank()) continue
                    val uidsArr = o.optJSONArray("target_test_uids")
                    val uids = buildList {
                        if (uidsArr != null) {
                            for (j in 0 until uidsArr.length()) {
                                val u = uidsArr.optString(j).trim()
                                if (u.isNotEmpty()) add(u)
                            }
                        }
                    }
                    add(
                        DynamicAiModel(
                            moduleId = id,
                            displayName = o.optString("display_name", id).ifBlank { id },
                            subtitle = o.optString("subtitle", ""),
                            badge = o.optString("badge", "AI").ifBlank { "AI" },
                            isEnabled = o.optBoolean("is_enabled", true),
                            isVisible = o.optBoolean("is_visible", true),
                            isHidden = o.optBoolean("is_hidden", false),
                            rolloutMode = o.optString("rollout_mode", "all_users"),
                            targetTestUids = uids,
                            requiresSubscription = o.optBoolean("requires_subscription", false),
                            creditCost = o.optInt("credit_cost", 1).coerceIn(1, 20),
                            freeDailyLimit = o.optInt("free_daily_limit", 10).coerceIn(0, 10000),
                            paidDailyLimit = o.optInt("paid_daily_limit", 100).coerceIn(0, 100000),
                            sortOrder = o.optInt("sort_order", 10).coerceIn(0, 1000),
                            disabledReason = o.optString("disabled_reason", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun resolveLimitForEngine(engineId: String, isSubscribed: Boolean): Int {
        val model = _allPublicModels.value.firstOrNull {
            it.canonicalEngineId.equals(engineId, ignoreCase = true) ||
                it.moduleId.equals(engineId, ignoreCase = true)
        } ?: return if (isSubscribed) 100 else 10
        return if (isSubscribed) model.paidDailyLimit else model.freeDailyLimit
    }
}

/**
 * Per-user, per-model daily quota tracker backed by SharedPreferences.
 * Keyed strictly by `uid + moduleId + yyyy-MM-dd`.
 */
object SkripzoDailyModelUsageTracker {
    private const val PREFS_NAME = "skripzo_model_daily_usage_v1"

    private fun todayKey(): String {
        val cal = java.util.Calendar.getInstance()
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    private fun usageKey(uid: String, engineId: String): String {
        val cleanUid = uid.trim().ifBlank { "anon" }
        val cleanEngine = engineId.trim().lowercase(Locale.US).ifBlank { "default" }
        return "u_${cleanUid}_${cleanEngine}_${todayKey()}"
    }

    fun getUsedToday(context: Context, uid: String, engineId: String): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(usageKey(uid, engineId), 0).coerceAtLeast(0)
    }

    fun checkAllowed(
        context: Context,
        uid: String,
        engineId: String,
        displayName: String,
        isSubscribed: Boolean
    ): Pair<Boolean, String?> {
        val limit = AiModelManagerSync.resolveLimitForEngine(engineId, isSubscribed)
        if (limit <= 0) return true to null // 0 means unlimited
        val used = getUsedToday(context, uid, engineId)
        return if (used >= limit) {
            val planLabel = if (isSubscribed) "subscriber" else "free"
            val hint = if (isSubscribed) "Your quota resets tomorrow." else "Upgrade your plan for higher daily limits."
            false to "You've reached today's $used/$limit $planLabel limit for $displayName. $hint"
        } else {
            true to null
        }
    }

    fun incrementUsedToday(context: Context, uid: String, engineId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = usageKey(uid, engineId)
        val next = prefs.getInt(key, 0) + 1
        prefs.edit().putInt(key, next).apply()
    }
}

