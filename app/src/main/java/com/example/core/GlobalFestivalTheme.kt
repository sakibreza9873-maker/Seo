package com.example.core

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.InetAddress
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Strongly typed schema mapping for Firestore `app_theme/live`.
 */
data class FestivalThemeConfig(
    val isActive: Boolean = false,
    val themeVersion: Int = 0,
    val festivalId: String = "",
    val canvasBgUrl: String = "",
    val canvasBgOpacity: Float = 0.40f,
    val audienceMode: String = "off", // "off" | "selected_users" | "all_users"
    val targetUserIds: List<String> = emptyList(),
    val startDate: String = "",
    val endDate: String = "",
    val popupEnabled: Boolean = false,
    val popupTitle: String = "",
    val popupMessage: String = "",
    val updatedAtMillis: Long = 0L
) {
    companion object {
        fun fromSnapshot(snap: DocumentSnapshot): FestivalThemeConfig {
            val rawMode = snap.getString("audience_mode").orEmpty().trim()
            val safeMode = if (rawMode in listOf("off", "selected_users", "all_users")) rawMode else "off"
            val versionNum = snap.get("theme_version") as? Number
            val opacityNum = snap.get("canvas_bg_opacity") as? Number
            val updatedMs = snap.getTimestamp("updatedAt")?.toDate()?.time
                ?: snap.getTimestamp("updated_at")?.toDate()?.time
                ?: 0L
            @Suppress("UNCHECKED_CAST")
            val rawTargets = snap.get("target_user_ids") as? List<Any?>
            val targets = rawTargets
                ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
                ?.take(500)
                ?: emptyList()

            return FestivalThemeConfig(
                isActive = snap.getBoolean("is_active") == true,
                themeVersion = (versionNum?.toInt() ?: 0).coerceIn(0, 1_000_000),
                festivalId = snap.getString("festival_id").orEmpty().trim().take(80),
                canvasBgUrl = snap.getString("canvas_bg_url").orEmpty().trim().take(800_000),
                canvasBgOpacity = (opacityNum?.toFloat() ?: 0.40f).coerceIn(0.15f, 1.0f),
                audienceMode = safeMode,
                targetUserIds = targets,
                startDate = snap.getString("start_date").orEmpty().trim(),
                endDate = snap.getString("end_date").orEmpty().trim(),
                popupEnabled = snap.getBoolean("popup_enabled") == true,
                popupTitle = snap.getString("popup_title").orEmpty().trim().take(120),
                popupMessage = snap.getString("popup_message").orEmpty().trim().take(600),
                updatedAtMillis = updatedMs
            )
        }
    }
}

/**
 * Immutable UI state consumed by [com.example.ui.components.GlobalThemeBackground]
 * and the one-time greeting popup across the entire app.
 */
data class ActiveFestivalThemeState(
    val isFestivalActive: Boolean = false,
    val festivalId: String = "",
    val themeVersion: Int = 0,
    val localImagePath: String? = null,
    val opacity: Float = 0.40f,
    val shouldShowGreetingPopup: Boolean = false,
    val popupTitle: String = "",
    val popupMessage: String = ""
)

/**
 * Pure, unit-testable eligibility and URL safety helpers for the Remote Festival Theme Engine.
 */
