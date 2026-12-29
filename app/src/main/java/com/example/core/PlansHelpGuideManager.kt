package com.example.core

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.R
import com.example.data.model.SubscriptionPlanConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class PlansHelpGuideStep(
    val title: String,
    val detail: String
)

data class PlansHelpGuideConfig(
    val headerTitle: String = "Pro Benefits & Guide",
    val headerSubtitle: String = "How SKRIPZO Pro works",
    val benefitsHeading: String = "Why Go Pro",
    val benefits: List<String> = DEFAULT_BENEFITS,
    val howToSubscribeHeading: String = "How to Subscribe",
    val autoSyncLivePrices: Boolean = true,
    val step1Title: String = "Pick a plan duration",
    val customStep1Text: String = "",
    val steps: List<PlansHelpGuideStep> = DEFAULT_STEPS,
    val quickHelpHeading: String = "Quick Help Notes",
    val quickHelpNotes: List<String> = DEFAULT_QUICK_HELP_NOTES,
    val updatedAtMillis: Long = 0L
) {
    /**
     * Resolves Step 1 description dynamically from live active plans (sorted by sortOrder)
     * when [autoSyncLivePrices] is enabled, otherwise uses [customStep1Text].
     */
    fun resolveStep1Detail(livePlans: List<SubscriptionPlanConfig>): String {
        if (!autoSyncLivePrices && customStep1Text.isNotBlank()) {
            return customStep1Text.trim()
        }
        val activePaid = livePlans
            .filter { it.enabled && !it.id.equals("free", ignoreCase = true) && it.priceInr > 0 }
            .sortedWith(compareBy({ it.durationDays }, { it.priceInr }))
        if (activePaid.isEmpty()) {
            return customStep1Text.trim().ifBlank { "Choose any active plan displayed on the Plans screen." }
        }
        return activePaid.joinToString(" / ") { plan ->
            val durationLabel = formatDurationLabel(plan.durationDays, plan.name)
            "$durationLabel (₹${plan.priceInr})"
        }
    }

    private fun formatDurationLabel(days: Int, fallbackName: String): String {
        return when {
            days >= 360 -> "1 Year"
            days in 85..95 -> "3 Months"
            days in 175..185 -> "6 Months"
            days in 28..31 -> "1 Month"
            days == 15 -> "15 Days"
            days > 0 -> "${days}d"
            else -> fallbackName.ifBlank { "Plan" }
        }
    }

    companion object {
        val DEFAULT_BENEFITS = listOf(
            "100% Ad-Free expanded workspace across all Studio tools",
            "Higher daily AI Credits for Scripts, SEO Packs & Transcripts",
            "Priority access to creator utilities & faster workflows",
            "Instant auto-activation after verified payment"
        )

        val DEFAULT_STEPS = listOf(
            PlansHelpGuideStep(
                title = "Optional promo code",
                detail = "Apply any active coupon inside Secure Checkout to save instantly."
            ),
            PlansHelpGuideStep(
                title = "Pay with Google Play",
                detail = "Complete your subscription securely via Google Play Billing (AutoPay). Eligible new users get the intro trial once."
            ),
            PlansHelpGuideStep(
                title = "Automatic activation",
                detail = "Your Pro plan unlocks right after payment verification completes."
            )
        )

        val DEFAULT_QUICK_HELP_NOTES = listOf(
            "Cancel or manage Google Play AutoPay anytime under Account → Manage Subscriptions.",
            "If the app closed mid-payment, use Restore / Sync Purchases in Account or below.",
            "For a pending or failed order, open Plans → History and tap the small Report icon to email {supportEmail} directly."
        )

        fun fromMap(map: Map<String, Any?>?): PlansHelpGuideConfig {
            if (map == null) return PlansHelpGuideConfig()
            val payload = (map["payload"] as? Map<*, *>)?.entries?.associate {
                it.key.toString() to it.value
            } ?: map

            val benefitsRaw = (payload["benefits"] as? List<*>)
                ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() }?.take(180) }
                ?.take(10)
                ?.ifEmpty { null }
                ?: DEFAULT_BENEFITS

            val stepsRaw = (payload["steps"] as? List<*>)
                ?.mapNotNull { entry ->
                    when (entry) {
                        is Map<*, *> -> {
                            val title = entry["title"]?.toString()?.trim().orEmpty().take(80)
                            val detail = entry["detail"]?.toString()?.trim().orEmpty().take(240)
                            if (title.isBlank() && detail.isBlank()) null
                            else PlansHelpGuideStep(
                                title = title.ifBlank { "Step" },
                                detail = detail
                            )
                        }
                        else -> null
                    }
                }
                ?.take(8)
                ?.ifEmpty { null }
                ?: DEFAULT_STEPS

            val notesRaw = (payload["quickHelpNotes"] as? List<*>)
                ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() }?.take(260) }
                ?.take(8)
                ?.ifEmpty { null }
                ?: DEFAULT_QUICK_HELP_NOTES

            val autoSync = when (val v = payload["autoSyncLivePrices"]) {
                is Boolean -> v
                is String -> v.equals("true", ignoreCase = true)
                else -> true
            }

            return PlansHelpGuideConfig(
                headerTitle = payload["headerTitle"]?.toString()?.trim()?.ifBlank { null }?.take(60)
                    ?: "Pro Benefits & Guide",
                headerSubtitle = payload["headerSubtitle"]?.toString()?.trim()?.ifBlank { null }?.take(80)
                    ?: "How SKRIPZO Pro works",
                benefitsHeading = payload["benefitsHeading"]?.toString()?.trim()?.ifBlank { null }?.take(60)
                    ?: "Why Go Pro",
                benefits = benefitsRaw,
                howToSubscribeHeading = payload["howToSubscribeHeading"]?.toString()?.trim()?.ifBlank { null }?.take(60)
                    ?: "How to Subscribe",
                autoSyncLivePrices = autoSync,
                step1Title = payload["step1Title"]?.toString()?.trim()?.ifBlank { null }?.take(80)
                    ?: "Pick a plan duration",
                customStep1Text = payload["customStep1Text"]?.toString()?.trim().orEmpty().take(260),
                steps = stepsRaw,
                quickHelpHeading = payload["quickHelpHeading"]?.toString()?.trim()?.ifBlank { null }?.take(60)
                    ?: "Quick Help Notes",
                quickHelpNotes = notesRaw,
                updatedAtMillis = (payload["updatedAt"] as? Number)?.toLong() ?: 0L
            )
        }
    }
}

