package com.example.core

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class UploadReminderSettings(
    val enabled: Boolean = false,
    val hourOfDay: Int = 21, // 9:00 PM
    val minute: Int = 0,
    val repeatDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7), // Calendar.SUNDAY=1 .. SATURDAY=7
    val prePrepMinutes: Int = 30, // 15 | 30 | 60
    val checklistState: List<Boolean> = listOf(false, false, false, false, false),
    val streakCount: Int = 0,
    val lastUploadDoneDate: String = ""
) {
    val allChecklistDone: Boolean
        get() = checklistState.size == 5 && checklistState.all { it }

    val formattedTime: String
        get() {
            val h12 = when {
                hourOfDay == 0 -> 12
                hourOfDay > 12 -> hourOfDay - 12
                else -> hourOfDay
            }
            val amPm = if (hourOfDay >= 12) "PM" else "AM"
            return String.format(Locale.US, "%d:%02d %s", h12, minute, amPm)
        }
}

/**
 * Pure, unit-testable streak calculation helper.
 */
object UploadStreakCalculator {
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayKey(nowMillis: Long = System.currentTimeMillis()): String {
        return synchronized(dateFmt) { dateFmt.format(Date(nowMillis)) }
    }

    fun yesterdayKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return synchronized(dateFmt) { dateFmt.format(cal.time) }
    }

    fun computeNextStreak(currentStreak: Int, lastDoneDate: String, todayDate: String, yesterdayDate: String): Int {
        return when {
            lastDoneDate == todayDate -> currentStreak.coerceAtLeast(1)
            lastDoneDate == yesterdayDate -> currentStreak.coerceAtLeast(0) + 1
            else -> 1
        }
    }
}

object UploadReminderStore {
    private const val PREFS_NAME = "skripzo_upload_reminder"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"
    private const val KEY_DAYS = "repeat_days"
    private const val KEY_OFFSET = "offset_min"
    private const val KEY_CHECKLIST = "checklist"
    private const val KEY_STREAK = "streak_count"
    private const val KEY_LAST_DONE = "last_done_date"

    fun load(context: Context): UploadReminderSettings {
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawDays = p.getString(KEY_DAYS, "1,2,3,4,5,6,7").orEmpty()
        val days = rawDays.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }.toSet()
            .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }
        val rawCheck = p.getString(KEY_CHECKLIST, "0,0,0,0,0").orEmpty()
        val checks = rawCheck.split(",").map { it == "1" }.take(5)
        val paddedChecks = if (checks.size == 5) checks else List(5) { idx -> checks.getOrElse(idx) { false } }
        return UploadReminderSettings(
            enabled = p.getBoolean(KEY_ENABLED, false),
            hourOfDay = p.getInt(KEY_HOUR, 21).coerceIn(0, 23),
            minute = p.getInt(KEY_MINUTE, 0).coerceIn(0, 59),
            repeatDays = days,
            prePrepMinutes = p.getInt(KEY_OFFSET, 30).let { if (it in setOf(15, 30, 60)) it else 30 },
            checklistState = paddedChecks,
            streakCount = p.getInt(KEY_STREAK, 0).coerceAtLeast(0),
            lastUploadDoneDate = p.getString(KEY_LAST_DONE, "").orEmpty()
        )
    }

    fun save(context: Context, settings: UploadReminderSettings) {
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        p.edit()
            .putBoolean(KEY_ENABLED, settings.enabled)
            .putInt(KEY_HOUR, settings.hourOfDay.coerceIn(0, 23))
            .putInt(KEY_MINUTE, settings.minute.coerceIn(0, 59))
            .putString(KEY_DAYS, settings.repeatDays.sorted().joinToString(","))
            .putInt(KEY_OFFSET, settings.prePrepMinutes)
            .putString(KEY_CHECKLIST, settings.checklistState.take(5).joinToString(",") { if (it) "1" else "0" })
            .putInt(KEY_STREAK, settings.streakCount.coerceAtLeast(0))
            .putString(KEY_LAST_DONE, settings.lastUploadDoneDate)
            .apply()
    }
}

object UploadReminderScheduler {
    const val CHANNEL_ID = "skripzo_upload_reminders"
    const val ACTION_TRIGGER = "com.minesaf.in.ACTION_UPLOAD_REMINDER"
    const val EXTRA_NAV_TARGET = "skripzo_nav_target"
    const val TARGET_RANKIQ = "rankiq"
    const val TARGET_TELEPROMPTER = "teleprompter"
    private const val REQUEST_CODE = 4201

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Upload Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Pre-upload prep alerts and creator consistency reminders"
                enableVibration(true)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    fun scheduleNext(context: Context, settings: UploadReminderSettings): Boolean {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(AlarmManager::class.java) ?: return false
        val pi = PendingIntent.getBroadcast(
            appCtx,
            REQUEST_CODE,
            Intent(appCtx, UploadReminderReceiver::class.java).apply {
                action = ACTION_TRIGGER
                putExtra("offset_min", settings.prePrepMinutes)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!settings.enabled || settings.repeatDays.isEmpty()) {
            runCatching { am.cancel(pi) }
            return true
        }

        ensureChannel(appCtx)
        val triggerAt = computeNextTriggerMillis(settings)
        return runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            true
        }.getOrDefault(false)
    }

    private fun computeNextTriggerMillis(settings: UploadReminderSettings): Long {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        for (dayOffset in 0..7) {
            cal.timeInMillis = now
            cal.add(Calendar.DAY_OF_YEAR, dayOffset)
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            if (dow in settings.repeatDays) {
                cal.set(Calendar.HOUR_OF_DAY, settings.hourOfDay)
                cal.set(Calendar.MINUTE, settings.minute)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val alertTime = cal.timeInMillis - (settings.prePrepMinutes * 60_000L)
                if (alertTime > now + 5_000L) {
                    return alertTime
                }
            }
        }
        return now + 24L * 60L * 60L * 1000L
    }
}

/**
 * Play Store-safe local notification receiver (no USE_FULL_SCREEN_INTENT).
 * Re-schedules the next matching repeat day automatically after firing.
 */
class UploadReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val settings = UploadReminderStore.load(context)
        if (!settings.enabled) return

        UploadReminderScheduler.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val seoIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(UploadReminderScheduler.EXTRA_NAV_TARGET, UploadReminderScheduler.TARGET_RANKIQ)
        }
        val seoPi = PendingIntent.getActivity(
            context,
            4202,
            seoIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val teleIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(UploadReminderScheduler.EXTRA_NAV_TARGET, UploadReminderScheduler.TARGET_TELEPROMPTER)
        }
        val telePi = PendingIntent.getActivity(
            context,
            4203,
            teleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, UploadReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Upload Prep Time! (${settings.prePrepMinutes} min left)")
            .setContentText("Target upload: ${settings.formattedTime}. Finish your 5-point checklist now.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(seoPi)
            .addAction(0, "Generate SEO Pack", seoPi)
            .addAction(0, "Open Teleprompter", telePi)
            .build()

        runCatching {
            val mgr = context.getSystemService(NotificationManager::class.java)
            mgr?.notify(4201, notification)
        }
        // Schedule next repeating alarm cleanly
        UploadReminderScheduler.scheduleNext(context, settings)
    }
}