object FestivalThemeEligibility {
    private val DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun todayDateString(nowMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(nowMillis))
    }

    fun isExpired(endDate: String, todayYyyyMmDd: String): Boolean {
        val end = endDate.trim()
        if (!DATE_REGEX.matches(end) || !DATE_REGEX.matches(todayYyyyMmDd)) return false
        return todayYyyyMmDd > end
    }

    fun isNotStartedYet(startDate: String, todayYyyyMmDd: String): Boolean {
        val start = startDate.trim()
        if (!DATE_REGEX.matches(start) || !DATE_REGEX.matches(todayYyyyMmDd)) return false
        return todayYyyyMmDd < start
    }

    fun isEligible(
        config: FestivalThemeConfig,
        currentUid: String?,
        todayYyyyMmDd: String = todayDateString()
    ): Boolean {
        if (!config.isActive) return false
        if (config.canvasBgUrl.isBlank() || !isAllowedThemeImageUrl(config.canvasBgUrl)) return false
        if (isExpired(config.endDate, todayYyyyMmDd)) return false
        if (isNotStartedYet(config.startDate, todayYyyyMmDd)) return false
        return when (config.audienceMode) {
            "all_users" -> true
            "selected_users" -> !currentUid.isNullOrBlank() && config.targetUserIds.contains(currentUid)
            else -> false
        }
    }

    fun isDataImageUrl(rawUrl: String): Boolean {
        val t = rawUrl.trim()
        return t.startsWith("data:image/webp;base64,", ignoreCase = true) ||
            t.startsWith("data:image/png;base64,", ignoreCase = true) ||
            t.startsWith("data:image/jpeg;base64,", ignoreCase = true)
    }

    /**
     * Restricts theme image sources strictly to inline Base64 image data URLs (Spark plan)
     * or public HTTPS URLs (blocks HTTP, credentials, localhost, loopback, link-local, and private ranges).
     */
    fun isAllowedThemeImageUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        if (isDataImageUrl(trimmed)) {
            return trimmed.length <= 800_000
        }
        if (trimmed.length > 1000) return false
        return try {
            val uri = URI(trimmed)
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            if (!uri.userInfo.isNullOrEmpty()) return false
            val host = uri.host?.lowercase(Locale.US)?.trim().orEmpty()
            if (host.isEmpty() || host == "localhost" || host.endsWith(".local")) return false
            if (isDisallowedIpLiteral(host)) return false
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun isDisallowedIpLiteral(host: String): Boolean {
        val clean = host.removePrefix("[").removeSuffix("]")
        val ipv4Match = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$").matchEntire(clean)
        if (ipv4Match != null) {
            val (a, b) = ipv4Match.groupValues[1].toInt() to ipv4Match.groupValues[2].toInt()
            return a == 0 ||
                a == 10 ||
                a == 127 ||
                (a == 169 && b == 254) ||
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168)
        }
        if (clean == "::1" || clean.contains(":")) {
            return try {
                val addr = InetAddress.getByName(clean)
                addr.isLoopbackAddress || addr.isAnyLocalAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress
            } catch (_: Exception) {
                true
            }
        }
        return false
    }
}

/**
 * Manages local caching (0ms cold start, zero repeat Storage bandwidth), real-time Firestore sync
 * against `app_theme/live`, offline auto-expiry, instant kill-switch clearing, and one-time
 * greeting popup tracking per `festival_id`.
 */
object FestivalThemeManager {
    private const val TAG = "FestivalThemeManager"
    private const val PREFS_NAME = "skripzo_festival_theme_prefs"
    private const val CACHE_DIR_NAME = "festival_theme"
    private const val MAX_IMAGE_BYTES = 6L * 1024L * 1024L

    private const val KEY_ACTIVE = "is_active"
    private const val KEY_VERSION = "theme_version"
    private const val KEY_FESTIVAL_ID = "festival_id"
    private const val KEY_LOCAL_PATH = "local_image_path"
    private const val KEY_CACHED_URL = "cached_canvas_bg_url"
    private const val KEY_UPDATED_AT_MS = "cached_updated_at_ms"
    private const val KEY_OPACITY = "canvas_bg_opacity"
    private const val KEY_START_DATE = "start_date"
    private const val KEY_END_DATE = "end_date"
    private const val KEY_POPUP_ENABLED = "popup_enabled"
    private const val KEY_POPUP_TITLE = "popup_title"
    private const val KEY_POPUP_MESSAGE = "popup_message"
    private const val KEY_SEEN_FESTIVAL_PREFIX = "seen_greeting_popup_"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val _themeState = MutableStateFlow(ActiveFestivalThemeState())
    val themeState: StateFlow<ActiveFestivalThemeState> = _themeState.asStateFlow()

    @Volatile
    private var listenerRegistration: ListenerRegistration? = null

