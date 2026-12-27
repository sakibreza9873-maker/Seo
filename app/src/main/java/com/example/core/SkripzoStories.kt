package com.example.core

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URI
import java.util.Locale

data class SkripzoStory(
    val id: String = "",
    val title: String = "SKRIPZO Story",
    val type: String = "image", // "video_direct" | "video_link" | "image"
    val mediaUrl: String = "",
    val fitMode: String = "fit", // "fit" | "fill"
    val caption: String = "",
    val ctaTitle: String = "",
    val ctaUrl: String = "",
    val shareUrl: String = "",
    val isActive: Boolean = true,
    val likesCount: Int = 0,
    val commentsCount: Int = 0,
    val createdAtMillis: Long = 0L
) {
    companion object {
        fun fromSnapshot(snap: DocumentSnapshot): SkripzoStory? {
            val mediaUrl = snap.getString("media_url").orEmpty().trim()
            if (mediaUrl.isEmpty()) return null
            val rawType = snap.getString("type").orEmpty().trim()
            val safeType = if (rawType in listOf("video_direct", "video_link", "image")) rawType else "image"
            val rawFit = snap.getString("fit_mode").orEmpty().trim()
            val safeFit = if (rawFit == "fill") "fill" else "fit"
            val ts = snap.get("created_at") as? Timestamp
            val likesNum = snap.get("likes_count") as? Number
            val commentsNum = snap.get("comments_count") as? Number
            return SkripzoStory(
                id = snap.id,
                title = snap.getString("title").orEmpty().trim().ifEmpty { "SKRIPZO Story" }.take(100),
                type = safeType,
                mediaUrl = mediaUrl,
                fitMode = safeFit,
                caption = snap.getString("caption").orEmpty().trim().take(500),
                ctaTitle = snap.getString("cta_title").orEmpty().trim().take(60),
                ctaUrl = snap.getString("cta_url").orEmpty().trim().take(600),
                shareUrl = snap.getString("share_url").orEmpty().trim().take(600),
                isActive = snap.getBoolean("is_active") != false,
                likesCount = (likesNum?.toInt() ?: 0).coerceAtLeast(0),
                commentsCount = (commentsNum?.toInt() ?: 0).coerceAtLeast(0),
                createdAtMillis = ts?.toDate()?.time ?: 0L
            )
        }
    }
}

data class SkripzoStoryComment(
    val id: String = "",
    val uid: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val activePlan: String = "Free",
    val text: String = "",
    val createdAtMillis: Long = 0L
) {
    companion object {
        fun fromSnapshot(snap: DocumentSnapshot): SkripzoStoryComment {
            val ts = snap.get("created_at") as? Timestamp
            return SkripzoStoryComment(
                id = snap.id,
                uid = snap.getString("uid").orEmpty(),
                userName = snap.getString("user_name").orEmpty().ifBlank { "Creator" },
                userEmail = snap.getString("user_email").orEmpty(),
                activePlan = snap.getString("active_plan").orEmpty().ifBlank { "Free" },
                text = snap.getString("text").orEmpty(),
                createdAtMillis = ts?.toDate()?.time ?: 0L
            )
        }
    }
}

object StoryMediaHelpers {
    private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")

    fun isDataWebpUrl(url: String): Boolean =
        url.trim().startsWith("data:image/webp;base64,", ignoreCase = true) ||
            url.trim().startsWith("data:image/png;base64,", ignoreCase = true) ||
            url.trim().startsWith("data:image/jpeg;base64,", ignoreCase = true)

    fun isSafeHttpsUrl(rawUrl: String): Boolean =
        FestivalThemeEligibility.isAllowedThemeImageUrl(rawUrl) && !isDataWebpUrl(rawUrl)

    fun isDirectVideoUrl(rawUrl: String): Boolean {
        val lower = rawUrl.trim().lowercase(Locale.US)
        val pathOnly = lower.substringBefore('?')
        return pathOnly.endsWith(".mp4") || pathOnly.endsWith(".webm") || pathOnly.endsWith(".mov")
    }

