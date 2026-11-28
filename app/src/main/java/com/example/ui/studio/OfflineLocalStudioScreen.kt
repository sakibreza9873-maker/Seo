package com.example.ui.studio

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.LocalMetadataGenerator
import com.example.data.ai.SeoBundleResponse
import com.example.data.model.PlatformPreset
import com.example.data.model.defaultAiEngines
import kotlinx.coroutines.launch

/**
 * Fallback local Studio rendered only when an APK is compiled externally without
 * app/google-services.json (so FirebaseApp is not initialized). Prevents launch crashes
 * while keeping the on-device Minesaf SEO engine fully usable.
 */
@Composable
fun OfflineLocalStudioScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val engines = remember { defaultAiEngines() }

    var scriptText by rememberSaveable { mutableStateOf("") }
    var selectedPlatform by rememberSaveable { mutableStateOf(PlatformPreset.YOUTUBE_LONG) }
    var selectedEngineId by rememberSaveable { mutableStateOf("msr_seo") }
    var hashtagCount by rememberSaveable { mutableIntStateOf(10) }
    var output by remember { mutableStateOf<SeoBundleResponse?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun copyText(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        scope.launch { snackbarHostState.showSnackbar("$label copied to clipboard") }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_minesaf_logo_1795108928408),
                            contentDescription = "Minesaf AI Logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(4.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Minesaf AI Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "On-Device Local SEO Engine",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "Offline Mode Info",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Running in Offline Local Studio mode because Firebase config (google-services.json) was not included in this APK build. Local SEO generation works fully here; install the AI Studio APK or add GOOGLE_SERVICES_JSON to GitHub Secrets for Google Sign-In & live cloud sync.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                OutlinedTextField(
                    value = scriptText,
                    onValueChange = {
                        scriptText = it
                        errorText = null
                    },
                    label = { Text("Paste or write your video script") },
                    placeholder = { Text("Enter your topic, script, or key points...") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth().testTag("offline_script_input")
                )

                Text(
                    text = "MSR AI Model",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    engines.forEach { engine ->
                        FilterChip(
                            selected = selectedEngineId == engine.id,
                            onClick = { selectedEngineId = engine.id },
                            label = { Text(engine.displayName) },
                            modifier = Modifier.testTag("offline_engine_${engine.id}")
                        )
                    }
                }

                Text(
                    text = "Platform",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlatformPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedPlatform == preset,
                            onClick = { selectedPlatform = preset },
                            label = { Text(preset.label) }
                        )
                    }
                }

                Text(
                    text = "Hashtag Count",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 20, 25).forEach { count ->
                        FilterChip(
                            selected = hashtagCount == count,
                            onClick = { hashtagCount = count },
                            label = { Text("$count") }
                        )
                    }
                }

                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        val activeEngine = engines.firstOrNull { it.id == selectedEngineId } ?: engines.first()
                        val res = LocalMetadataGenerator.generateSeoAssets(
                            script = scriptText,
                            platform = selectedPlatform,
                            inputLanguage = "Auto-Detect",
                            outputLanguage = "English",
                            engine = activeEngine,
                            includeTitle = true,
                            includeDescription = true,
                            includeHashtags = true,
                            hashtagCount = hashtagCount,
                            includeKeywords = true
                        )
                        res.onSuccess {
                            output = it
                            errorText = null
                        }.onFailure {
                            errorText = it.localizedMessage ?: "Please enter a longer script."
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("offline_generate_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Generate SEO Pack")
                }

                output?.let { bundle ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    OfflineResultCard(
                        title = "Titles (${bundle.titles.size})",
                        content = bundle.titles.mapIndexed { idx, t -> "${idx + 1}. $t" }.joinToString("\n"),
                        onCopy = { copyText("Titles", bundle.titles.joinToString("\n")) }
                    )
                    OfflineResultCard(
                        title = "Description",
                        content = bundle.description,
                        onCopy = { copyText("Description", bundle.description) }
                    )
                    OfflineResultCard(
                        title = "Hashtags (${bundle.hashtags.size})",
                        content = bundle.hashtags.joinToString(" "),
                        onCopy = { copyText("Hashtags", bundle.hashtags.joinToString(" ")) }
                    )
                    OfflineResultCard(
                        title = "Keywords (${bundle.keywords.size})",
                        content = bundle.keywords.joinToString(", "),
                        onCopy = { copyText("Keywords", bundle.keywords.joinToString(", ")) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineResultCard(
    title: String,
    content: String,
    onCopy: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = onCopy) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $title")
                }
            }
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