    @Volatile
    private var attachedUid: String? = null

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun cacheDir(context: Context): File =
        File(context.applicationContext.filesDir, CACHE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    /**
     * Synchronous <1ms cold-start hydration from SharedPreferences & local WebP cache.
     * Automatically clears expired cache offline if past `end_date`.
     */
    fun initializeFromLocalCache(context: Context) {
        val appCtx = context.applicationContext
        val p = prefs(appCtx)
        val active = p.getBoolean(KEY_ACTIVE, false)
        if (!active) {
            _themeState.value = ActiveFestivalThemeState()
            return
        }

        val today = FestivalThemeEligibility.todayDateString()
        val endDate = p.getString(KEY_END_DATE, "").orEmpty()
        val startDate = p.getString(KEY_START_DATE, "").orEmpty()
        if (FestivalThemeEligibility.isExpired(endDate, today)) {
            Log.i(TAG, "Cached festival theme expired ($endDate < $today); clearing cache.")
            clearCacheAndReset(appCtx)
            return
        }
        if (FestivalThemeEligibility.isNotStartedYet(startDate, today)) {
            _themeState.value = ActiveFestivalThemeState()
            return
        }

        val localPath = p.getString(KEY_LOCAL_PATH, null)
        val cachedFile = localPath?.let { File(it) }
        if (cachedFile == null || !cachedFile.exists() || cachedFile.length() == 0L) {
            _themeState.value = ActiveFestivalThemeState()
            return
        }

        val festivalId = p.getString(KEY_FESTIVAL_ID, "").orEmpty()
        val version = p.getInt(KEY_VERSION, 0)
        val opacity = p.getFloat(KEY_OPACITY, 0.40f).coerceIn(0.15f, 1.0f)
        val popupEnabled = p.getBoolean(KEY_POPUP_ENABLED, false)
        val popupTitle = p.getString(KEY_POPUP_TITLE, "").orEmpty()
        val popupMessage = p.getString(KEY_POPUP_MESSAGE, "").orEmpty()
        val alreadySeen = festivalId.isNotEmpty() && p.getBoolean(KEY_SEEN_FESTIVAL_PREFIX + festivalId, false)

        _themeState.value = ActiveFestivalThemeState(
            isFestivalActive = true,
            festivalId = festivalId,
            themeVersion = version,
            localImagePath = cachedFile.absolutePath,
            opacity = opacity,
            shouldShowGreetingPopup = popupEnabled && !alreadySeen && (popupTitle.isNotBlank() || popupMessage.isNotBlank()),
            popupTitle = popupTitle,
            popupMessage = popupMessage
        )
    }

    /**
     * Attaches a real-time Firestore listener to `app_theme/live` for the signed-in user.
     */
    fun attachLiveSync(context: Context, currentUid: String?) {
        val appCtx = context.applicationContext
        if (currentUid.isNullOrBlank()) {
            detachLiveSync()
            return
        }
        if (attachedUid == currentUid && listenerRegistration != null) {
            return
        }
        detachLiveSync()
        attachedUid = currentUid

        try {
            if (FirebaseApp.getApps(appCtx).isEmpty()) return
            val dbId = appCtx.getString(R.string.firestore_database_id).trim()
            val db = if (dbId.isNotEmpty()) {
                FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
            } else {
                FirebaseFirestore.getInstance()
            }

            listenerRegistration = db.collection("app_theme")
                .document("live")
                .addSnapshotListener { snap, error ->
                    if (error != null) {
                        Log.w(TAG, "app_theme/live listener warning: ${error.message}")
                        return@addSnapshotListener
                    }
                    if (snap == null || !snap.exists()) {
                        clearCacheAndReset(appCtx)
                        return@addSnapshotListener
                    }
                    val config = FestivalThemeConfig.fromSnapshot(snap)
                    handleIncomingConfig(appCtx, config, currentUid)
                }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to attach app_theme/live sync: ${e.message}")
        }
    }

    fun detachLiveSync() {
        listenerRegistration?.remove()
        listenerRegistration = null
        attachedUid = null
    }

    fun markGreetingPopupSeen(context: Context, festivalId: String) {
        val id = festivalId.trim()
        if (id.isNotEmpty()) {
            prefs(context).edit().putBoolean(KEY_SEEN_FESTIVAL_PREFIX + id, true).apply()
        }
        val curr = _themeState.value
        if (curr.shouldShowGreetingPopup) {
            _themeState.value = curr.copy(shouldShowGreetingPopup = false)
        }
    }

    private fun handleIncomingConfig(context: Context, config: FestivalThemeConfig, currentUid: String) {
        // Instant kill-switch or ineligible audience/date clears cached file immediately
        if (!FestivalThemeEligibility.isEligible(config, currentUid)) {
            clearCacheAndReset(context)
            return
        }

        val p = prefs(context)
        val cachedVersion = p.getInt(KEY_VERSION, -1)
        val cachedUrl = p.getString(KEY_CACHED_URL, null).orEmpty()
        val cachedUpdatedMs = p.getLong(KEY_UPDATED_AT_MS, 0L)
        val cachedPath = p.getString(KEY_LOCAL_PATH, null)
        val cachedFile = cachedPath?.let { File(it) }
        val hasValidCachedFile = cachedFile != null && cachedFile.exists() && cachedFile.length() > 0L

        val isExactSameMedia = cachedVersion == config.themeVersion &&
            cachedUrl == config.canvasBgUrl &&
            (config.updatedAtMillis <= 0L || config.updatedAtMillis <= cachedUpdatedMs)

        if (isExactSameMedia && hasValidCachedFile) {
            persistMetadata(p, config, cachedFile!!.absolutePath)
            publishActiveState(p, config, cachedFile.absolutePath)
            return
        }

        // Download fresh WebP whenever theme_version, canvasBgUrl, or updatedAt changes
        val cacheSuffix = ((config.canvasBgUrl + "|" + config.updatedAtMillis).hashCode().toUInt().toString(16))
        scope.launch {
            val downloaded = downloadThemeImage(context, config.canvasBgUrl, config.themeVersion, cacheSuffix)
            if (downloaded != null && downloaded.exists() && downloaded.length() > 0L) {
                deleteStaleCachedImages(context, keepFileName = downloaded.name)
                persistMetadata(p, config, downloaded.absolutePath)
                publishActiveState(p, config, downloaded.absolutePath)
            } else if (hasValidCachedFile && cachedUrl == config.canvasBgUrl) {
                // Keep prior valid cached image only if URL didn't change and offline download failed transiently
                publishActiveState(p, config, cachedFile!!.absolutePath)
            }
        }
    }

    private fun persistMetadata(p: SharedPreferences, config: FestivalThemeConfig, localPath: String) {
        p.edit()
            .putBoolean(KEY_ACTIVE, true)
            .putInt(KEY_VERSION, config.themeVersion)
            .putString(KEY_FESTIVAL_ID, config.festivalId)
            .putString(KEY_LOCAL_PATH, localPath)
            .putString(KEY_CACHED_URL, config.canvasBgUrl)
            .putLong(KEY_UPDATED_AT_MS, config.updatedAtMillis)
            .putFloat(KEY_OPACITY, config.canvasBgOpacity)
            .putString(KEY_START_DATE, config.startDate)
            .putString(KEY_END_DATE, config.endDate)
            .putBoolean(KEY_POPUP_ENABLED, config.popupEnabled)
            .putString(KEY_POPUP_TITLE, config.popupTitle)
            .putString(KEY_POPUP_MESSAGE, config.popupMessage)
            .apply()
    }

    private fun publishActiveState(p: SharedPreferences, config: FestivalThemeConfig, localPath: String) {
        val alreadySeen = config.festivalId.isNotEmpty() &&
            p.getBoolean(KEY_SEEN_FESTIVAL_PREFIX + config.festivalId, false)
        _themeState.value = ActiveFestivalThemeState(
            isFestivalActive = true,
            festivalId = config.festivalId,
            themeVersion = config.themeVersion,
            localImagePath = localPath,
            opacity = config.canvasBgOpacity.coerceIn(0.15f, 1.0f),
            shouldShowGreetingPopup = config.popupEnabled && !alreadySeen &&
                (config.popupTitle.isNotBlank() || config.popupMessage.isNotBlank()),
            popupTitle = config.popupTitle,
            popupMessage = config.popupMessage
        )
    }

    private fun clearCacheAndReset(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_ACTIVE, false)
            .putInt(KEY_VERSION, 0)
            .remove(KEY_FESTIVAL_ID)
            .remove(KEY_LOCAL_PATH)
            .remove(KEY_CACHED_URL)
            .remove(KEY_UPDATED_AT_MS)
            .remove(KEY_START_DATE)
            .remove(KEY_END_DATE)
            .putBoolean(KEY_POPUP_ENABLED, false)
            .remove(KEY_POPUP_TITLE)
            .remove(KEY_POPUP_MESSAGE)
            .apply()
        scope.launch {
            runCatching {
                cacheDir(context).listFiles()?.forEach { it.delete() }
            }
        }
        _themeState.value = ActiveFestivalThemeState()
    }

