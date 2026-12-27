package com.example.core

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class UserSessionDevice(
    val deviceId: String = "",
    val deviceModel: String = "Android Device",
    val lastActiveAt: Timestamp? = null,
    val revoked: Boolean = false
)

/**
 * Tracks active login devices under users/{uid}/sessions/{deviceId}.
 * Allows users to view logged-in devices and revoke all other sessions in real time.
 */
object SessionSecurityManager {

    private const val TAG = "SessionSecurity"
    private const val PREFS_NAME = "skripzo_device_session_prefs"
    private const val KEY_DEVICE_ID = "device_id_v1"

    private var currentSessionListener: ListenerRegistration? = null
    private var attachedUid: String = ""

    fun getCurrentDeviceId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cached = prefs.getString(KEY_DEVICE_ID, null).orEmpty()
        if (cached.isNotBlank()) return cached
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().trim()
        val id = if (androidId.length >= 6) {
            "dev_${androidId.take(24)}"
        } else {
            "dev_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        }
        prefs.edit().putString(KEY_DEVICE_ID, id).apply()
        return id
    }

    fun getCurrentDeviceModel(): String {
        val mfr = Build.MANUFACTURER.orEmpty().trim().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty().trim()
        return listOf(mfr, model).filter { it.isNotBlank() }.distinct().joinToString(" ")
            .ifBlank { "Android Device" }
            .take(80)
    }

    private fun getDb(context: Context): FirebaseFirestore =
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))

    fun attachAndRegisterSession(
        context: Context,
        uid: String,
        onCurrentSessionRevoked: () -> Unit
    ) {
        if (uid.isBlank() || !isFirebaseInitialized(context)) return
        detach()
        attachedUid = uid
        val deviceId = getCurrentDeviceId(context)
        val db = getDb(context)
        val docRef = db.collection("users").document(uid).collection("sessions").document(deviceId)

        val payload = hashMapOf<String, Any>(
            "deviceModel" to getCurrentDeviceModel(),
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "revoked" to false
        )
        docRef.set(payload, SetOptions.merge())
            .addOnFailureListener { e ->
                Log.w(TAG, "Failed to register session: ${e.message}")
            }

        var localBootComplete = false
        currentSessionListener = docRef.addSnapshotListener { snap, error ->
            if (error != null) {
                Log.w(TAG, "Session listener error: ${error.message}")
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) return@addSnapshotListener
            val revoked = snap.getBoolean("revoked") == true
            if (revoked && localBootComplete) {
                Log.w(TAG, "Current device session was revoked remotely — signing out.")
                onCurrentSessionRevoked()
            } else if (!revoked) {
                localBootComplete = true
            }
        }
    }

    fun detach() {
        currentSessionListener?.remove()
        currentSessionListener = null
        attachedUid = ""
    }

    fun observeUserSessions(context: Context, uid: String): Flow<List<UserSessionDevice>> = callbackFlow {
        if (uid.isBlank() || !isFirebaseInitialized(context)) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val db = getDb(context)
        val reg = db.collection("users").document(uid).collection("sessions")
            .orderBy("lastActiveAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observeUserSessions error: ${error.message}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { doc ->
                    val revoked = doc.getBoolean("revoked") == true
                    if (revoked) return@mapNotNull null
                    UserSessionDevice(
                        deviceId = doc.id,
                        deviceModel = doc.getString("deviceModel").orEmpty().ifBlank { "Android Device" },
                        lastActiveAt = doc.getTimestamp(
                            "lastActiveAt",
                            com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ),
                        revoked = false
                    )
                }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun revokeOtherDevices(context: Context, uid: String): Result<Int> = runCatching {
        require(uid.isNotBlank()) { "User not signed in" }
        val currentId = getCurrentDeviceId(context)
        val db = getDb(context)
        val col = db.collection("users").document(uid).collection("sessions")
        val snap = col.get().await()
        val others = snap.documents.filter { it.id != currentId && it.getBoolean("revoked") != true }
        if (others.isEmpty()) return@runCatching 0
        val batch = db.batch()
        others.forEach { doc ->
            batch.update(
                doc.reference,
                mapOf(
                    "revoked" to true,
                    "lastActiveAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        others.size
    }

    suspend fun markCurrentDeviceSignedOut(context: Context, uid: String) {
        if (uid.isBlank() || !isFirebaseInitialized(context)) return
        runCatching {
            val deviceId = getCurrentDeviceId(context)
            getDb(context).collection("users").document(uid)
                .collection("sessions").document(deviceId)
                .set(
                    mapOf(
                        "deviceModel" to getCurrentDeviceModel(),
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "revoked" to true
                    ),
                    SetOptions.merge()
                ).await()
        }
    }
}