    /**
     * Converts standard YouTube, Shorts, or youtu.be URLs into a privacy-enhanced embed URL.
     */
    fun extractYouTubeEmbedUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (!isSafeHttpsUrl(trimmed)) return null
        return try {
            val uri = URI(trimmed)
            val host = uri.host?.lowercase(Locale.US).orEmpty().removePrefix("www.")
            val path = uri.path.orEmpty()
            val candidateId = when {
                host == "youtu.be" -> path.trim('/').substringBefore('/')
                host == "youtube.com" || host == "m.youtube.com" || host == "youtube-nocookie.com" -> when {
                    path.startsWith("/shorts/") -> path.removePrefix("/shorts/").substringBefore('/')
                    path.startsWith("/embed/") -> path.removePrefix("/embed/").substringBefore('/')
                    path == "/watch" -> uri.query.orEmpty()
                        .split('&')
                        .firstOrNull { it.startsWith("v=") }
                        ?.removePrefix("v=")
                        .orEmpty()
                    else -> ""
                }
                else -> ""
            }
            if (YOUTUBE_ID_REGEX.matches(candidateId)) {
                "https://www.youtube-nocookie.com/embed/$candidateId?autoplay=1&playsinline=1&rel=0&modestbranding=1"
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Safely decodes a `data:image/...;base64,...` string into a Bitmap capped at 1440px max edge.
     */
    fun decodeBase64Bitmap(dataUrl: String): Bitmap? {
        val comma = dataUrl.indexOf(',')
        if (comma <= 0 || comma >= dataUrl.length - 1) return null
        return runCatching {
            val bytes = Base64.decode(dataUrl.substring(comma + 1).trim(), Base64.DEFAULT)
            if (bytes.isEmpty() || bytes.size > 2 * 1024 * 1024) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while ((bounds.outWidth / sample) > 1440 || (bounds.outHeight / sample) > 1440) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        }.getOrNull()
    }
}

object SkripzoStoriesManager {
    private const val TAG = "SkripzoStoriesManager"
    private const val PREFS_NAME = "skripzo_stories_prefs"
    private const val KEY_SEEN_IDS = "seen_story_ids_csv"

    private val _stories = MutableStateFlow<List<SkripzoStory>>(emptyList())
    val stories: StateFlow<List<SkripzoStory>> = _stories.asStateFlow()

    private val _seenIds = MutableStateFlow<Set<String>>(emptySet())
    val seenIds: StateFlow<Set<String>> = _seenIds.asStateFlow()

    private val _hasUnseenStories = MutableStateFlow(false)
    val hasUnseenStories: StateFlow<Boolean> = _hasUnseenStories.asStateFlow()

    private val _likedStoryIds = MutableStateFlow<Set<String>>(emptySet())
    val likedStoryIds: StateFlow<Set<String>> = _likedStoryIds.asStateFlow()

    private val _activeComments = MutableStateFlow<List<SkripzoStoryComment>>(emptyList())
    val activeComments: StateFlow<List<SkripzoStoryComment>> = _activeComments.asStateFlow()

    @Volatile
    private var storiesListener: ListenerRegistration? = null

    @Volatile
    private var commentsListener: ListenerRegistration? = null

    @Volatile
    private var attachedUid: String? = null

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun db(context: Context): FirebaseFirestore? {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) return null
        val dbId = appCtx.getString(R.string.firestore_database_id).trim()
        return if (dbId.isNotEmpty()) {
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
        } else {
            FirebaseFirestore.getInstance()
        }
    }

    fun initializeSeenFromCache(context: Context) {
        val csv = prefs(context).getString(KEY_SEEN_IDS, "").orEmpty()
        val parsed = csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        _seenIds.value = parsed
        recomputeUnseen()
    }

    fun attachLiveSync(context: Context, currentUid: String?) {
        val appCtx = context.applicationContext
        initializeSeenFromCache(appCtx)
        if (currentUid.isNullOrBlank()) {
            detachLiveSync()
            return
        }
        if (attachedUid == currentUid && storiesListener != null) return
        detachLiveSync()
        attachedUid = currentUid

        val firestore = db(appCtx) ?: return
        storiesListener = firestore.collection("app_stories")
            .whereEqualTo("is_active", true)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "app_stories listener warning: ${error.message}")
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { SkripzoStory.fromSnapshot(it) }
                    ?.sortedBy { it.createdAtMillis }
                    ?: emptyList()
                _stories.value = list
                recomputeUnseen()
                // Check which stories the signed-in user already liked (lightweight get per story)
                list.forEach { story ->
                    firestore.collection("app_stories")
                        .document(story.id)
                        .collection("likes")
                        .document(currentUid)
                        .get()
                        .addOnSuccessListener { likeSnap ->
                            val current = _likedStoryIds.value.toMutableSet()
                            if (likeSnap.exists()) current.add(story.id) else current.remove(story.id)
                            _likedStoryIds.value = current
                        }
                }
            }
    }

    fun detachLiveSync() {
        storiesListener?.remove()
        storiesListener = null
        detachCommentsListener()
        attachedUid = null
    }

    fun markStorySeen(context: Context, storyId: String) {
        val id = storyId.trim()
        if (id.isEmpty()) return
        val updated = _seenIds.value.toMutableSet().apply { add(id) }
        _seenIds.value = updated
        prefs(context).edit().putString(KEY_SEEN_IDS, updated.joinToString(",")).apply()
        recomputeUnseen()
    }

    private fun recomputeUnseen() {
        val activeIds = _stories.value.map { it.id }.toSet()
        _hasUnseenStories.value = activeIds.any { it !in _seenIds.value }
    }

    fun toggleLike(
        context: Context,
        story: SkripzoStory,
        userUid: String,
        userName: String,
        userEmail: String,
        activePlan: String
    ) {
        val firestore = db(context) ?: return
        if (userUid.isBlank()) return
        val alreadyLiked = _likedStoryIds.value.contains(story.id)
        val newLikedSet = _likedStoryIds.value.toMutableSet().apply {
            if (alreadyLiked) remove(story.id) else add(story.id)
        }
        _likedStoryIds.value = newLikedSet
        val storyRef = firestore.collection("app_stories").document(story.id)
        val likeRef = storyRef.collection("likes").document(userUid)

        if (alreadyLiked) {
            likeRef.delete().addOnSuccessListener {
                if (story.likesCount > 0) {
                    storyRef.update("likes_count", FieldValue.increment(-1))
                }
            }.addOnFailureListener {
                Log.w(TAG, "Unlike failed: ${it.message}")
            }
        } else {
            val payload = hashMapOf(
                "uid" to userUid,
                "user_name" to userName.trim().ifBlank { "Creator" }.take(120),
                "user_email" to userEmail.trim().take(160),
                "active_plan" to activePlan.trim().ifBlank { "Free" }.take(80),
                "created_at" to FieldValue.serverTimestamp()
            )
            likeRef.set(payload).addOnSuccessListener {
                storyRef.update("likes_count", FieldValue.increment(1))
            }.addOnFailureListener {
                Log.w(TAG, "Like failed: ${it.message}")
            }
        }
    }

    fun listenComments(context: Context, storyId: String) {
        detachCommentsListener()
        _activeComments.value = emptyList()
        val firestore = db(context) ?: return
        commentsListener = firestore.collection("app_stories")
            .document(storyId)
            .collection("comments")
            .orderBy("created_at", Query.Direction.DESCENDING)
            .limit(80)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "comments listener warning: ${error.message}")
                    return@addSnapshotListener
                }
                _activeComments.value = snap?.documents
                    ?.map { SkripzoStoryComment.fromSnapshot(it) }
                    ?: emptyList()
            }
    }

    fun detachCommentsListener() {
        commentsListener?.remove()
        commentsListener = null
    }

    fun postComment(
        context: Context,
        storyId: String,
        userUid: String,
        userName: String,
        userEmail: String,
        activePlan: String,
        rawText: String,
        onComplete: (Boolean) -> Unit
    ) {
        val text = rawText.trim().take(400)
        if (text.isEmpty() || userUid.isBlank()) {
            onComplete(false)
            return
        }
        val firestore = db(context) ?: run {
            onComplete(false)
            return
        }
        val storyRef = firestore.collection("app_stories").document(storyId)
        val payload = hashMapOf(
            "uid" to userUid,
            "user_name" to userName.trim().ifBlank { "Creator" }.take(120),
            "user_email" to userEmail.trim().take(160),
            "active_plan" to activePlan.trim().ifBlank { "Free" }.take(80),
            "text" to text,
            "created_at" to FieldValue.serverTimestamp()
        )
        storyRef.collection("comments")
            .add(payload)
            .addOnSuccessListener {
                storyRef.update("comments_count", FieldValue.increment(1))
                onComplete(true)
            }
            .addOnFailureListener {
                Log.w(TAG, "Post comment failed: ${it.message}")
                onComplete(false)
            }
    }
}
