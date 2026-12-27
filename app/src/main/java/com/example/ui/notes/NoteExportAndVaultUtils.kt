package com.example.ui.notes

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.ui.components.ConfigureSkripzoDialogWindow
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.rememberSkripzoSheetBottomClearance
import com.example.ui.components.rememberSkripzoSheetTopClearance
import com.example.ui.components.skripzoNeuShadow
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun safeBaseFileName(title: String): String =
    title.trim()
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(36)
        .ifBlank { "skripzo_note" }

fun exportNoteAsPlainText(context: Context, title: String, body: String, onError: (String) -> Unit) {
    runCatching {
        val text = buildString {
            if (title.isNotBlank()) {
                appendLine(title.trim())
                appendLine("=".repeat(minOf(42, title.trim().length)))
                appendLine()
            }
            append(body)
        }
        val file = File(context.cacheDir, "${safeBaseFileName(title)}.txt")
        file.writeText(text, Charsets.UTF_8)
        shareFile(context, file, "text/plain", "Export Plain Text (.txt)")
    }.onFailure { onError("Unable to export .txt file.") }
}

fun exportNoteAsMarkdown(context: Context, title: String, body: String, onError: (String) -> Unit) {
    runCatching {
        val md = buildString {
            if (title.isNotBlank()) {
                appendLine("# ${title.trim()}")
                appendLine()
            }
            val lines = body.lines().joinToString("\n") { line ->
                val t = line.trimStart()
                when {
                    t.startsWith("☐ ") -> "- [ ] ${t.removePrefix("☐ ")}"
                    t.startsWith("☑ ") -> "- [x] ${t.removePrefix("☑ ")}"
                    t.startsWith("• ") -> "- ${t.removePrefix("• ")}"
                    else -> line
                }
            }
            append(lines)
            appendLine()
            appendLine()
            appendLine("---")
            appendLine("_Created with SKRIPZO • minesaf.in_")
        }
        val file = File(context.cacheDir, "${safeBaseFileName(title)}.md")
        file.writeText(md, Charsets.UTF_8)
        shareFile(context, file, "text/markdown", "Export Markdown (.md)")
    }.onFailure { onError("Unable to export .md file.") }
}

fun exportNoteAsPdf(context: Context, title: String, body: String, onError: (String) -> Unit) {
    runCatching {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 48
        val contentWidth = pageWidth - margin * 2
        val pdf = PdfDocument()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#0F241D")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#0F9D6E")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#1D332B")
            textSize = 12.5f
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#6B8078")
            textSize = 9f
        }

        val fullBody = body.ifBlank { "(Empty note)" }
        val paragraphs = fullBody.split("\n")
        val headerText = title.ifBlank { "SKRIPZO Script Note" }
        val stamp = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault()).format(Date())

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin.toFloat()

        val titleLayout = StaticLayout.Builder.obtain(headerText, 0, headerText.length, titlePaint, contentWidth).build()
        canvas.save()
        canvas.translate(margin.toFloat(), y)
        titleLayout.draw(canvas)
        canvas.restore()
        y += titleLayout.height + 6f

        canvas.drawText("SKRIPZO Script Note • $stamp", margin.toFloat(), y + 10f, metaPaint)
        y += 28f

        val rulePaint = Paint().apply {
            color = android.graphics.Color.parseColor("#D9EBE4")
            strokeWidth = 1.5f
        }
        canvas.drawLine(margin.toFloat(), y, (pageWidth - margin).toFloat(), y, rulePaint)
        y += 18f

        for (para in paragraphs) {
            val lineText = para.ifEmpty { " " }
            val layout = StaticLayout.Builder.obtain(lineText, 0, lineText.length, bodyPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.15f)
                .build()
            if (y + layout.height > pageHeight - margin - 26f) {
                canvas.drawText("SKRIPZO • minesaf.in  •  Page $pageNum", margin.toFloat(), (pageHeight - 24).toFloat(), footerPaint)
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin.toFloat()
            }
            canvas.save()
            canvas.translate(margin.toFloat(), y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 4f
        }

        canvas.drawText("SKRIPZO • minesaf.in  •  Page $pageNum", margin.toFloat(), (pageHeight - 24).toFloat(), footerPaint)
        pdf.finishPage(page)

        val file = File(context.cacheDir, "${safeBaseFileName(title)}.pdf")
        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()
        shareFile(context, file, "application/pdf", "Export PDF")
    }.onFailure { onError("Unable to export PDF file.") }
}

