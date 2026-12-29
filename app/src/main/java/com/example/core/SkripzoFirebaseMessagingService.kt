package com.example.core

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.remote.MinesafFirestoreRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class SkripzoFirebaseMessagingService : FirebaseMessagingService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull().orEmpty()
        if (uid.isNotBlank() && token.isNotBlank()) {
            scope.launch {
                runCatching {
                    MinesafFirestoreRepository(applicationContext).syncFcmToken(uid, token)
                }
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        OrderNotificationHelper.ensureChannel(applicationContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val data = remoteMessage.data
        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: "SKRIPZO Update"
        val body = remoteMessage.notification?.body
            ?: data["message"]
            ?: return
        val deepLink = data["deepLink"].orEmpty().trim()
        val notifId = data["notifId"].orEmpty().ifBlank { System.currentTimeMillis().toString() }

        val intent = if (deepLink.startsWith("https://") || deepLink.startsWith("skripzo://")) {
            Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)).apply {
                setPackage(packageName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        } else {
            Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }

        val reqCode = (notifId.hashCode() and 0x7FFFFFFF)
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, "skripzo_general_alerts")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(reqCode, notification)
        }
    }

    companion object {
        private const val TAG = "SkripzoFcmSync"

        suspend fun syncTokenAndTopics(context: Context, uid: String, isProSubscriber: Boolean) {
            if (uid.isBlank() || !isFirebaseInitialized(context)) return
            runCatching {
                val messaging = FirebaseMessaging.getInstance()
                val token = messaging.token.await()
                if (token.isNotBlank()) {
                    MinesafFirestoreRepository(context.applicationContext).syncFcmToken(uid, token)
                }
                messaging.subscribeToTopic("all_users")
                if (isProSubscriber) {
                    messaging.subscribeToTopic("pro_users")
                    messaging.unsubscribeFromTopic("free_users")
                } else {
                    messaging.subscribeToTopic("free_users")
                    messaging.unsubscribeFromTopic("pro_users")
                }
            }.onFailure { err ->
                Log.w(TAG, "FCM token/topic sync warning: ${err.message}")
            }
        }
    }
}
