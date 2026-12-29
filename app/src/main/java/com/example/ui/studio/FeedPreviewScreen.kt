package com.example.ui.studio

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.AdGateManager
import com.example.core.AdPlacement
import com.example.data.model.AdsConfig
import com.example.ui.components.MinesafNativeAdCard
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow

/**
 * 100% Offline Thumbnail + Title Mobile Feed Preview simulator.
 * Uses the zero-permission Android Photo Picker (`PickVisualMedia`).
 */
@Composable
fun FeedPreviewScreen(
    initialTitle: String,
    adsConfig: AdsConfig,
    isSubscribed: Boolean,
    activity: Activity?,
    onOpenPlans: () -> Unit = {},
    onClose: () -> Unit
) {
    SkripzoLightSystemBarsEffect()
    BackHandler(onBack = onClose)

    val scheme = MaterialTheme.colorScheme
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var videoTitle by remember(initialTitle) {
        mutableStateOf(initialTitle.ifBlank { "I Tried This 1 Simple Edit — Retention Doubled in 7 Days!" })
    }
    var channelName by remember { mutableStateOf("Your Channel") }
    var durationBadge by remember { mutableStateOf("08:24") }
    var previewTab by remember { mutableIntStateOf(0) } // 0 = Home Feed, 1 = Shorts
    var darkFeedMode by remember { mutableStateOf(false) }
    var previewSwitches by remember { mutableIntStateOf(0) }

    val triggerAdIfDue: () -> Unit = {
        previewSwitches++
        if (previewSwitches % 3 == 0) {
            AdGateManager.triggerInterstitialSafely(
                activity = activity,
                adsConfig = adsConfig,
                isSubscribed = isSubscribed,
                placement = AdPlacement.TOOLS_TRANSITION_INTERSTITIAL
            ) {}
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            triggerAdIfDue()
        }
    }

    val titleLen = videoTitle.trim().length
    val (readabilityLabel, isIdealTitle) = when {
        titleLen == 0 -> "Enter a title to test truncation" to false
        titleLen in 45..60 -> "Ideal: $titleLen chars (fits crisp on mobile)" to true
        titleLen < 45 -> "Short ($titleLen chars) — room to add hook" to true
        else -> "Too long ($titleLen chars) — gets cut on mobile" to false
    }

    // Simulated YouTube Mobile Feed surface (intentionally switches light/dark for preview accuracy)
    val feedBg = if (darkFeedMode) Color(0xFF0F0F0F) else scheme.surface
    val feedInk = if (darkFeedMode) Color(0xFFF1F1F1) else scheme.onSurface
    val feedMuted = if (darkFeedMode) Color(0xFFAAAAAA) else scheme.onSurfaceVariant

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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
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
                        .testTag("feed_preview_back_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = scheme.onSurface, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Feed Preview", style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold), color = scheme.onSurface)
                    Text("100% offline mobile thumbnail check", style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = scheme.onSurfaceVariant)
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
                // Controls: Mode Tabs + Dark/Light Toggle
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(0 to "Home Feed", 1 to "Shorts Feed").forEach { (idx, label) ->
                        val selected = previewTab == idx
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) scheme.primary else scheme.surface,
                            border = BorderStroke(1.dp, if (selected) scheme.primary else SkripzoNeuTokens.Divider),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Tab) {
                                    previewTab = idx
                                    triggerAdIfDue()
                                }
                                .testTag("feed_preview_tab_$idx")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = if (selected) scheme.onPrimary else scheme.onSurface)
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text("Dark", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    Switch(
                        checked = darkFeedMode,
                        onCheckedChange = { darkFeedMode = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = scheme.onPrimary, checkedTrackColor = scheme.primary),
                        modifier = Modifier.testTag("feed_preview_dark_toggle")
                    )
                }

                // Live Preview Stage
                AnimatedContent(
                    targetState = previewTab,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "feed_preview_mode"
                ) { tab ->
                    if (tab == 0) {
                        // YouTube Mobile Home Feed 16:9 Card
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = feedBg,
                            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .background(if (darkFeedMode) Color(0xFF202020) else scheme.background)
                                        .clickable {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selectedImageUri != null) {
                                        AsyncImage(
                                            model = selectedImageUri,
                                            contentDescription = "Selected thumbnail preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Outlined.Add, contentDescription = "Pick thumbnail", tint = feedMuted, modifier = Modifier.size(32.dp))
                                            Text("Tap to pick thumbnail", style = MaterialTheme.typography.bodySmall, color = feedMuted)
                                        }
                                    }
                                    if (durationBadge.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.Black.copy(alpha = 0.80f),
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                                        ) {
                                            Text(
                                                text = durationBadge.trim(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(38.dp).clip(CircleShape).background(scheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = channelName.trim().take(1).uppercase().ifBlank { "Y" },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = scheme.primary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = videoTitle.ifBlank { "Your video title appears here" },
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
                                            color = feedInk,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${channelName.ifBlank { "Your Channel" }} • 12K views • 2 hours ago",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                            color = feedMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Shorts / Vertical 9:16 Safe-Zone Framing Preview
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 240.dp)
                                    .fillMaxWidth()
                                    .aspectRatio(9f / 16f)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(if (darkFeedMode) Color(0xFF181818) else Color(0xFF222222))
                                    .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(22.dp))
                                    .clickable {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                            ) {
                                if (selectedImageUri != null) {
                                    AsyncImage(
                                        model = selectedImageUri,
                                        contentDescription = "Shorts vertical thumbnail preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(40.dp))
                                            Text("Tap to pick vertical frame", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                                        }
                                    }
                                }
                                // Safe Zone Indicator Box
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 12.dp, top = 36.dp, end = 52.dp, bottom = 92.dp)
                                        .border(1.5.dp, scheme.primary.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                                ) {
                                    Text(
                                        text = "SAFE TEXT ZONE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                        color = scheme.primary,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                                // Simulated Right Rail UI Overlap Zone
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 8.dp, bottom = 78.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    repeat(4) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.35f))
                                        )
                                    }
                                }
                                // Simulated Bottom Caption / Title Overlap Zone
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.55f))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "@${channelName.ifBlank { "yourchannel" }.lowercase().replace(" ", "")}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = videoTitle.ifBlank { "Short title preview" },
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = Color.White.copy(alpha = 0.92f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Readability Check Badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isIdealTitle) scheme.primaryContainer else scheme.errorContainer,
                    border = BorderStroke(1.dp, if (isIdealTitle) scheme.primary.copy(alpha = 0.4f) else scheme.error.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = readabilityLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = if (isIdealTitle) scheme.primary else scheme.error,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }

                // Inputs Card
                SkripzoNeuCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SkripzoNeuButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            isAccent = true,
                            height = 48.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier.testTag("feed_preview_pick_image_btn")
                        ) {
                            Text(if (selectedImageUri == null) "Pick Thumbnail from Gallery" else "Change Thumbnail", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                        }
                        OutlinedTextField(
                            value = videoTitle,
                            onValueChange = { videoTitle = it.take(120) },
                            label = { Text("Video Title") },
                            maxLines = 2,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("feed_preview_title_input")
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = channelName,
                                onValueChange = { channelName = it.take(40) },
                                label = { Text("Channel Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1.3f)
                            )
                            OutlinedTextField(
                                value = durationBadge,
                                onValueChange = { durationBadge = it.take(8) },
                                label = { Text("Duration") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                    }
                }
                if (!isSubscribed && adsConfig.adsEnabled) {
                    com.example.ui.components.MinesafAdaptiveBannerAd(
                        slotKey = "feed_preview",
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