fun generateAndShareNoteCard(
    context: Context,
    title: String,
    body: String,
    style: NotePageStyle,
    onError: (String) -> Unit
) {
    runCatching {
        val width = 1080
        val height = 1350
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                style.paperBgTop.toArgb(),
                style.paperBgBottom.toArgb(),
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Inner card frame
        val cardRect = RectF(64f, 88f, width - 64f, height - 120f)
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (style.isDark) android.graphics.Color.argb(40, 255, 255, 255) else android.graphics.Color.WHITE
        }
        c.drawRoundRect(cardRect, 48f, 48f, cardFill)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.accentColor.toArgb()
            alpha = 110
            strokeWidth = 4f
            this.style = Paint.Style.STROKE
        }
        c.drawRoundRect(cardRect, 48f, 48f, borderPaint)

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.accentColor.toArgb()
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText("SKRIPZO  •  SCRIPT NOTE", 124f, 184f, brandPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.inkColor.toArgb()
            textSize = 62f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleText = title.ifBlank { "Creator Script" }.take(80)
        val titleLayout = StaticLayout.Builder.obtain(titleText, 0, titleText.length, titlePaint, width - 248).build()
        c.save()
        c.translate(124f, 240f)
        titleLayout.draw(c)
        c.restore()

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.inkColor.toArgb()
            textSize = 40f
            typeface = if (style.useMonospace) Typeface.MONOSPACE else Typeface.DEFAULT
        }
        val bodyText = body.ifBlank { "Captured in SKRIPZO Studio" }.take(650)
        val bodyLayout = StaticLayout.Builder.obtain(bodyText, 0, bodyText.length, bodyPaint, width - 248)
            .setLineSpacing(12f, 1.25f)
            .build()
        c.save()
        c.translate(124f, (280f + titleLayout.height).coerceAtLeast(360f))
        bodyLayout.draw(c)
        c.restore()

        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.mutedInkColor.toArgb()
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText("A minesaf.in Studio  •  minesaf.in", 124f, height - 56f, footerPaint)

        val file = File(context.cacheDir, "${safeBaseFileName(title)}_card.png")
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
        bmp.recycle()
        shareFile(context, file, "image/png", "Share Note Card")
    }.onFailure { onError("Unable to generate Note Card image.") }
}

private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}

fun buildLiveNoteHtml(title: String, body: String, style: NotePageStyle): String {
    fun esc(s: String) = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
    val bgHex = "#%06X".format(0xFFFFFF and style.paperBgTop.toArgb())
    val inkHex = "#%06X".format(0xFFFFFF and style.inkColor.toArgb())
    val accentHex = "#%06X".format(0xFFFFFF and style.accentColor.toArgb())
    val fontCss = if (style.useMonospace) "monospace" else "-apple-system, Roboto, sans-serif"
    val bodyHtml = body.lines().joinToString("\n") { line ->
        val t = line.trim()
        when {
            t.startsWith("# ") -> "<h2>${esc(t.removePrefix("# "))}</h2>"
            t.startsWith("• ") -> "<div class='li'>• ${esc(t.removePrefix("• "))}</div>"
            t.startsWith("☐ ") -> "<div class='li'>☐ ${esc(t.removePrefix("☐ "))}</div>"
            t.startsWith("☑ ") -> "<div class='li'>☑ ${esc(t.removePrefix("☑ "))}</div>"
            t.isBlank() -> "<br/>"
            else -> "<p>${esc(line)}</p>"
        }
    }
    return """
        <!DOCTYPE html>
        <html><head><meta name="viewport" content="width=device-width,initial-scale=1"/>
        <style>
          body { background:$bgHex; color:$inkHex; font-family:$fontCss; padding:20px; margin:0; line-height:1.6; }
          h1 { font-size:22px; margin:0 0 10px 0; }
          h2 { font-size:17px; margin:14px 0 6px 0; color:$accentHex; }
          p { margin:0 0 10px 0; font-size:15px; }
          .li { margin:4px 0; font-size:15px; }
          .meta { font-size:11px; font-weight:700; color:$accentHex; margin-bottom:14px; letter-spacing:0.5px; }
        </style></head>
        <body>
          <div class="meta">SKRIPZO • LIVE HTML PREVIEW</div>
          <h1>${esc(title.ifBlank { "Untitled Note" })}</h1>
          $bodyHtml
        </body></html>
    """.trimIndent()
}