    private fun deleteStaleCachedImages(context: Context, keepFileName: String) {
        runCatching {
            cacheDir(context).listFiles()?.forEach { file ->
                if (file.name != keepFileName) file.delete()
            }
        }
    }

    private fun decodeAndCacheBase64Image(context: Context, dataUrl: String, version: Int, cacheSuffix: String): File? {
        val commaIdx = dataUrl.indexOf(',')
        if (commaIdx <= 0 || commaIdx >= dataUrl.length - 1) return null
        val targetDir = cacheDir(context)
        val tmpFile = File(targetDir, "theme_v${version}_${cacheSuffix}.tmp")
        val finalFile = File(targetDir, "theme_v${version}_${cacheSuffix}.webp")
        return try {
            val base64Part = dataUrl.substring(commaIdx + 1).trim()
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            if (bytes.isEmpty() || bytes.size.toLong() > MAX_IMAGE_BYTES) {
                return null
            }
            tmpFile.writeBytes(bytes)
            if (finalFile.exists()) finalFile.delete()
            if (!tmpFile.renameTo(finalFile)) {
                tmpFile.copyTo(finalFile, overwrite = true)
                tmpFile.delete()
            }
            finalFile
        } catch (e: Exception) {
            tmpFile.delete()
            Log.w(TAG, "Base64 theme image decode error: ${e.message}")
            null
        }
    }

