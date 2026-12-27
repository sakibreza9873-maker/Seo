package com.example.ui.notes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Exact Image 2 "Page Styles" bottom sheet: 28 illustrated styles + custom image picker & dimming overlay.
 */
@Composable
fun PageStylesPickerSheet(
    selectedStyleId: String,
    customImagePath: String,
    customImageDim: Float,
    customImageDarkInk: Boolean,
    onSelectStyle: (String) -> Unit,
    onApplyCustomImage: (savedPath: String, dim: Float, darkInk: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeCategory by remember { mutableStateOf(NotePageStyleCategory.ALL) }
    var pendingImagePath by remember { mutableStateOf<String?>(null) }
    var isProcessingImage by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null || isProcessingImage) return@rememberLauncherForActivityResult
        isProcessingImage = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                compressNoteBackgroundToWebp(context, uri)
            }
            isProcessingImage = false
            if (saved != null) {
                pendingImagePath = saved
            } else {
                onToast("Could not optimize selected image.")
            }
        }
    }

    val openGallery: () -> Unit = {
        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val filteredStyles = remember(activeCategory) {
        if (activeCategory == NotePageStyleCategory.ALL) NOTE_PAGE_STYLES
        else NOTE_PAGE_STYLES.filter { it.category == activeCategory }
    }

    if (pendingImagePath != null) {
        CustomImageFramingSheet(
            imagePath = pendingImagePath!!,
            initialDim = customImageDim,
            initialDarkInk = customImageDarkInk,
            onApply = { dim, darkInk ->
                onApplyCustomImage(pendingImagePath!!, dim, darkInk)
                pendingImagePath = null
                onDismiss()
            },
            onCancel = { pendingImagePath = null }
        )
        return
    }

    MintNoteBottomSheet(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
    ) {
        MintNoteSheetHeader(
            icon = { NotePaletteIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(22.dp)) },
            title = "Page Styles",
            subtitle = "28 illustrated styles + custom image",
            trailing = {
                Box(
                    modifier = Modifier
                        .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 10f, darkOffsetYPx = 3f, darkAlpha = 0.24f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                        .border(1.dp, SkripzoNeuTokens.ChipBorder, RoundedCornerShape(999.dp))
                        .clickable(role = Role.Button, onClick = openGallery)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("page_styles_custom_pill")
                ) {
                    Text(
                        text = "+ Custom",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkripzoNeuTokens.EmeraldActive,
                        maxLines = 1
                    )
                }
            },
            onClose = onDismiss,
            closeTag = "page_styles_close_btn"
        )

        Spacer(Modifier.height(12.dp))

        // Standalone Category Filter Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NotePageStyleCategory.entries.forEach { cat ->
                val selected = cat == activeCategory
                Box(
                    modifier = Modifier
                        .skripzoNeuShadow(
                            cornerRadius = 999.dp,
                            darkBlurPx = if (selected) 14f else 10f,
                            darkOffsetYPx = 3f,
                            darkAlpha = if (selected) 0.26f else 0.22f,
                            lightAlpha = if (selected) 0f else 0.90f
                        )
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) SkripzoNeuTokens.EmeraldActive else com.example.ui.components.SkripzoNeuTokens.CardSurface)
                        .border(1.dp, if (selected) SkripzoNeuTokens.EmeraldActive else Color.White, RoundedCornerShape(999.dp))
                        .clickable(role = Role.Tab) { activeCategory = cat }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = cat.label,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (selected) Color.White else SkripzoNeuTokens.InkPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 2-Column Thumbnail Grid starting with Upload Custom Image & Theme Default
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            contentPadding = PaddingValues(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeCategory == NotePageStyleCategory.ALL) {
                item(key = "upload_custom_image") {
                    UploadCustomImageCard(
                        hasCustomImage = customImagePath.isNotBlank() && selectedStyleId == "custom_image",
                        customImagePath = customImagePath,
                        onClick = openGallery
                    )
                }
            }
            items(filteredStyles, key = { it.id }) { style ->
                PageStyleThumbnailCard(
                    style = style,
                    isSelected = selectedStyleId == style.id,
                    onClick = {
                        onSelectStyle(style.id)
                        onDismiss()
                    }
                )
            }
        }
        com.example.ui.components.SkripzoModalFooterDivider()
    }
}