// ============================================================================
// SUPPORTING MINT BREEZE SHEETS (HTML Preview, Version History, Reminder, Vault PIN)
// ============================================================================

@Composable
fun LiveHtmlPreviewSheet(
    title: String,
    body: String,
    style: NotePageStyle,
    onDismiss: () -> Unit
) {
    val html = remember(title, body, style.id) { buildLiveNoteHtml(title, body, style) }
    MintNoteBottomSheet(onDismiss = onDismiss) {
        MintNoteSheetHeader(
            icon = { NoteGlobeIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(20.dp)) },
            title = "Live HTML Preview",
            subtitle = "Read-only formatted output",
            onClose = onDismiss
        )
        Spacer(Modifier.height(12.dp))
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = false
                    settings.allowFileAccess = false
                    loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                }
            },
            update = { wv ->
                wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 440.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(18.dp))
        )
    }
}

@Composable
fun VersionHistorySheet(
    versions: List<NoteVersionSnapshot>,
    onRestore: (NoteVersionSnapshot) -> Unit,
    onDismiss: () -> Unit
) {
    MintNoteBottomSheet(onDismiss = onDismiss) {
        MintNoteSheetHeader(
            icon = { NoteHistoryIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(20.dp)) },
            title = "Version History",
            subtitle = "${versions.size} saved snapshot${if (versions.size == 1) "" else "s"}",
            onClose = onDismiss
        )
        Spacer(Modifier.height(12.dp))
        if (versions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFFF3FAF7))
                    .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(18.dp))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No snapshots saved yet. Edits are automatically snapshotted as you write.",
                    fontSize = 13.sp,
                    color = SkripzoNeuTokens.InkSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(versions, key = { it.id }) { snap ->
                    val label = SimpleDateFormat("dd MMM • HH:mm", Locale.getDefault()).format(Date(snap.savedAtMillis))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                            .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = snap.title.ifBlank { "Untitled Snapshot" },
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkripzoNeuTokens.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$label • ${snap.wordCount} words",
                                fontSize = 11.5.sp,
                                color = SkripzoNeuTokens.InkSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(SkripzoNeuTokens.MintAccentSoft)
                                .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                                .clickable(role = Role.Button) { onRestore(snap) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text("Restore", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.EmeraldActive)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoteReminderSheet(
    currentReminderAt: Long,
    onSetReminder: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    MintNoteBottomSheet(onDismiss = onDismiss) {
        MintNoteSheetHeader(
            icon = { NoteClockIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(20.dp)) },
            title = "Reminder / Due Date",
            subtitle = if (currentReminderAt > 0L) {
                "Set: ${SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(currentReminderAt))}"
            } else {
                "Pick when to revisit this script"
            },
            onClose = onDismiss
        )
        Spacer(Modifier.height(14.dp))
        val presets = remember {
            val cal = Calendar.getInstance()
            val in1h = cal.timeInMillis + 3_600_000L
            val tomorrow = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }.timeInMillis
            val weekend = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 3)
                set(Calendar.HOUR_OF_DAY, 10); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }.timeInMillis
            listOf("In 1 Hour" to in1h, "Tomorrow 9:00 AM" to tomorrow, "In 3 Days (10 AM)" to weekend)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { (label, ts) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                        .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(15.dp))
                        .clickable { onSetReminder(ts) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SkripzoNeuTokens.InkPrimary)
                    Text(
                        SimpleDateFormat("dd MMM • HH:mm", Locale.getDefault()).format(Date(ts)),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkripzoNeuTokens.EmeraldActive
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(SkripzoNeuTokens.MintAccentSoft)
                    .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(15.dp))
                    .clickable {
                        val now = Calendar.getInstance()
                        DatePickerDialog(context, { _, y, m, d ->
                            TimePickerDialog(context, { _, h, min ->
                                val picked = Calendar.getInstance().apply {
                                    set(y, m, d, h, min, 0)
                                }.timeInMillis
                                onSetReminder(picked)
                            }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), false).show()
                        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).show()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text("Pick Custom Date & Time", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.EmeraldActive)
            }
            if (currentReminderAt > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SkripzoNeuTokens.DangerSoft)
                        .clickable { onSetReminder(0L) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Clear Reminder", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.Danger)
                }
            }
        }
    }
}

