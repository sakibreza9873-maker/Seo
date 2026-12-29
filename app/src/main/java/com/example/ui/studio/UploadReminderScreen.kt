package com.example.ui.studio

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.AdPlacement
import com.example.core.UploadReminderScheduler
import com.example.core.UploadReminderStore
import com.example.core.UploadStreakCalculator
import com.example.data.model.AdsConfig
import com.example.ui.components.MinesafNativeAdCard
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import java.util.Calendar

private val CHECKLIST_ITEMS = listOf(
    "Title & Hook checked (under 60–70 chars)",
    "Thumbnail ready & readable on mobile",
    "Description, chapters (00:00) & hashtags added",
    "Pinned comment & CTA ready",
    "Audio / Policy / Sponsor safety checked"
)

private val DAY_OPTIONS = listOf(
    Calendar.MONDAY to "Mon",
    Calendar.TUESDAY to "Tue",
    Calendar.WEDNESDAY to "Wed",
    Calendar.THURSDAY to "Thu",
    Calendar.FRIDAY to "Fri",
    Calendar.SATURDAY to "Sat",
    Calendar.SUNDAY to "Sun"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadReminderScreen(
    adsConfig: AdsConfig,
    isSubscribed: Boolean,
    initialCloudStreak: Int,
    initialCloudLastDate: String,
    onSyncStreakToCloud: (Int, String) -> Unit,
    onOpenRankIq: () -> Unit,
    onOpenTeleprompter: () -> Unit,
    onOpenPlans: () -> Unit = {},
    onClose: () -> Unit,
    onToast: (String) -> Unit
) {
    SkripzoLightSystemBarsEffect()
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    var settings by remember {
        val loaded = UploadReminderStore.load(context)
        val mergedStreak = maxOf(loaded.streakCount, initialCloudStreak)
        val mergedDate = if (loaded.lastUploadDoneDate.isNotBlank()) loaded.lastUploadDoneDate else initialCloudLastDate
        mutableStateOf(loaded.copy(streakCount = mergedStreak, lastUploadDoneDate = mergedDate))
    }

    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            val updated = settings.copy(enabled = true)
            settings = updated
            UploadReminderStore.save(context, updated)
            UploadReminderScheduler.scheduleNext(context, updated)
            onToast("Upload reminder scheduled for ${updated.formattedTime}")
        } else {
            onToast("Notification permission declined. You can enable it in Settings anytime.")
        }
    }

    val updateAndSave: (com.example.core.UploadReminderSettings) -> Unit = { next ->
        settings = next
        UploadReminderStore.save(context, next)
        UploadReminderScheduler.scheduleNext(context, next)
    }

    val todayKey = remember { UploadStreakCalculator.todayKey() }
    val doneToday = settings.lastUploadDoneDate == todayKey
    val checkedCount = settings.checklistState.count { it }
    val animatedProgress by animateFloatAsState(
        targetValue = checkedCount / 5f,
        animationSpec = tween(250),
        label = "checklist_progress"
    )

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.12f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .skripzoNeuShadow(cornerRadius = 22.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.34f)
                        .clip(CircleShape)
                        .background(scheme.surface)
                        .border(1.dp, SkripzoNeuTokens.Divider, CircleShape)
                        .clickable(role = Role.Button, onClick = onClose)
                        .testTag("upload_reminder_back_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = scheme.onSurface, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Upload Reminder", style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold), color = scheme.onSurface)
                    Text("Smart prep alert, checklist & streak", style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = scheme.onSurfaceVariant)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Streak Banner Card
                SkripzoNeuCard(cornerRadius = 22.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                            .animateContentSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "🔥 ${settings.streakCount}-Day Streak",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 22.sp),
                                color = scheme.primary
                            )
                            Text(
                                text = if (doneToday) "Today's upload is locked in! Keep it up." else "Complete your checklist & mark today's upload done.",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant
                            )
                        }
                        if (doneToday) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = "Done today", tint = scheme.primary, modifier = Modifier.size(30.dp))
                        }
                    }
                }

                // Smart Reminder Schedule Card
                SkripzoNeuCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                            .animateContentSize(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Notifications, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                                Text("Pre-Prep Alert", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                            }
                            Switch(
                                checked = settings.enabled,
                                onCheckedChange = { enable ->
                                    if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        updateAndSave(settings.copy(enabled = enable))
                                        onToast(if (enable) "Alert scheduled for ${settings.formattedTime}" else "Upload reminder turned off")
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = scheme.onPrimary, checkedTrackColor = scheme.primary),
                                modifier = Modifier.testTag("upload_reminder_toggle")
                            )
                        }

                        // Target Upload Time Picker Row
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = scheme.background,
                            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable(role = Role.Button) {
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            updateAndSave(settings.copy(hourOfDay = hour, minute = minute))
                                        },
                                        settings.hourOfDay,
                                        settings.minute,
                                        false
                                    ).show()
                                }
                                .testTag("upload_time_picker_row")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Target Upload Time", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = scheme.onSurfaceVariant)
                                Text(settings.formattedTime, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = scheme.primary)
                            }
                        }

                        // Pre-Prep Offset Chips
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Remind me before upload", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(15 to "15 min", 30 to "30 min", 60 to "1 hour").forEach { (mins, label) ->
                                    val selected = settings.prePrepMinutes == mins
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) scheme.primary else scheme.background,
                                        border = BorderStroke(1.dp, if (selected) scheme.primary else SkripzoNeuTokens.Divider),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable(role = Role.Tab) { updateAndSave(settings.copy(prePrepMinutes = mins)) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = if (selected) scheme.onPrimary else scheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }

                        // Repeat Days Presets + Custom
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Repeat Days", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    setOf(1, 2, 3, 4, 5, 6, 7) to "Daily",
                                    setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY) to "Mon/Wed/Fri"
                                ).forEach { (presetDays, label) ->
                                    val selected = settings.repeatDays == presetDays
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) scheme.primaryContainer else scheme.background,
                                        border = BorderStroke(1.dp, if (selected) scheme.primary else SkripzoNeuTokens.Divider),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable(role = Role.Button) { updateAndSave(settings.copy(repeatDays = presetDays)) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                            Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = if (selected) scheme.primary else scheme.onSurface)
                                        }
                                    }
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                DAY_OPTIONS.forEach { (dayConst, shortName) ->
                                    val active = dayConst in settings.repeatDays
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (active) scheme.primary else scheme.background,
                                        border = BorderStroke(1.dp, if (active) scheme.primary else SkripzoNeuTokens.Divider),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .heightIn(min = 48.dp)
                                            .clickable(role = Role.Checkbox) {
                                                val nextDays = if (active && settings.repeatDays.size > 1) {
                                                    settings.repeatDays - dayConst
                                                } else {
                                                    settings.repeatDays + dayConst
                                                }
                                                updateAndSave(settings.copy(repeatDays = nextDays))
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp)) {
                                            Text(shortName, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = if (active) scheme.onPrimary else scheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }

                        // Quick Actions matching Notification Buttons
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SkripzoNeuButton(
                                onClick = onOpenRankIq,
                                height = 48.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Generate SEO", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            SkripzoNeuButton(
                                onClick = onOpenTeleprompter,
                                height = 48.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Teleprompter", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                // 5-Point Pre-Upload Checklist
                SkripzoNeuCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("5-Point Pre-Upload Checklist", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                            Text("$checkedCount/5", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = scheme.primary)
                        }
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            color = scheme.primary,
                            trackColor = scheme.background,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                        CHECKLIST_ITEMS.forEachIndexed { idx, label ->
                            val isChecked = settings.checklistState.getOrElse(idx) { false }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Checkbox) {
                                        val nextList = settings.checklistState.toMutableList().apply { this[idx] = !isChecked }
                                        updateAndSave(settings.copy(checklistState = nextList))
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        val nextList = settings.checklistState.toMutableList().apply { this[idx] = checked }
                                        updateAndSave(settings.copy(checklistState = nextList))
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = scheme.primary, checkmarkColor = scheme.onPrimary)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal), color = scheme.onSurface)
                            }
                        }

                        SkripzoNeuButton(
                            onClick = {
                                val nextStreak = UploadStreakCalculator.computeNextStreak(
                                    currentStreak = settings.streakCount,
                                    lastDoneDate = settings.lastUploadDoneDate,
                                    todayDate = todayKey,
                                    yesterdayDate = UploadStreakCalculator.yesterdayKey()
                                )
                                val updated = settings.copy(streakCount = nextStreak, lastUploadDoneDate = todayKey)
                                updateAndSave(updated)
                                onSyncStreakToCloud(nextStreak, todayKey)
                                onToast("🔥 $nextStreak-Day Streak! Great consistency.")
                            },
                            enabled = settings.allChecklistDone && !doneToday,
                            isAccent = true,
                            height = 52.dp,
                            cornerRadius = 16.dp,
                            modifier = Modifier.testTag("mark_upload_done_btn")
                        ) {
                            Text(
                                text = if (doneToday) "Today's Upload Done ✓" else "Mark Today's Upload Done",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = scheme.onPrimary
                            )
                        }
                    }
                }
                if (!isSubscribed && adsConfig.adsEnabled) {
                    com.example.ui.components.MinesafAdaptiveBannerAd(
                        slotKey = "upload_reminder",
                        adsConfig = adsConfig,
                        isAdFree = isSubscribed,
                        onRemoveAdsClick = onOpenPlans
                    )
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
