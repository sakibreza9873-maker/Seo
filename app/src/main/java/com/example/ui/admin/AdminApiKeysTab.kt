package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AiProviderAdminSecrets
import com.example.data.model.ApiProvidersConfig

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminApiKeysTab(
    apiProvidersConfig: ApiProvidersConfig,
    aiSecrets: AiProviderAdminSecrets,
    onSave: (
        config: ApiProvidersConfig,
        textApiKey: String,
        extractionApiKey: String,
        onValidationError: (String?) -> Unit
    ) -> Unit
) {
    var backendUrl by remember { mutableStateOf(apiProvidersConfig.backendBaseUrl) }
    var useServerText by remember { mutableStateOf(apiProvidersConfig.useServerTextApi) }
    var textProvider by remember { mutableStateOf(apiProvidersConfig.textProvider) }
    var textModel by remember { mutableStateOf(apiProvidersConfig.textModel) }
    var textApiKey by remember { mutableStateOf(aiSecrets.textApiKey) }
    var showTextKey by remember { mutableStateOf(false) }

    var useServerExtract by remember { mutableStateOf(apiProvidersConfig.useServerExtractionApi) }
    var pasteLinkLocked by remember { mutableStateOf(!apiProvidersConfig.pasteLinkEnabled) }
    var pasteLinkLockMsg by remember { mutableStateOf(apiProvidersConfig.pasteLinkLockMessage) }
    var extractProvider by remember { mutableStateOf(apiProvidersConfig.extractionProvider) }
    var extractEndpoint by remember { mutableStateOf(apiProvidersConfig.extractionEndpoint) }
    var extractApiKey by remember { mutableStateOf(aiSecrets.extractionApiKey) }
    var showExtractKey by remember { mutableStateOf(false) }

    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(apiProvidersConfig, aiSecrets) {
        backendUrl = apiProvidersConfig.backendBaseUrl
        useServerText = apiProvidersConfig.useServerTextApi
        textProvider = apiProvidersConfig.textProvider.ifBlank { "gemini" }
        textModel = apiProvidersConfig.textModel.ifBlank { "gemini-2.5-flash" }
        textApiKey = aiSecrets.textApiKey

        useServerExtract = apiProvidersConfig.useServerExtractionApi
        pasteLinkLocked = !apiProvidersConfig.pasteLinkEnabled
        pasteLinkLockMsg = apiProvidersConfig.pasteLinkLockMessage
        extractProvider = apiProvidersConfig.extractionProvider.ifBlank { "gemini" }
        extractEndpoint = apiProvidersConfig.extractionEndpoint
        extractApiKey = aiSecrets.extractionApiKey
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = "Server API Vault & Routing",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Core Title, Description, Hashtags & Keywords run 100% locally on-device. Optional backend keys save strictly to server-only admin_secrets.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = backendUrl,
                        onValueChange = { backendUrl = it },
                        label = { Text("Minesaf Backend Server HTTPS URL") },
                        placeholder = { Text("https://api.minesaf.in") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_api_backend_url")
                    )
                }
            }
        }

        // 1. Optional Auxiliary Translation Text Key
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "1. Optional Auxiliary Text Key",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Not needed for Studio SEO generation (MSR SEO/HOOK/Shorts/Verify run on-device).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = useServerText,
                            onCheckedChange = { useServerText = it },
                            modifier = Modifier.testTag("admin_toggle_server_text")
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("gemini" to "Gemini", "openai" to "OpenAI-Compatible").forEach { (id, label) ->
                            FilterChip(
                                selected = textProvider == id,
                                onClick = { textProvider = id },
                                label = { Text(label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = textApiKey,
                        onValueChange = { textApiKey = it },
                        label = { Text("Auxiliary Text API Key (Server Vault)") },
                        placeholder = { Text("Optional...") },
                        singleLine = true,
                        visualTransformation = if (showTextKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showTextKey = !showTextKey }) {
                                Icon(
                                    imageVector = if (showTextKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle Text API Key visibility"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_text_api_key_input")
                    )

                    OutlinedTextField(
                        value = textModel,
                        onValueChange = { textModel = it },
                        label = { Text("Default Text Model ID") },
                        placeholder = { Text("gemini-2.5-flash") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 2. Link & Video-to-Script Extraction API
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "2. Link & Video-to-Script Extraction API",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Extracts scripts from YouTube/Reels links or uploaded clips in memory.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = useServerExtract,
                            onCheckedChange = { useServerExtract = it },
                            modifier = Modifier.testTag("admin_toggle_server_extract")
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("gemini" to "Gemini Multimodal", "custom" to "Custom HTTPS API").forEach { (id, label) ->
                            FilterChip(
                                selected = extractProvider == id,
                                onClick = { extractProvider = id },
                                label = { Text(label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = extractApiKey,
                        onValueChange = { extractApiKey = it },
                        label = { Text("Extraction / Transcription API Key") },
                        placeholder = { Text("Optional dedicated key") },
                        singleLine = true,
                        visualTransformation = if (showExtractKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showExtractKey = !showExtractKey }) {
                                Icon(
                                    imageVector = if (showExtractKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle Extraction API Key visibility"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_extract_api_key_input")
                    )

                    OutlinedTextField(
                        value = extractEndpoint,
                        onValueChange = { extractEndpoint = it },
                        label = { Text("Custom Extraction HTTPS Endpoint (Optional)") },
                        placeholder = { Text("https://extractor.minesaf.in/v1/extract") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_extract_endpoint_input")
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (pasteLinkLocked) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (pasteLinkLocked) MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = if (pasteLinkLocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Lock \"Paste Link\" in User App",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = if (pasteLinkLocked) {
                                            "LOCKED — Users see a locked notice on Paste Link."
                                        } else {
                                            "ENABLED — Users can extract scripts from video links."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = pasteLinkLocked,
                                    onCheckedChange = { pasteLinkLocked = it },
                                    modifier = Modifier.testTag("admin_toggle_paste_link_lock")
                                )
                            }

                            if (pasteLinkLocked) {
                                OutlinedTextField(
                                    value = pasteLinkLockMsg,
                                    onValueChange = { pasteLinkLockMsg = it.take(240) },
                                    label = { Text("Locked Notice Message (Optional)") },
                                    singleLine = false,
                                    maxLines = 2,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_paste_link_lock_message_input")
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!validationError.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = validationError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = {
                    val config = ApiProvidersConfig(
                        backendBaseUrl = backendUrl.trim(),
                        useServerTextApi = useServerText,
                        textProvider = textProvider,
                        textModel = textModel.trim().ifBlank { "gemini-2.5-flash" },
                        useServerExtractionApi = useServerExtract,
                        extractionProvider = extractProvider,
                        extractionEndpoint = extractEndpoint.trim(),
                        pasteLinkEnabled = !pasteLinkLocked,
                        pasteLinkLockMessage = pasteLinkLockMsg.trim()
                    )
                    onSave(config, textApiKey, extractApiKey) { err ->
                        validationError = err
                    }
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("admin_save_api_keys_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Save API & Extraction Settings")
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