/**
 * Live Firestore sync manager for `app_config/plans_help_guide` with SharedPreferences cache.
 */
object PlansHelpGuideManager {
    private const val TAG = "PlansHelpGuideManager"
    private const val PREFS_NAME = "skripzo_plans_help_guide_cache"
    private const val KEY_JSON = "guide_json"

    private val _config = MutableStateFlow(PlansHelpGuideConfig())
    val config: StateFlow<PlansHelpGuideConfig> = _config.asStateFlow()

    private var listener: ListenerRegistration? = null

    fun initializeFromLocalCache(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JSON, null) ?: return
        runCatching {
            val obj = JSONObject(raw)
            val benefits = mutableListOf<String>()
            obj.optJSONArray("benefits")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optString(i).trim().takeIf { it.isNotBlank() }?.let(benefits::add)
                }
            }
            val steps = mutableListOf<PlansHelpGuideStep>()
            obj.optJSONArray("steps")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val sObj = arr.optJSONObject(i) ?: continue
                    val title = sObj.optString("title").trim()
                    val detail = sObj.optString("detail").trim()
                    if (title.isNotBlank() || detail.isNotBlank()) {
                        steps.add(PlansHelpGuideStep(title.ifBlank { "Step" }, detail))
                    }
                }
            }
            val notes = mutableListOf<String>()
            obj.optJSONArray("quickHelpNotes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optString(i).trim().takeIf { it.isNotBlank() }?.let(notes::add)
                }
            }
            _config.value = PlansHelpGuideConfig(
                headerTitle = obj.optString("headerTitle", "Pro Benefits & Guide"),
                headerSubtitle = obj.optString("headerSubtitle", "How SKRIPZO Pro works"),
                benefitsHeading = obj.optString("benefitsHeading", "Why Go Pro"),
                benefits = benefits.ifEmpty { PlansHelpGuideConfig.DEFAULT_BENEFITS },
                howToSubscribeHeading = obj.optString("howToSubscribeHeading", "How to Subscribe"),
                autoSyncLivePrices = obj.optBoolean("autoSyncLivePrices", true),
                step1Title = obj.optString("step1Title", "Pick a plan duration"),
                customStep1Text = obj.optString("customStep1Text", ""),
                steps = steps.ifEmpty { PlansHelpGuideConfig.DEFAULT_STEPS },
                quickHelpHeading = obj.optString("quickHelpHeading", "Quick Help Notes"),
                quickHelpNotes = notes.ifEmpty { PlansHelpGuideConfig.DEFAULT_QUICK_HELP_NOTES },
                updatedAtMillis = obj.optLong("updatedAt", 0L)
            )
        }
    }

    fun attachLiveSync(context: Context) {
        if (listener != null) return
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) return
        val db = runCatching {
            FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
        }.getOrElse { return }

        listener = db.collection("app_config").document("plans_help_guide")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "plans_help_guide sync error: ${err.message}")
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) return@addSnapshotListener
                val parsed = PlansHelpGuideConfig.fromMap(snap.data)
                _config.value = parsed
                persistCache(appCtx, parsed)
            }
    }

    fun detachLiveSync() {
        listener?.remove()
        listener = null
    }

    private fun persistCache(context: Context, cfg: PlansHelpGuideConfig) {
        val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val obj = JSONObject().apply {
            put("headerTitle", cfg.headerTitle)
            put("headerSubtitle", cfg.headerSubtitle)
            put("benefitsHeading", cfg.benefitsHeading)
            put("benefits", JSONArray(cfg.benefits))
            put("howToSubscribeHeading", cfg.howToSubscribeHeading)
            put("autoSyncLivePrices", cfg.autoSyncLivePrices)
            put("step1Title", cfg.step1Title)
            put("customStep1Text", cfg.customStep1Text)
            put("steps", JSONArray().apply {
                cfg.steps.forEach { step ->
                    put(JSONObject().apply {
                        put("title", step.title)
                        put("detail", step.detail)
                    })
                }
            })
            put("quickHelpHeading", cfg.quickHelpHeading)
            put("quickHelpNotes", JSONArray(cfg.quickHelpNotes))
            put("updatedAt", cfg.updatedAtMillis)
        }
        prefs.edit().putString(KEY_JSON, obj.toString()).apply()
    }
}
