package com.example.ui.studio

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.OnDeviceVideoTranscriber
import com.example.core.SkripzoTtsManager
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow

/**
 * Full-screen spacious script editor matching Reference Image 3 ("Full Script").
 * Opened via "View All →" from Content SEO Hub.
 */
@Composable
fun FullScriptEditorScreen(
    scriptText: String,
    languageLabel: String,
    onScriptChange: (String) -> Unit,
    onDone: () -> Unit,
    onToast: (String) -> Unit
) {
    SkripzoLightSystemBarsEffect()
    BackHandler(onBack = onDone)

    val context = LocalContext.current
    val activeKey by SkripzoTtsManager.activeUtteranceKey.collectAsStateWithLifecycle()
    val isSpeaking by SkripzoTtsManager.isSpeaking.collectAsStateWithLifecycle()
    val isThisSpeaking = isSpeaking && activeKey == "full_script_editor"

    DisposableEffect(Unit) {
        onDispose {
            if (SkripzoTtsManager.activeUtteranceKey.value == "full_script_editor") {
                SkripzoTtsManager.stop()
            }
        }
    }

    val charLabel = "${scriptText.length} / 120k"

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.14f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .imePadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header: circular Back button | centered bold "Full Script" | mint char counter pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .skripzoNeuShadow(cornerRadius = 20.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.42f)
                        .clip(CircleShape)
                        .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                        .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape)
                        .semantics { contentDescription = "Back to Content SEO Hub" }
                        .clickable(role = Role.Button, onClick = onDone)
                        .testTag("full_script_back_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = SkripzoNeuTokens.InkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "Full Script",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SkripzoNeuTokens.InkPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFEAF7F1),
                    border = BorderStroke(1.dp, SkripzoNeuTokens.MintRing)
                ) {
                    Text(
                        text = charLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // 2. Large spacious Soft Neumorphic Script Editor Card filling available height
            SkripzoNeuCard(
                cornerRadius = 22.dp,
                darkBlurPx = 28f,
                darkOffsetYPx = 9f,
                darkAlpha = 0.40f,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Script Editor",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SkripzoNeuTokens.InkPrimary
                        )
                        SeoEditPencilIcon(
                            color = SkripzoNeuTokens.EmeraldActive,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                            .border(1.dp, Color(0xFFD2E2DC), RoundedCornerShape(14.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        if (scriptText.isEmpty()) {
                            Text(
                                text = "Paste your full video script or start typing here...",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 15.5.sp,
                                    lineHeight = 24.sp
                                ),
                                color = SkripzoNeuTokens.InkMuted
                            )
                        }
                        BasicTextField(
                            value = scriptText,
                            onValueChange = { onScriptChange(it.take(OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS)) },
                            textStyle = TextStyle(
                                color = SkripzoNeuTokens.InkPrimary,
                                fontSize = 15.5.sp,
                                lineHeight = 24.sp
                            ),
                            cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 240.dp)
                                .testTag("full_script_editor_input")
                        )
                    }
                }
            }

            // 3. Compact raised white toolbar row: Sound | Copy | Paste | Clear
            SkripzoNeuCard(
                cornerRadius = 16.dp,
                darkBlurPx = 20f,
                darkOffsetYPx = 6f,
                darkAlpha = 0.34f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    FullScriptToolButton(
                        label = if (isThisSpeaking) "Mute" else "Sound",
                        highlighted = true,
                        testTag = "full_script_sound_btn",
                        onClick = {
                            if (scriptText.isBlank()) {
                                onToast("Write or paste a script first.")
                            } else {
                                SkripzoTtsManager.toggleSpeak(
                                    context = context,
                                    utteranceKey = "full_script_editor",
                                    text = scriptText,
                                    languageLabel = languageLabel.takeUnless { it == "Auto-Detect" } ?: "English",
                                    isPublicSeoField = false,
                                    selfVerified = true,
                                    onStatusMessage = onToast
                                )
                            }
                        },
                        icon = {
                            SeoSpeakerIcon(
                                color = SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )

                    ToolbarDivider()

                    FullScriptToolButton(
                        label = "Copy",
                        highlighted = true,
                        testTag = "full_script_copy_btn",
                        onClick = {
                            if (scriptText.isBlank()) {
                                onToast("Nothing to copy yet.")
                            } else {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("SKRIPZO Script", scriptText))
                                onToast("Script copied to clipboard.")
                            }
                        },
                        icon = {
                            SeoCopyIcon(
                                color = SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    )

                    ToolbarDivider()

                    FullScriptToolButton(
                        label = "Paste",
                        highlighted = true,
                        testTag = "full_script_paste_btn",
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val pasted = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (pasted.isNotBlank()) {
                                onScriptChange(pasted.take(OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS))
                                onToast("Pasted from clipboard.")
                            } else {
                                onToast("Clipboard is empty.")
                            }
                        },
                        icon = {
                            SeoClipboardIcon(
                                color = SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    )

                    ToolbarDivider()

                    FullScriptToolButton(
                        label = "Clear",
                        highlighted = false,
                        testTag = "full_script_clear_btn",
                        onClick = {
                            SkripzoTtsManager.stop()
                            onScriptChange("")
                            onToast("Script cleared.")
                        },
                        icon = {
                            SeoTrashIcon(
                                color = SkripzoNeuTokens.InkSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    )
                }
            }

            // 4. Full-width emerald CTA: "Done & Back"
            SkripzoNeuButton(
                onClick = onDone,
                isAccent = true,
                height = 52.dp,
                cornerRadius = 15.dp,
                modifier = Modifier.testTag("full_script_done_btn")
            ) {
                Text(
                    text = "Done & Back",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun FullScriptToolButton(
    label: String,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) Color(0xFFEAF7F1) else Color(0xFFF3F8F6),
        border = BorderStroke(
            1.dp,
            if (highlighted) SkripzoNeuTokens.MintRing else SkripzoNeuTokens.Divider
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            icon()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (highlighted) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ToolbarDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(20.dp)
            .background(SkripzoNeuTokens.Divider)
    )
}