@Composable
private fun UploadCustomImageCard(
    hasCustomImage: Boolean,
    customImagePath: String,
    onClick: () -> Unit
) {
    val corner = 16.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(118.dp)
            .clip(RoundedCornerShape(corner))
            .background(Color(0xFFEAF7F2))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("page_style_upload_custom"),
        contentAlignment = Alignment.Center
    ) {
        if (hasCustomImage && customImagePath.isNotBlank()) {
            AsyncImage(
                model = File(customImagePath),
                contentDescription = "Custom background image",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            )
        }
        val emeraldColor = SkripzoNeuTokens.EmeraldActive
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                color = emeraldColor,
                cornerRadius = CornerRadius(corner.toPx()),
                style = Stroke(
                    width = 1.6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                )
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(10.dp)
        ) {
            NoteUploadImageIcon(
                color = if (hasCustomImage) Color.White else SkripzoNeuTokens.EmeraldActive,
                modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (hasCustomImage) "Change Custom Image" else "Upload Custom Image",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (hasCustomImage) Color.White else SkripzoNeuTokens.InkPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Gallery picker & dimming",
                fontSize = 10.5.sp,
                color = if (hasCustomImage) Color.White.copy(alpha = 0.85f) else SkripzoNeuTokens.InkSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PageStyleThumbnailCard(
    style: NotePageStyle,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(118.dp)
            .skripzoNeuShadow(cornerRadius = 16.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.24f)
            .clip(RoundedCornerShape(16.dp))
            .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
            .border(
                width = if (isSelected) 1.75.dp else 1.dp,
                color = if (isSelected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.Divider,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(8.dp)
            .testTag("page_style_card_${style.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .border(0.8.dp, if (style.isDark) Color.Transparent else SkripzoNeuTokens.Divider, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            NotePageStyleBackground(
                style = style,
                modifier = Modifier.fillMaxSize(),
                isThumbnail = true
            )
            if (style.id == "theme_default") {
                NoteDocLinesIcon(color = SkripzoNeuTokens.InkMuted, modifier = Modifier.size(22.dp))
            } else if (style.useMonospace) {
                Text(
                    text = style.name,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = style.inkColor,
                    maxLines = 1
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(SkripzoNeuTokens.MintAccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    NoteCheckIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(12.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = style.name,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = SkripzoNeuTokens.InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = style.subtitle,
            fontSize = 10.5.sp,
            color = SkripzoNeuTokens.InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CustomImageFramingSheet(
    imagePath: String,
    initialDim: Float,
    initialDarkInk: Boolean,
    onApply: (dim: Float, darkInk: Boolean) -> Unit,
    onCancel: () -> Unit
) {
    var dim by remember { mutableFloatStateOf(initialDim.coerceIn(0f, 0.80f)) }
    var darkInk by remember { mutableStateOf(initialDarkInk) }

    MintNoteThreePartSheet(
        onDismiss = onCancel,
        maxHeightFraction = 0.90f,
        header = {
            MintNoteSheetHeader(
                icon = { NoteUploadImageIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(20.dp)) },
                title = "Image Readability",
                subtitle = "Adjust dimming so text stays crisp",
                onClose = onCancel
            )
        },
        footer = {
            MintPrimaryEmeraldButton(
                text = "Apply Background",
                onClick = { onApply(dim, darkInk) }
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(18.dp))
        ) {
            AsyncImage(
                model = File(imagePath),
                contentDescription = "Preview custom background",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (darkInk) Color.White.copy(alpha = dim) else Color.Black.copy(alpha = dim))
            )
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Note Title...",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (darkInk) SkripzoNeuTokens.InkPrimary else Color.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "5 smartphone camera tips for crisp night shots. Lock your exposure and clean your lens.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = if (darkInk) SkripzoNeuTokens.InkPrimary else Color.White.copy(alpha = 0.92f)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Overlay Dimming", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.InkPrimary)
            Text("${(dim * 100f).roundToInt()}%", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.EmeraldActive)
        }
        Slider(
            value = dim,
            onValueChange = { dim = it },
            valueRange = 0f..0.80f,
            colors = SliderDefaults.colors(
                thumbColor = SkripzoNeuTokens.EmeraldActive,
                activeTrackColor = SkripzoNeuTokens.EmeraldActive
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(false to "Light Ink", true to "Dark Ink").forEach { (useDark, label) ->
                val active = darkInk == useDark
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) SkripzoNeuTokens.MintAccentSoft else com.example.ui.components.SkripzoNeuTokens.CardSurface)
                        .border(1.dp, if (active) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.ChipBorder, RoundedCornerShape(14.dp))
                        .clickable { darkInk = useDark },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (active) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkPrimary)
                }
            }
        }
    }
}

private fun compressNoteBackgroundToWebp(context: Context, uri: Uri, maxDimPx: Int = 1280): String? {
    return runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return@runCatching null

        var sampleSize = 1
        while ((origW / sampleSize) > maxDimPx * 2 || (origH / sampleSize) > maxDimPx * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@runCatching null

        val scaled = try {
            val maxSide = maxOf(decoded.width, decoded.height)
            if (maxSide > maxDimPx) {
                val scale = maxDimPx.toFloat() / maxSide.toFloat()
                val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
        } catch (t: Throwable) {
            decoded.recycle()
            throw t
        }

        val dir = File(context.filesDir, "note_backgrounds").apply { if (!exists()) mkdirs() }
        val out = File(dir, "bg_${System.currentTimeMillis()}.webp")
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        try {
            FileOutputStream(out).use { fos ->
                scaled.compress(format, 80, fos)
            }
        } finally {
            scaled.recycle()
        }
        out.takeIf { it.exists() && it.length() > 0L }?.absolutePath
    }.getOrNull()
}
