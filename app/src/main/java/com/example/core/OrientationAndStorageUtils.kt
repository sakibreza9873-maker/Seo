package com.example.core

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Environment
import android.os.StatFs
import android.view.Display
import android.view.Surface
import java.io.File

data class StorageGuardReport(
    val availableBytes: Long,
    val totalBytes: Long,
    val availableMb: Long,
    val estimatedRemainingSeconds: Long,
    val isLowStorage: Boolean,
    val isCriticallyLow: Boolean,
    val summaryLabel: String
)

object OrientationAndStorageUtils {

    private const val LOW_STORAGE_THRESHOLD_BYTES = 500L * 1024L * 1024L // 500 MB
    private const val CRITICAL_STORAGE_THRESHOLD_BYTES = 150L * 1024L * 1024L // 150 MB

    /**
     * Reads the current display rotation exclusively via DisplayManager (safe across API 24-37+).
     */
    fun getDisplayRotation(context: Context): Int {
        return runCatching {
            val dm = context.getSystemService(DisplayManager::class.java)
            dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        }.getOrDefault(Surface.ROTATION_0)
    }

    /**
     * Computes available storage and estimated remaining recording time given the target bitrate.
     */
    fun inspectStorageGuard(
        context: Context,
        totalBitrateBps: Long
    ): StorageGuardReport {
        val targetDir: File = runCatching {
            context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        }.getOrElse { context.filesDir }

        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }

        val stat = runCatching { StatFs(targetDir.absolutePath) }.getOrNull()
        val availableBytes = stat?.availableBytes ?: 0L
        val totalBytes = stat?.totalBytes ?: 0L
        val availableMb = (availableBytes / (1024L * 1024L)).coerceAtLeast(0L)

        // Reserve 100 MB safety buffer so OS and app remain stable
        val usableBytes = (availableBytes - 100L * 1024L * 1024L).coerceAtLeast(0L)
        val safeBytesPerSec = (totalBitrateBps / 8L).coerceAtLeast(250_000L)
        val estSeconds = (usableBytes / safeBytesPerSec).coerceAtLeast(0L)

        val isLow = availableBytes < LOW_STORAGE_THRESHOLD_BYTES
        val isCritical = availableBytes < CRITICAL_STORAGE_THRESHOLD_BYTES

        val mins = estSeconds / 60L
        val secs = estSeconds % 60L
        val timeText = when {
            estSeconds <= 0L -> "0m"
            mins >= 60L -> "${mins / 60L}h ${mins % 60L}m"
            mins > 0L -> "${mins}m ${secs}s"
            else -> "${secs}s"
        }
        val freeText = if (availableMb >= 1024L) {
            String.format("%.1f GB free", availableMb / 1024.0)
        } else {
            "$availableMb MB free"
        }

        return StorageGuardReport(
            availableBytes = availableBytes,
            totalBytes = totalBytes,
            availableMb = availableMb,
            estimatedRemainingSeconds = estSeconds,
            isLowStorage = isLow,
            isCriticallyLow = isCritical,
            summaryLabel = "$freeText • ~$timeText left"
        )
    }
}
