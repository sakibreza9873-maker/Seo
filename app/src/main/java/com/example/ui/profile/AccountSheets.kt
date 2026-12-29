package com.example.ui.profile

import android.content.Intent
import android.net.Uri
import android.util.Patterns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.UserAppPreferences
import com.example.data.model.CmsConfig
import com.example.data.model.SupportConfig
import com.example.data.model.ThemeMode
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.theme.themeVisualSpec
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Exact 6 themes specified for the Account Appearance picker sheet.
 */
internal val ACCOUNT_SIX_THEMES: List<Pair<ThemeMode, String>> = listOf(
    ThemeMode.MINT_BREEZE to "Mint Breeze • Light",
    ThemeMode.OBSIDIAN_GOLD to "Obsidian Gold",
    ThemeMode.NEON_NIGHT to "Neon Night",
    ThemeMode.MIDNIGHT_ROSE to "Midnight Rose",
    ThemeMode.CLEAN_PAPER to "Clean Paper",
    ThemeMode.BLUSH_STUDIO to "Blush Studio"
)

private enum class HelpHubTab(val label: String) {
    CONTACT("Contact"),
    PRIVACY("Privacy"),
    TERMS("Terms"),
    REFUND("Refund"),
    ABOUT("About")
}

@Composable
private fun neuFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = SkripzoNeuTokens.InkPrimary,
    unfocusedTextColor = SkripzoNeuTokens.InkPrimary,
    focusedContainerColor = SkripzoNeuTokens.CardSurface,
    unfocusedContainerColor = SkripzoNeuTokens.RaisedPill,
    focusedBorderColor = SkripzoNeuTokens.EmeraldActive,
    unfocusedBorderColor = SkripzoNeuTokens.Divider,
    errorBorderColor = SkripzoNeuTokens.Danger,
    cursorColor = SkripzoNeuTokens.EmeraldActive,
    focusedLabelColor = SkripzoNeuTokens.EmeraldActive,
    unfocusedLabelColor = SkripzoNeuTokens.InkSecondary
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountEditProfileSheet(
    profile: UserProfile,
    onSave: (
        firstName: String,
        lastName: String,
        age: Int,
        uniqueUserId: String,
        youtubeHandle: String,
        phoneNumber: String,
        customPhotoUrl: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var firstName by remember(profile) { mutableStateOf(profile.firstName) }
    var lastName by remember(profile) { mutableStateOf(profile.lastName) }
    var ageText by remember(profile) { mutableStateOf(profile.age.toString()) }
    var uniqueUserId by remember(profile) { mutableStateOf(profile.uniqueUserId) }
    var youtubeHandle by remember(profile) { mutableStateOf(profile.youtubeHandle) }
    var phoneDigits by remember(profile) {
        val seed = profile.phoneNumber.ifBlank { profile.primaryPhone }
        mutableStateOf(seed.filter(Char::isDigit).takeLast(10))
    }
    var phoneError by remember { mutableStateOf("") }
    var customPhotoUrl by remember(profile) { mutableStateOf(profile.customPhotoUrl) }
    var photoStatus by remember { mutableStateOf("") }

    val googlePhotoUrl = remember(profile.userId) {
        runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.photoUrl?.toString().orEmpty() }.getOrDefault("")
    }
    val customBitmap = remember(customPhotoUrl) {
        if (customPhotoUrl.startsWith("data:image/")) com.example.core.ProfileAvatarHelper.decodeDataUriBitmap(customPhotoUrl) else null
    }

    val photoPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = com.example.core.ProfileAvatarHelper.compressImageToDataUri(context, uri)
            if (encoded != null) {
                customPhotoUrl = encoded
                photoStatus = "Custom logo ready — tap Save Changes"
            } else {
                photoStatus = "Could not load image. Please pick another photo."
            }
        }
    }

    com.example.ui.components.SkripzoFloatingModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetHeaderRow(title = "Edit Profile", subtitle = "Photo, identity & linked WhatsApp number", onDismiss = onDismiss)

            // Avatar / Custom Channel Logo Picker Row
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SkripzoNeuTokens.RaisedPill,
                border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(SkripzoNeuTokens.MintAccentSoft)
                            .border(1.5.dp, SkripzoNeuTokens.MintRing, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            customBitmap != null -> androidx.compose.foundation.Image(
                                bitmap = customBitmap.asImageBitmap(),
                                contentDescription = "Selected logo",
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.size(56.dp)
                            )
                            customPhotoUrl.startsWith("https://") -> coil.compose.AsyncImage(
                                model = customPhotoUrl,
                                contentDescription = "Selected logo",
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.size(56.dp)
                            )
                            googlePhotoUrl.isNotBlank() -> coil.compose.AsyncImage(
                                model = googlePhotoUrl,
                                contentDescription = "Google photo",
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.size(56.dp)
                            )
                            else -> Text(
                                text = firstName.take(1).uppercase().ifBlank { "S" },
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = SkripzoNeuTokens.EmeraldActive
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (customPhotoUrl.isNotBlank()) "Custom Channel Logo" else if (googlePhotoUrl.isNotBlank()) "Google Profile Photo" else "Profile Avatar",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = SkripzoNeuTokens.InkPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier
                                    .clickable {
                                        photoPickerLauncher.launch(
                                            androidx.activity.result.PickVisualMediaRequest(
                                                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                                            )
                                        )
                                    }
                                    .testTag("account_upload_logo_btn")
                            ) {
                                Text(
                                    text = "Upload Logo",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            if (customPhotoUrl.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = SkripzoNeuTokens.CardSurface,
                                    border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                                    modifier = Modifier
                                        .clickable {
                                            customPhotoUrl = ""
                                            photoStatus = "Reset to Google profile photo"
                                        }
                                        .testTag("account_reset_photo_btn")
                                ) {
                                    Text(
                                        text = "Reset",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = SkripzoNeuTokens.InkSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        if (photoStatus.isNotBlank()) {
                            Text(
                                text = photoStatus,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = SkripzoNeuTokens.EmeraldActive
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    label = { Text("First Name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = neuFieldColors(),
                    modifier = Modifier.weight(1f).testTag("account_edit_first_name")
                )
                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = { Text("Last Name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = neuFieldColors(),
                    modifier = Modifier.weight(1f).testTag("account_edit_last_name")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 3) ageText = it },
                    label = { Text("Age") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    colors = neuFieldColors(),
                    modifier = Modifier.width(88.dp)
                )
                OutlinedTextField(
                    value = uniqueUserId,
                    onValueChange = { uniqueUserId = it },
                    label = { Text("Username / Handle") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = neuFieldColors(),
                    modifier = Modifier.weight(1f).testTag("account_edit_handle")
                )
            }

            OutlinedTextField(
                value = youtubeHandle,
                onValueChange = { youtubeHandle = it },
                label = { Text("YouTube Channel Handle") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = neuFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("account_edit_youtube")
            )

            OutlinedTextField(
                value = phoneDigits,
                onValueChange = { raw ->
                    val cleaned = raw.filter(Char::isDigit).take(10)
                    phoneDigits = cleaned
                    if (cleaned.isEmpty() || cleaned.length == 10) phoneError = ""
                },
                label = { Text("Mobile / WhatsApp Number (No OTP)") },
                prefix = { Text("+91 ", fontWeight = FontWeight.SemiBold, color = SkripzoNeuTokens.InkPrimary) },
                placeholder = { Text("10-digit Indian mobile number") },
                isError = phoneError.isNotBlank(),
                supportingText = if (phoneError.isNotBlank()) {
                    { Text(phoneError, color = SkripzoNeuTokens.Danger) }
                } else {
                    { Text("Optional contact number for account support. No OTP needed.", color = SkripzoNeuTokens.InkMuted) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                colors = neuFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("account_edit_phone")
            )

            Spacer(Modifier.height(4.dp))
            SkripzoNeuButton(
                onClick = {
                    if (phoneDigits.isNotEmpty() && phoneDigits.length != 10) {
                        phoneError = "Please enter a valid 10-digit mobile number"
                        return@SkripzoNeuButton
                    }
                    onSave(
                        firstName.trim(),
                        lastName.trim(),
                        (ageText.toIntOrNull() ?: 18).coerceIn(13, 120),
                        uniqueUserId.trim(),
                        youtubeHandle.trim(),
                        if (phoneDigits.length == 10) "+91$phoneDigits" else "",
                        customPhotoUrl
                    )
                },
                isAccent = true,
                height = 52.dp,
                modifier = Modifier.testTag("account_save_profile_btn")
            ) {
                Text(
                    text = "Save Changes",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
            com.example.ui.components.SkripzoBrandingMicroFooter(
                text = com.example.ui.components.SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "account_edit_micro_footer"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountThemePickerSheet(
    activeTheme: ThemeMode,
    onSelectTheme: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    com.example.ui.components.SkripzoFloatingModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetHeaderRow(
                title = "Appearance",
                subtitle = "Choose your studio theme — applies instantly",
                onDismiss = onDismiss
            )

            ACCOUNT_SIX_THEMES.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { (mode, displayLabel) ->
                        val spec = themeVisualSpec(mode)
                        val selected = activeTheme == mode
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SkripzoNeuTokens.CardSurface,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.Divider
                            ),
                            shadowElevation = if (selected) 4.dp else 1.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onSelectTheme(mode)
                                }
                                .testTag("theme_picker_${mode.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Mini swatch preview
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(spec.previewCanvas)
                                        .border(1.dp, spec.previewAccent.copy(alpha = 0.25f), RoundedCornerShape(11.dp))
                                        .padding(7.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.align(Alignment.CenterStart),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(spec.previewAccent)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(spec.previewSecondary)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(26.dp)
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(spec.previewSurface)
                                        )
                                    }
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(SkripzoNeuTokens.EmeraldActive),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = "Active Theme",
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = displayLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = SkripzoNeuTokens.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            com.example.ui.components.SkripzoBrandingMicroFooter(
                text = com.example.ui.components.SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "account_theme_micro_footer"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountAudioVoiceSheet(
    prefs: UserAppPreferences,
    onLanguageChange: (String) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onMutedChange: (Boolean) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var sliderSpeed by remember(prefs.ttsSpeed) { mutableFloatStateOf(prefs.ttsSpeed) }
    val languages = listOf("Hindi", "Hinglish", "English")

    com.example.ui.components.SkripzoFloatingModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SheetHeaderRow(
                title = "Audio & Voice",
                subtitle = "TTS speed, language lock & motion preferences",
                onDismiss = onDismiss
            )

            SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 22f, darkOffsetYPx = 8f, darkAlpha = 0.38f) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Default Language Lock",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SkripzoNeuTokens.InkPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        languages.forEach { lang ->
                            val selected = prefs.defaultLanguageLock.equals(lang, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.MintAccentSoft)
                                    .clickable { onLanguageChange(lang) }
                                    .testTag("audio_lang_${lang.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lang,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else SkripzoNeuTokens.InkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = SkripzoNeuTokens.Divider)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TTS Reading Speed",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = SkripzoNeuTokens.InkPrimary
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SkripzoNeuTokens.MintAccentSoft
                        ) {
                            val formatted = "${((sliderSpeed * 20).roundToInt() / 20f)}x"
                            Text(
                                text = formatted,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SkripzoNeuTokens.EmeraldDeep,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Slider(
                        value = sliderSpeed,
                        onValueChange = { sliderSpeed = it },
                        onValueChangeFinished = { onSpeedChange(sliderSpeed) },
                        valueRange = 0.75f..1.5f,
                        steps = 5,
                        colors = SliderDefaults.colors(
                            thumbColor = SkripzoNeuTokens.EmeraldActive,
                            activeTrackColor = SkripzoNeuTokens.EmeraldActive,
                            inactiveTrackColor = SkripzoNeuTokens.RecessedTrack
                        ),
                        modifier = Modifier.testTag("audio_tts_speed_slider")
                    )

                    HorizontalDivider(color = SkripzoNeuTokens.Divider)

                    NeuSwitchRow(
                        title = "Mute Audio (Global)",
                        subtitle = "Stop voice readback across Studio & Projects",
                        checked = prefs.ttsMuted,
                        onCheckedChange = onMutedChange,
                        testTag = "audio_mute_toggle"
                    )

                    HorizontalDivider(color = SkripzoNeuTokens.Divider)

                    NeuSwitchRow(
                        title = "Reduced Motion",
                        subtitle = "Minimize transitions & card animations",
                        checked = prefs.reducedMotion,
                        onCheckedChange = onReducedMotionChange,
                        testTag = "prefs_reduced_motion_toggle"
                    )
                }
            }
            com.example.ui.components.SkripzoBrandingMicroFooter(
                text = com.example.ui.components.SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "account_audio_micro_footer"
            )
        }
    }
}

@Composable
private fun NeuSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = SkripzoNeuTokens.InkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SkripzoNeuTokens.InkSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SkripzoNeuTokens.EmeraldActive,
                uncheckedThumbColor = SkripzoNeuTokens.InkMuted,
                uncheckedTrackColor = SkripzoNeuTokens.RecessedTrack
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountHelpSupportHubSheet(
    userEmail: String,
    cmsConfig: CmsConfig,
    supportConfig: SupportConfig,
    onSubmitTicket: (
        email: String,
        mobileNumber: String,
        problem: String,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit,
    onTicketSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by rememberSaveable { mutableStateOf(HelpHubTab.CONTACT) }

    var email by rememberSaveable(userEmail) { mutableStateOf(userEmail) }
    var mobile by rememberSaveable { mutableStateOf("") }
    var problem by rememberSaveable { mutableStateOf("") }
    var emailErr by remember { mutableStateOf<String?>(null) }
    var mobileErr by remember { mutableStateOf<String?>(null) }
    var problemErr by remember { mutableStateOf<String?>(null) }
    var submitErr by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    val supportEmail = supportConfig.supportEmail.ifBlank { "support@minesaf.in" }

    com.example.ui.components.SkripzoFloatingModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetHeaderRow(
                title = "Help & Support",
                subtitle = "$supportEmail • minesaf.in",
                onDismiss = onDismiss
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HelpHubTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.MintAccentSoft,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { activeTab = tab }
                            .testTag("help_hub_tab_${tab.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else SkripzoNeuTokens.InkPrimary
                            )
                        }
                    }
                }
            }

            if (activeTab == HelpHubTab.CONTACT) {
                SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 22f, darkOffsetYPx = 8f, darkAlpha = 0.36f) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Contact Support",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = SkripzoNeuTokens.InkPrimary
                        )
                        Text(
                            text = "Share your issue and our team will get back to you.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkripzoNeuTokens.InkSecondary
                        )

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; emailErr = null; submitErr = null },
                            label = { Text("Email") },
                            singleLine = true,
                            isError = emailErr != null,
                            supportingText = emailErr?.let { err -> { Text(err) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = RoundedCornerShape(14.dp),
                            colors = neuFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("account_support_email_input")
                        )
                        OutlinedTextField(
                            value = mobile,
                            onValueChange = {
                                val digits = it.filter(Char::isDigit).take(10)
                                mobile = digits
                                mobileErr = null
                                submitErr = null
                            },
                            label = { Text("Mobile Number (10 digits)") },
                            singleLine = true,
                            isError = mobileErr != null,
                            supportingText = mobileErr?.let { err -> { Text(err) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(14.dp),
                            colors = neuFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("account_support_mobile_input")
                        )
                        OutlinedTextField(
                            value = problem,
                            onValueChange = { problem = it; problemErr = null; submitErr = null },
                            label = { Text("Describe Your Problem") },
                            minLines = 3,
                            maxLines = 5,
                            isError = problemErr != null,
                            supportingText = problemErr?.let { err -> { Text(err) } },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            shape = RoundedCornerShape(14.dp),
                            colors = neuFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("account_support_problem_input")
                        )

                        if (submitErr != null) {
                            Text(
                                text = submitErr.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = SkripzoNeuTokens.Danger
                            )
                        }

                        SkripzoNeuButton(
                            onClick = {
                                if (submitting) return@SkripzoNeuButton
                                val cleanEmail = email.trim()
                                val cleanMobile = mobile.filter(Char::isDigit)
                                val cleanProblem = problem.trim()
                                val emailValid = runCatching {
                                    Patterns.EMAIL_ADDRESS?.matcher(cleanEmail)?.matches()
                                }.getOrNull() ?: Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$").matches(cleanEmail)
                                emailErr = if (!emailValid) "Enter a valid email address." else null
                                mobileErr = if (cleanMobile.length != 10) "Enter a valid 10-digit mobile number." else null
                                problemErr = if (cleanProblem.length < 6) "Please describe your problem." else null
                                if (emailErr != null || mobileErr != null || problemErr != null) return@SkripzoNeuButton

                                submitting = true
                                submitErr = null
                                onSubmitTicket(cleanEmail, cleanMobile, cleanProblem) { result ->
                                    submitting = false
                                    result.onSuccess {
                                        problem = ""
                                        onTicketSuccess()
                                    }.onFailure { err ->
                                        submitErr = err.localizedMessage ?: "Could not send request. Please try again."
                                    }
                                }
                            },
                            enabled = !submitting,
                            isAccent = true,
                            height = 50.dp,
                            modifier = Modifier.testTag("account_support_submit_btn")
                        ) {
                            if (submitting) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text(
                                    text = "Send Request",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }

                        TextButton(
                            onClick = {
                                runCatching {
                                    val mailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$supportEmail"))
                                    context.startActivity(mailIntent)
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Email $supportEmail directly",
                                color = SkripzoNeuTokens.EmeraldActive,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                val contentText = when (activeTab) {
                    HelpHubTab.PRIVACY -> cmsConfig.privacy
                    HelpHubTab.TERMS -> cmsConfig.terms
                    HelpHubTab.REFUND -> cmsConfig.refundPolicy.ifBlank {
                        "All SKRIPZO subscriptions are processed securely via Google Play Billing. Refunds and cancellations are managed directly through your Google Play account settings or by contacting support@minesaf.in."
                    }
                    HelpHubTab.ABOUT -> cmsConfig.aboutUs.ifBlank {
                        "SKRIPZO is a creator studio by minesaf.in helping creators write scripts, hooks, SEO packs, and Shorts with calm focus. Support: support@minesaf.in"
                    }
                    HelpHubTab.CONTACT -> ""
                }
                SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 22f, darkOffsetYPx = 8f, darkAlpha = 0.36f) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 360.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = when (activeTab) {
                                HelpHubTab.PRIVACY -> "Privacy Policy"
                                HelpHubTab.TERMS -> "Terms of Service"
                                HelpHubTab.REFUND -> "Refund Policy (INR & GST)"
                                HelpHubTab.ABOUT -> "About minesaf.in"
                                HelpHubTab.CONTACT -> "Contact"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = SkripzoNeuTokens.InkPrimary
                        )
                        Text(
                            text = contentText,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                            color = SkripzoNeuTokens.InkSecondary
                        )
                    }
                }
            }
            com.example.ui.components.SkripzoBrandingMicroFooter(
                text = com.example.ui.components.SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "account_help_micro_footer"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountNotificationsSheet(
    notifications: List<UserNotification>,
    onMarkRead: (UserNotification) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH) }

    com.example.ui.components.SkripzoFloatingModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetHeaderRow(
                title = "Notifications",
                subtitle = if (notifications.isEmpty()) "All caught up" else "${notifications.size} update(s)",
                onDismiss = onDismiss
            )

            if (notifications.isEmpty()) {
                SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 20f, darkOffsetYPx = 8f, darkAlpha = 0.34f) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SkripzoNeuTokens.MintAccentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = null,
                                tint = SkripzoNeuTokens.EmeraldActive
                            )
                        }
                        Text(
                            text = "No new notifications",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = SkripzoNeuTokens.InkPrimary
                        )
                        Text(
                            text = "Plan updates, tips, and support replies appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkripzoNeuTokens.InkSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(notifications, key = { it.id.ifBlank { "${it.title}_${it.createdAt}" } }) { item ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (item.read) SkripzoNeuTokens.RaisedPill else SkripzoNeuTokens.CardSurface,
                            border = BorderStroke(
                                1.dp,
                                if (item.read) SkripzoNeuTokens.Divider else SkripzoNeuTokens.EmeraldActive.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (!item.read) onMarkRead(item) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 5.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (item.read) SkripzoNeuTokens.Divider else SkripzoNeuTokens.EmeraldActive)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = item.title.ifBlank { "Studio Update" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (item.read) FontWeight.SemiBold else FontWeight.Bold,
                                        color = SkripzoNeuTokens.InkPrimary
                                    )
                                    Text(
                                        text = item.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SkripzoNeuTokens.InkSecondary
                                    )
                                    item.createdAt?.toDate()?.let { date ->
                                        Text(
                                            text = dateFmt.format(date),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SkripzoNeuTokens.InkMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            com.example.ui.components.SkripzoBrandingMicroFooter(
                text = com.example.ui.components.SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "account_notif_micro_footer"
            )
        }
    }
}

@Composable
internal fun AccountSignOutDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SkripzoNeuTokens.CardSurface,
        titleContentColor = SkripzoNeuTokens.InkPrimary,
        textContentColor = SkripzoNeuTokens.InkSecondary,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Sign Out?", fontWeight = FontWeight.Bold) },
        text = { Text("You can sign back in with your Google account anytime. Your cloud data stays safe.") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = SkripzoNeuTokens.EmeraldActive),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_sign_out_btn")
            ) {
                Text("Sign Out", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = SkripzoNeuTokens.InkSecondary)
            }
        }
    )
}

@Composable
internal fun AccountDeleteDialog(
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var step by remember { mutableStateOf(1) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SkripzoNeuTokens.CardSurface,
        titleContentColor = SkripzoNeuTokens.InkPrimary,
        textContentColor = SkripzoNeuTokens.InkSecondary,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Outlined.Warning,
                contentDescription = null,
                tint = SkripzoNeuTokens.Danger
            )
        },
        title = {
            Text(
                text = if (step == 1) "Delete Account?" else "Final Confirmation",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = if (step == 1) {
                    "This will remove your profile, saved scripts, and studio history from this account."
                } else {
                    "This action is permanent and cannot be undone. Are you sure you want to delete your SKRIPZO account?"
                }
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (step == 1) step = 2 else onConfirmDelete()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SkripzoNeuTokens.Danger),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_delete_account_btn")
            ) {
                Text(
                    text = if (step == 1) "Continue" else "Delete Permanently",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = SkripzoNeuTokens.InkSecondary)
            }
        }
    )
}

@Composable
private fun SheetHeaderRow(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                fontWeight = FontWeight.Bold,
                color = SkripzoNeuTokens.InkPrimary
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SkripzoNeuTokens.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Close",
                tint = SkripzoNeuTokens.InkSecondary
            )
        }
    }
}
