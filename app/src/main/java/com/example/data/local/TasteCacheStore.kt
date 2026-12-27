package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.CommunityPollDraft
import com.example.data.model.CoreContextV1
import com.example.data.model.CoreEngineConstants
import com.example.data.model.KeywordCategoryGroup
import com.example.data.model.PreferenceAction
import com.example.data.model.PsychologyScores
import com.example.data.model.ScanIqAuditEntry
import com.example.data.model.SourceMeta
import com.example.data.model.StyleAngle
import com.example.data.model.StyleBiasRecommendation
import com.example.data.model.TitleScoreDetail
import com.example.data.model.ToneSegment
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Cached RankIQ/CoreEngine output entry keyed by (scriptHash, mode, language)
 * persisted in `taste_cache_v1` with bounded LRU capacity (100 entries) and rollback support.
 */
data class TasteCachedBundle(
    val cacheKey: String,
    val scriptHash: String,
    val mode: String,
    val language: String,
    val titles: List<String>,
    val pairedTitlesWithHashtag: List<String>,
    val titleScores: List<TitleScoreDetail> = emptyList(),
    val description: String,
    val hashtags: List<String>,
    val keywords: List<String>,
    val keywordCategoryGroups: List<KeywordCategoryGroup>,
    val contextV1: CoreContextV1,
    val trendsUrl: String,
    val trendsWorldwideUrl: String = "",
    val qualityScore: Int,
    val hookIqHooks: List<String> = emptyList(),
    val cutIqBeats: List<String> = emptyList(),
    val communityPoll: CommunityPollDraft? = null,
    val lastAccessedMillis: Long = System.currentTimeMillis()
)

data class CacheLookupOutcome(
    val cacheHit: Boolean,
    val cachedBundle: TasteCachedBundle? = null
)

/**
 * Persistent store backed by SharedPreferences `"taste_cache_v1"` (or an in-memory map for JVM unit tests).
 *
 * Implements:
 * - Step 3 `cacheLookup`: max 100 LRU entries, rollback snapshot before writes, automatic recovery on corrupted JSON.
 * - Step 5 `preferenceMemory`: `{ copyTitle: 2, editCopyTitle: 3, copyDesc: 2, saveDraft: 2, openTrends: 1, skipRegen: -1 }`,
 *   exploitRatio = 0.75 / exploreRatio = 0.25 + 1-tap `resetPreferenceMemory()`.
 * - Step 8 `scanIqVerification`: persistent `auditLog` trail.
 */
