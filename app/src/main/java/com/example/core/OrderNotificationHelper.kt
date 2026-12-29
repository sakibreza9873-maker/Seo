package com.example.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * Ensures the general high-priority notification channel exists for SKRIPZO push updates.
 */
object OrderNotificationHelper {
    const val GENERAL_CHANNEL_ID = "skripzo_general_alerts"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existingGeneral = manager.getNotificationChannel(GENERAL_CHANNEL_ID)
            if (existingGeneral == null) {
                val generalChannel = NotificationChannel(
                    GENERAL_CHANNEL_ID,
                    "SKRIPZO Updates & Broadcasts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Announcements, plan offers, and studio updates from SKRIPZO."
                    enableVibration(true)
                    enableLights(true)
                    setShowBadge(true)
                }
                manager.createNotificationChannel(generalChannel)
            }
        }
    }
}