    private fun downloadThemeImage(context: Context, rawUrl: String, version: Int, cacheSuffix: String): File? {
        if (!FestivalThemeEligibility.isAllowedThemeImageUrl(rawUrl)) return null
        if (FestivalThemeEligibility.isDataImageUrl(rawUrl)) {
            return decodeAndCacheBase64Image(context, rawUrl, version, cacheSuffix)
        }
        val targetDir = cacheDir(context)
        val tmpFile = File(targetDir, "theme_v${version}_${cacheSuffix}.tmp")
        val finalFile = File(targetDir, "theme_v${version}_${cacheSuffix}.webp")
        return try {
            val request = Request.Builder()
                .url(rawUrl)
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "Theme image download HTTP ${response.code}")
                    return null
                }
                val finalUrl = response.request.url.toString()
                if (!FestivalThemeEligibility.isAllowedThemeImageUrl(finalUrl)) {
                    Log.w(TAG, "Blocked disallowed redirect URL for theme image.")
                    return null
                }
                val contentType = response.header("Content-Type").orEmpty().lowercase(Locale.US)
                if (contentType.isNotEmpty() && !contentType.startsWith("image/")) {
                    Log.w(TAG, "Rejected non-image Content-Type: $contentType")
                    return null
                }
                val body = response.body ?: return null
                var totalBytes = 0L
                tmpFile.outputStream().use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            totalBytes += read
                            if (totalBytes > MAX_IMAGE_BYTES) {
                                throw IllegalStateException("Theme image exceeds 6 MB safety limit.")
                            }
                            out.write(buffer, 0, read)
                        }
                    }
                }
                if (totalBytes == 0L) {
                    tmpFile.delete()
                    return null
                }
                if (finalFile.exists()) finalFile.delete()
                if (!tmpFile.renameTo(finalFile)) {
                    tmpFile.copyTo(finalFile, overwrite = true)
                    tmpFile.delete()
                }
                finalFile
            }
        } catch (e: Exception) {
            tmpFile.delete()
            Log.w(TAG, "Theme download error: ${e.message}")
            null
        }
    }
}