@Composable
fun VaultPinSheet(
    isSetupMode: Boolean,
    onSubmitPin: (String) -> Boolean,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }

    MintNoteBottomSheet(onDismiss = onDismiss) {
        MintNoteSheetHeader(
            icon = { NoteLockIcon(SkripzoNeuTokens.EmeraldActive, Modifier.size(20.dp)) },
            title = if (isSetupMode) "Create Vault PIN" else "Unlock Private Vault",
            subtitle = if (isSetupMode) "Set a 4-digit PIN for private scripts" else "Enter your 4-digit Vault PIN",
            onClose = onDismiss
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(4) { idx ->
                val filled = idx < pin.length
                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (filled) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.RecessedTrack)
                        .border(1.dp, if (filled) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.ChipBorder, CircleShape)
                )
            }
        }
        if (errorMsg.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = errorMsg,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = SkripzoNeuTokens.Danger,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(16.dp))
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("Clear", "0", "⌫"))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { key ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .skripzoNeuShadow(cornerRadius = 15.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.25f)
                                .clip(RoundedCornerShape(15.dp))
                                .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                                .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(15.dp))
                                .clickable {
                                    errorMsg = ""
                                    when (key) {
                                        "Clear" -> pin = ""
                                        "⌫" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                        else -> if (pin.length < 4) {
                                            pin += key
                                            if (pin.length == 4) {
                                                if (onSubmitPin(pin)) {
                                                    onSuccess()
                                                } else {
                                                    errorMsg = "Incorrect PIN. Try again."
                                                    pin = ""
                                                }
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = key,
                                fontSize = if (key == "Clear") 13.sp else 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (key == "Clear") SkripzoNeuTokens.InkSecondary else SkripzoNeuTokens.InkPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SHARED MINT BREEZE BOTTOM SHEET SHELL & HEADER FOR NOTES + TELEPROMPTER
// ============================================================================

@Composable
fun MintNoteBottomSheet(
    onDismiss: () -> Unit,
    maxHeightFraction: Float = 0.88f,
    showBrandingFooter: Boolean = true,
    footerText: String = com.example.ui.components.SKRIPZO_FOOTER_BRANDING,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = com.example.ui.theme.LocalMinesafDarkTheme.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ConfigureSkripzoDialogWindow(lightNavIcons = !isDark)
        BackHandler(onBack = onDismiss)
        val sheetInsets = com.example.ui.components.rememberSkripzoSheetInsetState(
            extraGesturePadding = 12.dp,
            extraThreeButtonPadding = 12.dp,
            extraImePadding = 12.dp,
            fallbackMinClearance = 16.dp
        )
        val safeTop = rememberSkripzoSheetTopClearance()
        val floatingBottomMargin = sheetInsets.safeBottomDp.coerceAtLeast(16.dp)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(onClick = onDismiss)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
            contentAlignment = Alignment.BottomCenter
        ) {
            val availHeight = (maxHeight - safeTop - floatingBottomMargin).coerceAtLeast(240.dp)
            val sheetMaxHeight = (availHeight * maxHeightFraction.coerceIn(0.45f, 0.94f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = safeTop, bottom = floatingBottomMargin),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 580.dp)
                        .heightIn(max = sheetMaxHeight)
                        .skripzoNeuShadow(
                            cornerRadius = 28.dp,
                            darkBlurPx = 32f,
                            darkOffsetXPx = 0f,
                            darkOffsetYPx = 12f,
                            darkAlpha = if (isDark) 0.42f else 0.24f,
                            lightAlpha = 0f
                        )
                        .clip(RoundedCornerShape(28.dp))
                        .background(SkripzoNeuTokens.CardSurface)
                        .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(28.dp))
                        .clickable(enabled = false) {}
                        .padding(
                            start = 18.dp,
                            end = 18.dp,
                            top = 12.dp,
                            bottom = if (showBrandingFooter) 0.dp else 16.dp
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(42.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(SkripzoNeuTokens.Divider)
                    )
                    Spacer(Modifier.height(12.dp))
                    content()
                    if (showBrandingFooter) {
                        com.example.ui.components.SkripzoBrandingMicroFooter(
                            text = footerText,
                            topSpacing = 16.dp,
                            bottomPadding = 16.dp,
                            tag = "mint_sheet_micro_footer"
                        )
                    }
                }
            }
        }
    }
}