class TasteCacheStore private constructor(
    private val prefs: SharedPreferences?
) {
    private val lock = Any()
    private val inMemoryStore = linkedMapOf<String, String>()

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(
            CoreEngineConstants.TASTE_CACHE_STORE_KEY,
            Context.MODE_PRIVATE
        )
    )

    companion object {
        private const val KEY_ENTRIES_JSON = "entries_json"
        private const val KEY_ROLLBACK_JSON = "rollback_entries_json"
        private const val KEY_PREF_WEIGHTS_JSON = "pref_weights_json"
        private const val KEY_AUDIT_LOGS_JSON = "scaniq_audit_logs_json"

        fun createInMemoryForTest(): TasteCacheStore = TasteCacheStore(prefs = null)

        fun buildCacheKey(scriptHash: String, mode: String, language: String): String =
            "${scriptHash.trim()}|${mode.trim().lowercase(Locale.ROOT)}|${language.trim().lowercase(Locale.ROOT)}"
    }

    private fun readString(key: String): String? = synchronized(lock) {
        if (prefs != null) prefs.getString(key, null) else inMemoryStore[key]
    }

    private fun writeStrings(pairs: Map<String, String>) = synchronized(lock) {
        if (prefs != null) {
            prefs.edit().apply {
                pairs.forEach { (k, v) -> putString(k, v) }
            }.apply()
        } else {
            inMemoryStore.putAll(pairs)
        }
    }

    fun cacheLookup(scriptHash: String, mode: String, language: String): CacheLookupOutcome = synchronized(lock) {
        val targetKey = buildCacheKey(scriptHash, mode, language)
        val entries = readEntriesWithRollbackRecovery()
        val match = entries.firstOrNull { it.cacheKey == targetKey } ?: return@synchronized CacheLookupOutcome(
            cacheHit = false,
            cachedBundle = null
        )
        // Touch LRU timestamp
        val touched = match.copy(lastAccessedMillis = System.currentTimeMillis())
        val updated = (entries.filterNot { it.cacheKey == targetKey } + touched)
            .sortedByDescending { it.lastAccessedMillis }
            .take(CoreEngineConstants.CACHE_MAX_ENTRIES)
        persistEntriesSafely(updated, saveRollback = false)
        CacheLookupOutcome(cacheHit = true, cachedBundle = touched)
    }

    fun putCachedBundle(bundle: TasteCachedBundle) = synchronized(lock) {
        val current = readEntriesWithRollbackRecovery()
        val updated = (current.filterNot { it.cacheKey == bundle.cacheKey } +
            bundle.copy(lastAccessedMillis = System.currentTimeMillis()))
            .sortedByDescending { it.lastAccessedMillis }
            .take(CoreEngineConstants.CACHE_MAX_ENTRIES)
        persistEntriesSafely(updated, saveRollback = true)
    }

    fun cachedEntryCount(): Int = synchronized(lock) {
        readEntriesWithRollbackRecovery().size
    }

    /**
     * Explicit rollback helper to restore the previous `taste_cache_v1` snapshot.
     */
    fun rollbackLastCacheWrite(): Boolean = synchronized(lock) {
        val rollbackRaw = readString(KEY_ROLLBACK_JSON) ?: return@synchronized false
        val parsed = parseEntriesArray(rollbackRaw) ?: return@synchronized false
        writeStrings(mapOf(KEY_ENTRIES_JSON to serializeEntries(parsed).toString()))
        true
    }

    /**
     * Allows unit tests (or corruption simulation) to verify automatic rollback recovery.
     */
    internal fun injectCorruptPrimaryForTest(corruptPayload: String) = synchronized(lock) {
        writeStrings(mapOf(KEY_ENTRIES_JSON to corruptPayload))
    }

    fun recordPreferenceSignal(
        topic: String,
        angle: StyleAngle,
        action: PreferenceAction
    ) = synchronized(lock) {
        val root = readPrefRoot()
        val topicKey = normalizeTopicKey(topic)

        val angleScores = root.optJSONObject("angles") ?: JSONObject()
        val nextAngleScore = (angleScores.optInt(angle.name, 0) + action.weight).coerceIn(-50, 500)
        angleScores.put(angle.name, nextAngleScore)
        root.put("angles", angleScores)

        if (topicKey.isNotBlank()) {
            val topicScores = root.optJSONObject("topics") ?: JSONObject()
            val nextTopicScore = (topicScores.optInt(topicKey, 0) + action.weight).coerceIn(-50, 500)
            topicScores.put(topicKey, nextTopicScore)
            root.put("topics", topicScores)
        }

        val actionCounts = root.optJSONObject("actions") ?: JSONObject()
        actionCounts.put(action.key, actionCounts.optInt(action.key, 0) + 1)
        root.put("actions", actionCounts)

        writeStrings(mapOf(KEY_PREF_WEIGHTS_JSON to root.toString()))
    }

    fun resolveStyleBias(topic: String, deterministicSeed: Int = 0): StyleBiasRecommendation = synchronized(lock) {
        val root = readPrefRoot()
        val angleScoresObj = root.optJSONObject("angles") ?: JSONObject()
        val topicScoresObj = root.optJSONObject("topics") ?: JSONObject()

        val scoreMap = StyleAngle.entries.associate { angle ->
            angle.name to angleScoresObj.optInt(angle.name, 0)
        }
        val bestAngle = StyleAngle.entries.maxByOrNull { scoreMap[it.name] ?: 0 } ?: StyleAngle.SEARCH_FOCUSED
        val remainingAngles = StyleAngle.entries.filterNot { it == bestAngle }
        val exploreIdx = kotlin.math.abs(deterministicSeed) % remainingAngles.size.coerceAtLeast(1)
        val exploreAngle = remainingAngles.getOrElse(exploreIdx) { StyleAngle.CURIOSITY_GAP }

        val topicScore = topicScoresObj.optInt(normalizeTopicKey(topic), 0)
        StyleBiasRecommendation(
            styleBias = bestAngle,
            explorationSlot = exploreAngle,
            exploitRatio = CoreEngineConstants.EXPLOIT_RATIO,
            exploreRatio = CoreEngineConstants.EXPLORE_RATIO,
            topicPreferenceScore = topicScore,
            weightsByAngle = scoreMap
        )
    }

    /**
     * Step 5: 1-tap Reset Style Memory (`allowReset = true`).
     * Clears preference weights without deleting cached bundles or ScanIQ audit trail.
     */
    fun resetPreferenceMemory() = synchronized(lock) {
        writeStrings(mapOf(KEY_PREF_WEIGHTS_JSON to "{}"))
    }

    fun appendScanIqAuditLog(entry: ScanIqAuditEntry) = synchronized(lock) {
        val arr = runCatching {
            JSONArray(readString(KEY_AUDIT_LOGS_JSON) ?: "[]")
        }.getOrElse { JSONArray() }

        val obj = JSONObject().apply {
            put("id", entry.id)
            put("timestampMillis", entry.timestampMillis)
            put("verdict", entry.verdict)
            put("actionTaken", entry.actionTaken)
            put("hardBlocked", entry.hardBlocked)
            put("categories", JSONArray(entry.categories))
            put("selfVerified", entry.selfVerified)
            put("topic", entry.topic)
        }
        val next = JSONArray().apply {
            put(obj)
            for (i in 0 until kotlin.math.min(arr.length(), 99)) {
                arr.optJSONObject(i)?.let { put(it) }
            }
        }
        writeStrings(mapOf(KEY_AUDIT_LOGS_JSON to next.toString()))
    }

    fun readScanIqAuditLogs(): List<ScanIqAuditEntry> = synchronized(lock) {
        val arr = runCatching {
            JSONArray(readString(KEY_AUDIT_LOGS_JSON) ?: "[]")
        }.getOrElse { return@synchronized emptyList() }
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val catsArr = o.optJSONArray("categories") ?: JSONArray()
            val cats = (0 until catsArr.length()).mapNotNull { idx -> catsArr.optString(idx).takeIf { it.isNotBlank() } }
            ScanIqAuditEntry(
                id = o.optString("id"),
                timestampMillis = o.optLong("timestampMillis"),
                verdict = o.optString("verdict"),
                actionTaken = o.optString("actionTaken"),
                hardBlocked = o.optBoolean("hardBlocked"),
                categories = cats,
                selfVerified = o.optBoolean("selfVerified"),
                topic = o.optString("topic")
            )
        }
    }

    fun clearAll() = synchronized(lock) {
        if (prefs != null) {
            prefs.edit().clear().apply()
        } else {
            inMemoryStore.clear()
        }
    }

    private fun normalizeTopicKey(topic: String): String =
        topic.trim().lowercase(Locale.ROOT).replace(Regex("""\s+"""), "_").take(64)

    private fun readPrefRoot(): JSONObject {
        val raw = readString(KEY_PREF_WEIGHTS_JSON) ?: return JSONObject()
        return runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
    }

    private fun readEntriesWithRollbackRecovery(): List<TasteCachedBundle> {
        val primaryRaw = readString(KEY_ENTRIES_JSON)
        if (!primaryRaw.isNullOrBlank()) {
            val parsed = parseEntriesArray(primaryRaw)
            if (parsed != null) return parsed
            // Corrupted primary JSON detected -> roll back automatically to previous good snapshot
            val rollbackRaw = readString(KEY_ROLLBACK_JSON)
            if (!rollbackRaw.isNullOrBlank()) {
                val restored = parseEntriesArray(rollbackRaw)
                if (restored != null) {
                    writeStrings(mapOf(KEY_ENTRIES_JSON to serializeEntries(restored).toString()))
                    return restored
                }
            }
        }
        return emptyList()
    }

    private fun persistEntriesSafely(entries: List<TasteCachedBundle>, saveRollback: Boolean) {
        val existingRaw = readString(KEY_ENTRIES_JSON)
        val encoded = serializeEntries(entries).toString()
        val payload = linkedMapOf(KEY_ENTRIES_JSON to encoded)
        if (saveRollback && !existingRaw.isNullOrBlank() && parseEntriesArray(existingRaw) != null) {
            payload[KEY_ROLLBACK_JSON] = existingRaw
        }
        writeStrings(payload)
    }

    private fun serializeEntries(entries: List<TasteCachedBundle>): JSONArray {
        val arr = JSONArray()
        for (e in entries.take(CoreEngineConstants.CACHE_MAX_ENTRIES)) {
            arr.put(JSONObject().apply {
                put("cacheKey", e.cacheKey)
                put("scriptHash", e.scriptHash)
                put("mode", e.mode)
                put("language", e.language)
                put("titles", JSONArray(e.titles))
                put("pairedTitlesWithHashtag", JSONArray(e.pairedTitlesWithHashtag))
                put("titleScores", JSONArray().apply {
                    e.titleScores.forEach { ts ->
                        put(JSONObject().apply {
                            put("title", ts.title)
                            put("slot", ts.slot)
                            put("score", ts.score)
                            put("topicMatch", ts.topicMatch)
                            put("feelingArcFit", ts.feelingArcFit)
                            put("psychLever", ts.psychLever)
                            put("tasteBias", ts.tasteBias)
                        })
                    }
                })
                put("description", e.description)
                put("hashtags", JSONArray(e.hashtags))
                put("keywords", JSONArray(e.keywords))
                put("keywordCategoryGroups", JSONArray().apply {
                    e.keywordCategoryGroups.forEach { g ->
                        put(JSONObject().apply {
                            put("categoryTitle", g.categoryTitle)
                            put("items", JSONArray(g.items))
                        })
                    }
                })
                put("trendsUrl", e.trendsUrl)
                put("trendsWorldwideUrl", e.trendsWorldwideUrl)
                put("qualityScore", e.qualityScore)
                put("hookIqHooks", JSONArray(e.hookIqHooks))
                put("cutIqBeats", JSONArray(e.cutIqBeats))
                if (e.communityPoll != null) {
                    put("communityPoll", JSONObject().apply {
                        put("question", e.communityPoll.question)
                        put("pollType", e.communityPoll.pollType)
                        put("options", JSONArray(e.communityPoll.options))
                        put("includeOtherReplySlot", e.communityPoll.includeOtherReplySlot)
                        put("otherReplySlotLabel", e.communityPoll.otherReplySlotLabel)
                        put("language", e.communityPoll.language)
                        put("groundedInCatch", e.communityPoll.groundedInCatch)
                    })
                }
                put("lastAccessedMillis", e.lastAccessedMillis)
                put("contextV1", serializeContext(e.contextV1))
            })
        }
        return arr
    }

    private fun serializeContext(c: CoreContextV1): JSONObject = JSONObject().apply {
        put("key", c.key)
        put("origin", c.sourceMeta.origin ?: "")
        put("fileName", c.sourceMeta.fileName ?: "")
        put("rawLabelHidden", c.sourceMeta.rawLabelHidden)
        put("quarantinedTokens", JSONArray(c.sourceMeta.quarantinedTokens))
        put("cleanScript", c.cleanScript)
        put("language", c.language)
        put("languageLocked", c.languageLocked)
        put("format", c.format)
        put("topic", c.topic)
        put("problem", c.problem)
        put("benefit", c.benefit)
        put("hiddenCatch", c.hiddenCatch)
        put("toneSegments", JSONArray().apply {
            c.toneSegments.forEach { seg ->
                put(JSONObject().apply {
                    put("timestamp", seg.timestamp)
                    put("toneTag", seg.toneTag)
                    put("summary", seg.summary)
                })
            }
        })
        put("feelingArc", JSONArray(c.feelingArc))
        put("curiosityGap", c.psychologyScores.curiosityGap)
        put("lossAversion", c.psychologyScores.lossAversion)
        put("selfRelevance", c.psychologyScores.selfRelevance)
        put("effortToReward", c.psychologyScores.effortToReward)
        put("regionalContextTerms", JSONArray(c.regionalContextTerms))
        put("sourceAttribution", JSONObject().apply {
            c.sourceAttribution.forEach { (k, v) -> put(k, v) }
        })
    }

    private fun parseEntriesArray(raw: String): List<TasteCachedBundle>? {
        return runCatching {
            val arr = JSONArray(raw)
            val result = mutableListOf<TasteCachedBundle>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val ctxObj = o.optJSONObject("contextV1") ?: JSONObject()
                val attrObj = ctxObj.optJSONObject("sourceAttribution") ?: JSONObject()
                val attrMap = linkedMapOf<String, String>()
                attrObj.keys().forEach { k -> attrMap[k] = attrObj.optString(k) }

                val groupsArr = o.optJSONArray("keywordCategoryGroups") ?: JSONArray()
                val groups = (0 until groupsArr.length()).mapNotNull { gi ->
                    val go = groupsArr.optJSONObject(gi) ?: return@mapNotNull null
                    KeywordCategoryGroup(
                        categoryTitle = go.optString("categoryTitle"),
                        items = jsonArrayToList(go.optJSONArray("items"))
                    )
                }

                val scoresArr = o.optJSONArray("titleScores") ?: JSONArray()
                val titleScores = (0 until scoresArr.length()).mapNotNull { si ->
                    val so = scoresArr.optJSONObject(si) ?: return@mapNotNull null
                    TitleScoreDetail(
                        title = so.optString("title"),
                        slot = so.optString("slot", "best_match"),
                        score = so.optDouble("score", 0.0),
                        topicMatch = so.optDouble("topicMatch", 0.0),
                        feelingArcFit = so.optDouble("feelingArcFit", 0.0),
                        psychLever = so.optDouble("psychLever", 0.0),
                        tasteBias = so.optDouble("tasteBias", 0.0)
                    )
                }

                val segsArr = ctxObj.optJSONArray("toneSegments") ?: JSONArray()
                val toneSegs = (0 until segsArr.length()).mapNotNull { ti ->
                    val to = segsArr.optJSONObject(ti) ?: return@mapNotNull null
                    ToneSegment(
                        timestamp = to.optString("timestamp"),
                        toneTag = to.optString("toneTag", "serious"),
                        summary = to.optString("summary")
                    )
                }

                result.add(
                    TasteCachedBundle(
                        cacheKey = o.optString("cacheKey"),
                        scriptHash = o.optString("scriptHash"),
                        mode = o.optString("mode"),
                        language = o.optString("language"),
                        titles = jsonArrayToList(o.optJSONArray("titles")),
                        pairedTitlesWithHashtag = jsonArrayToList(o.optJSONArray("pairedTitlesWithHashtag")),
                        titleScores = titleScores,
                        description = o.optString("description"),
                        hashtags = jsonArrayToList(o.optJSONArray("hashtags")),
                        keywords = jsonArrayToList(o.optJSONArray("keywords")),
                        keywordCategoryGroups = groups,
                        trendsUrl = o.optString("trendsUrl"),
                        trendsWorldwideUrl = o.optString("trendsWorldwideUrl"),
                        qualityScore = o.optInt("qualityScore", 88),
                        hookIqHooks = jsonArrayToList(o.optJSONArray("hookIqHooks")),
                        cutIqBeats = jsonArrayToList(o.optJSONArray("cutIqBeats")),
                        communityPoll = o.optJSONObject("communityPoll")?.let { po ->
                            val q = po.optString("question").trim()
                            val opts = jsonArrayToList(po.optJSONArray("options"))
                            if (q.isBlank() && opts.isEmpty()) null else CommunityPollDraft(
                                question = q,
                                pollType = po.optString("pollType", "choice"),
                                options = opts,
                                includeOtherReplySlot = po.optBoolean("includeOtherReplySlot", true),
                                otherReplySlotLabel = po.optString("otherReplySlotLabel", "Other (Reply below in comments)"),
                                language = po.optString("language", "hinglish"),
                                groundedInCatch = po.optString("groundedInCatch")
                            )
                        },
                        lastAccessedMillis = o.optLong("lastAccessedMillis"),
                        contextV1 = CoreContextV1(
                            key = ctxObj.optString("key", CoreEngineConstants.CONTEXT_KEY),
                            sourceMeta = SourceMeta(
                                origin = ctxObj.optString("origin").takeIf { it.isNotBlank() },
                                fileName = ctxObj.optString("fileName").takeIf { it.isNotBlank() },
                                rawLabelHidden = ctxObj.optBoolean("rawLabelHidden", true),
                                quarantinedTokens = jsonArrayToList(ctxObj.optJSONArray("quarantinedTokens"))
                            ),
                            cleanScript = ctxObj.optString("cleanScript"),
                            language = ctxObj.optString("language", "hinglish"),
                            languageLocked = ctxObj.optBoolean("languageLocked", true),
                            format = ctxObj.optString("format", "long"),
                            topic = ctxObj.optString("topic"),
                            problem = ctxObj.optString("problem"),
                            benefit = ctxObj.optString("benefit"),
                            hiddenCatch = ctxObj.optString("hiddenCatch"),
                            toneSegments = toneSegs,
                            feelingArc = jsonArrayToList(ctxObj.optJSONArray("feelingArc")),
                            psychologyScores = PsychologyScores(
                                curiosityGap = ctxObj.optInt("curiosityGap"),
                                lossAversion = ctxObj.optInt("lossAversion"),
                                selfRelevance = ctxObj.optInt("selfRelevance"),
                                effortToReward = ctxObj.optInt("effortToReward")
                            ),
                            regionalContextTerms = jsonArrayToList(ctxObj.optJSONArray("regionalContextTerms")),
                            sourceAttribution = attrMap
                        )
                    )
                )
            }
            result
        }.getOrNull()
    }

    private fun jsonArrayToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
    }
}