/**
 * Locked 3-part Mint Breeze bottom sheet:
 * 1) Fixed Top Header (drag handle + icon/title + close X)
 * 2) Scrollable Middle Body (weight(1f, fill = false))
 * 3) Pinned Bottom Footer + Branding Micro-Footer sitting cleanly above Gesture Pill / 3-Button Nav / Soft Keyboard
 */
@Composable
fun MintNoteThreePartSheet(
    onDismiss: () -> Unit,
    maxHeightFraction: Float = 0.92f,
    showBrandingFooter: Boolean = true,
    footerText: String = com.example.ui.components.SKRIPZO_FOOTER_BRANDING,
    header: @Composable () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit
) {
    MintNoteBottomSheet(
        onDismiss = onDismiss,
        maxHeightFraction = maxHeightFraction,
        showBrandingFooter = showBrandingFooter,
        footerText = footerText
    ) {
        header()
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            content = body
        )
        if (footer != null) {
            Spacer(Modifier.height(10.dp))
            com.example.ui.components.SkripzoModalFooterDivider()
            Spacer(Modifier.height(10.dp))
            footer()
        }
    }
}

@Composable
fun MintNoteSheetHeader(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClose: () -> Unit,
    closeTag: String = "mint_sheet_close_btn"
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .skripzoNeuShadow(cornerRadius = 14.dp, darkBlurPx = 14f, darkOffsetYPx = 4f, darkAlpha = 0.25f)
                .clip(RoundedCornerShape(14.dp))
                .background(SkripzoNeuTokens.MintAccentSoft)
                .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = SkripzoNeuTokens.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = SkripzoNeuTokens.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            trailing()
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(38.dp)
                .skripzoNeuShadow(cornerRadius = 999.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.26f)
                .clip(CircleShape)
                .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape)
                .clickable(role = Role.Button, onClick = onClose)
                .testTag(closeTag),
            contentAlignment = Alignment.Center
        ) {
            NoteCloseIcon(SkripzoNeuTokens.InkPrimary, Modifier.size(16.dp))
        }
    }
}

@Composable
fun MintPrimaryEmeraldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .skripzoNeuShadow(
                cornerRadius = 16.dp,
                darkBlurPx = if (enabled) 20f else 0f,
                darkOffsetXPx = 0f,
                darkOffsetYPx = if (enabled) 7f else 0f,
                darkAlpha = if (enabled) 0.28f else 0f,
                lightAlpha = 0f
            )
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (enabled) Brush.horizontalGradient(listOf(SkripzoNeuTokens.EmeraldActive, Color(0xFF10B981)))
                else Brush.horizontalGradient(listOf(SkripzoNeuTokens.RecessedTrack, SkripzoNeuTokens.RecessedTrack))
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color.White else SkripzoNeuTokens.InkMuted,
            maxLines = 1
        )
    }
}
