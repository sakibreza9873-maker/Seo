package com.example.ui.notes

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.math.sin

enum class NotePageStyleCategory(val label: String) {
    ALL("All (28)"),
    CREATOR("Creator"),
    MINIMAL("Minimal"),
    EDITORIAL("Editorial"),
    DARK_STUDIO("Dark Studio")
}

enum class NotePagePattern {
    SOLID,
    LINED,
    GRID,
    DOTTED,
    NEON_LENS,
    CINEMA_SLATE,
    OBSIDIAN_GOLD,
    PARCHMENT,
    TYPEWRITER,
    GRADIENT_SOFT,
    WAVE_STUDIO,
    BLUEPRINT,
    SUNSET_GLOW,
    MARBLE,
    STORYBOARD,
    DARK_GRID
}

data class NotePageStyle(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: NotePageStyleCategory,
    val isDark: Boolean,
    val paperBgTop: Color,
    val paperBgBottom: Color,
    val inkColor: Color,
    val mutedInkColor: Color,
    val accentColor: Color,
    val pattern: NotePagePattern,
    val useMonospace: Boolean = false
)

val NOTE_PAGE_STYLES: List<NotePageStyle> = listOf(
    // --- MINIMAL (7) ---
    NotePageStyle("theme_default", "Theme Default", "Active app canvas", NotePageStyleCategory.MINIMAL, false, Color(0xFFFFFFFF), Color(0xFFF6FBF9), Color(0xFF0F241D), Color(0xFF5D766D), Color(0xFF0F9D6E), NotePagePattern.SOLID),
    NotePageStyle("mint_journal", "Mint Journal", "Lined notebook rules", NotePageStyleCategory.MINIMAL, false, Color(0xFFF7FCFA), Color(0xFFEDF7F3), Color(0xFF0F241D), Color(0xFF527066), Color(0xFF0F9D6E), NotePagePattern.LINED),
    NotePageStyle("soft_grid", "Soft Grid", "Crisp drafting squares", NotePageStyleCategory.MINIMAL, false, Color(0xFFF9FCFB), Color(0xFFEFF6F3), Color(0xFF102820), Color(0xFF567067), Color(0xFF10B981), NotePagePattern.GRID),
    NotePageStyle("dot_matrix", "Dot Matrix", "Bullet planner grid", NotePageStyleCategory.MINIMAL, false, Color(0xFFFFFFFF), Color(0xFFF3F8F6), Color(0xFF112620), Color(0xFF607870), Color(0xFF0F9D6E), NotePagePattern.DOTTED),
    NotePageStyle("pure_ivory", "Pure Ivory", "Warm clean stationery", NotePageStyleCategory.MINIMAL, false, Color(0xFFFFFDF8), Color(0xFFF8F4EA), Color(0xFF231F1A), Color(0xFF706558), Color(0xFF0F9D6E), NotePagePattern.SOLID),
    NotePageStyle("arctic_frost", "Arctic Frost", "Cool crisp paper tint", NotePageStyleCategory.MINIMAL, false, Color(0xFFF7FBFE), Color(0xFFEAF3FA), Color(0xFF102130), Color(0xFF516B80), Color(0xFF0EA5E9), NotePagePattern.GRADIENT_SOFT),
    NotePageStyle("sage_linen", "Sage Linen", "Soft woven botanical", NotePageStyleCategory.MINIMAL, false, Color(0xFFF2F7F4), Color(0xFFE6EFEA), Color(0xFF162A22), Color(0xFF51695F), Color(0xFF0F9D6E), NotePagePattern.LINED),

    // --- CREATOR (7) ---
    NotePageStyle("neon_reel", "Neon Reel Studio", "Cyan neon studio glow", NotePageStyleCategory.CREATOR, true, Color(0xFF0B141C), Color(0xFF10202C), Color(0xFFF2FAFF), Color(0xFF8FB0C2), Color(0xFF22D3EE), NotePagePattern.NEON_LENS),
    NotePageStyle("directors_cut", "Director's Cut", "Cinema slate framing", NotePageStyleCategory.CREATOR, true, Color(0xFF3E3120), Color(0xFF1F1A14), Color(0xFFFFF8EC), Color(0xFFD1BFA0), Color(0xFFF59E0B), NotePagePattern.CINEMA_SLATE),
    NotePageStyle("podcast_wave", "Podcast Wave", "Acoustic mint ripples", NotePageStyleCategory.CREATOR, false, Color(0xFFEFFAF5), Color(0xFFE0F4EC), Color(0xFF0E2920), Color(0xFF477264), Color(0xFF0F9D6E), NotePagePattern.WAVE_STUDIO),
    NotePageStyle("storyboard", "Storyboard", "Creator shot frames", NotePageStyleCategory.CREATOR, false, Color(0xFFFAFDFC), Color(0xFFEBF5F1), Color(0xFF0F241D), Color(0xFF536F65), Color(0xFF0F9D6E), NotePagePattern.STORYBOARD),
    NotePageStyle("glow_horizon", "Glow Horizon", "Golden hour gradient", NotePageStyleCategory.CREATOR, false, Color(0xFFFFF7ED), Color(0xFFFDE8D4), Color(0xFF3B1F0B), Color(0xFF8A5936), Color(0xFFEA580C), NotePagePattern.SUNSET_GLOW),
    NotePageStyle("blueprint", "Blueprint Studio", "Technical layout grid", NotePageStyleCategory.CREATOR, true, Color(0xFF0F3557), Color(0xFF0B253E), Color(0xFFF0F9FF), Color(0xFF9AC5E6), Color(0xFF38BDF8), NotePagePattern.BLUEPRINT),
    NotePageStyle("aurora_desk", "Aurora Desk", "Mint & teal soft wash", NotePageStyleCategory.CREATOR, false, Color(0xFFECFCF6), Color(0xFFE0F2FE), Color(0xFF0F2A24), Color(0xFF456D69), Color(0xFF0D9488), NotePagePattern.GRADIENT_SOFT),

    // --- EDITORIAL (7) ---
    NotePageStyle("retro_script", "Retro Script", "Vintage warm parchment", NotePageStyleCategory.EDITORIAL, false, Color(0xFFF6EBD5), Color(0xFFECDBBC), Color(0xFF342416), Color(0xFF7A5D41), Color(0xFFB45309), NotePagePattern.PARCHMENT),
    NotePageStyle("typewriter", "Typewriter Classic", "Mechanical monospace", NotePageStyleCategory.EDITORIAL, false, Color(0xFFF3EFE6), Color(0xFFE7E0D3), Color(0xFF23201C), Color(0xFF6B6256), Color(0xFF3F3A32), NotePagePattern.TYPEWRITER, useMonospace = true),
    NotePageStyle("warm_sand", "Warm Sand", "Desert matte grain", NotePageStyleCategory.EDITORIAL, false, Color(0xFFF7F0E6), Color(0xFFEEE2D1), Color(0xFF2E2218), Color(0xFF74604E), Color(0xFFC2410C), NotePagePattern.PARCHMENT),
    NotePageStyle("legal_pad", "Legal Pad", "Classic yellow ruled", NotePageStyleCategory.EDITORIAL, false, Color(0xFFFFFAD1), Color(0xFFFFF2A8), Color(0xFF2A260D), Color(0xFF6E652B), Color(0xFFCA8A04), NotePagePattern.LINED),
    NotePageStyle("newsprint", "Newsprint", "Crisp editorial serif", NotePageStyleCategory.EDITORIAL, false, Color(0xFFF4F3EF), Color(0xFFE8E6DF), Color(0xFF1D1D1B), Color(0xFF62615B), Color(0xFF374151), NotePagePattern.DOTTED),
    NotePageStyle("coffee_house", "Coffee House", "Roasted mocha cream", NotePageStyleCategory.EDITORIAL, false, Color(0xFFF2E8DC), Color(0xFFE6D5C3), Color(0xFF2B1C13), Color(0xFF715543), Color(0xFF92400E), NotePagePattern.PARCHMENT),
    NotePageStyle("marble_desk", "Marble Desk", "Calacatta soft veins", NotePageStyleCategory.EDITORIAL, false, Color(0xFFFBFDFC), Color(0xFFECEFED), Color(0xFF162420), Color(0xFF5D6F6A), Color(0xFF0F9D6E), NotePagePattern.MARBLE),

    // --- DARK STUDIO (7) ---
    NotePageStyle("obsidian_gold", "Obsidian Gold", "Dark gold luxury canvas", NotePageStyleCategory.DARK_STUDIO, true, Color(0xFF17191A), Color(0xFF0D0F10), Color(0xFFFDF8EA), Color(0xFFBBA97E), Color(0xFFD9B25F), NotePagePattern.OBSIDIAN_GOLD),
    NotePageStyle("midnight_carbon", "Midnight Carbon", "Low-glare matte dark", NotePageStyleCategory.DARK_STUDIO, true, Color(0xFF141B19), Color(0xFF0C1110), Color(0xFFECF6F2), Color(0xFF8AA89E), Color(0xFF10B981), NotePagePattern.SOLID),
    NotePageStyle("emerald_studio", "Emerald Studio", "Deep forest creator", NotePageStyleCategory.DARK_STUDIO, true, Color(0xFF0B271E), Color(0xFF071A14), Color(0xFFEBFBF5), Color(0xFF81BAA5), Color(0xFF34D399), NotePagePattern.GRADIENT_SOFT),
    NotePageStyle("slate_pro", "Slate Pro", "High-contrast blue-gray", NotePageStyleCategory.DARK_STUDIO, true, Color(0xFF182230), Color(0xFF0F1722), Color(0xFFF1F5F9), Color(0xFF94A3B8), Color(0xFF38BDF8), NotePagePattern.DARK_GRID),
    NotePageStyle("cyber_violet", "Cyber Violet", "Studio neon edge glow", NotePageStyleCategory.DARK_STUDIO, true, Color(0xFF18122B), Color(0xFF100B20), Color(0xFFF5F3FF), Color(0xFFA89CC8), Color(0xFFA78BFA), NotePagePattern.NEON_LENS),
    NotePageStyle("velvet_ink", "Velvet Ink", "Deep charcoal drafting", NotePageStyleCategory.DARK_STUDIO, true, Color(0xFF1B1C20), Color(0xFF111215), Color(0xFFF4F4F5), Color(0xFF9B9DA6), Color(0xFF10B981), NotePagePattern.DARK_GRID),
    NotePageStyle("studio_night", "Studio Night", "Broadcast monitor dark", NotePageStyleCategory.DARK_STUDIO, true, Color(0xFF0F1F1D), Color(0xFF0A1413), Color(0xFFE6FFFA), Color(0xFF81BEB5), Color(0xFF2DD4BF), NotePagePattern.WAVE_STUDIO)
)

fun findNotePageStyle(id: String): NotePageStyle =
    NOTE_PAGE_STYLES.firstOrNull { it.id == id } ?: NOTE_PAGE_STYLES.first()

@Composable
fun NotePageStyleBackground(
    style: NotePageStyle,
    modifier: Modifier = Modifier,
    isThumbnail: Boolean = false
) {
    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(listOf(style.paperBgTop, style.paperBgBottom))
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (style.pattern) {
                NotePagePattern.SOLID -> Unit
                NotePagePattern.LINED -> {
                    val step = if (isThumbnail) h / 6f else 28.dp.toPx()
                    val lineCol = if (style.isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF8DB5A6).copy(alpha = 0.25f)
                    var y = step
                    while (y < h) {
                        drawLine(lineCol, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                        y += step
                    }
                    // Margin vertical rule
                    val marginX = if (isThumbnail) w * 0.14f else 26.dp.toPx()
                    drawLine(Color(0xFFE07A7A).copy(alpha = 0.35f), Offset(marginX, 0f), Offset(marginX, h), strokeWidth = 1.2f)
                }
                NotePagePattern.GRID, NotePagePattern.DARK_GRID -> {
                    val step = if (isThumbnail) 16f else 26.dp.toPx()
                    val lineCol = if (style.pattern == NotePagePattern.DARK_GRID) {
                        Color.White.copy(alpha = 0.07f)
                    } else {
                        style.accentColor.copy(alpha = 0.12f)
                    }
                    var x = step
                    while (x < w) {
                        drawLine(lineCol, Offset(x, 0f), Offset(x, h), 1f)
                        x += step
                    }
                    var y = step
                    while (y < h) {
                        drawLine(lineCol, Offset(0f, y), Offset(w, y), 1f)
                        y += step
                    }
                }
                NotePagePattern.DOTTED -> {
                    val step = if (isThumbnail) 16f else 24.dp.toPx()
                    val dotCol = style.accentColor.copy(alpha = 0.20f)
                    var y = step
                    while (y < h) {
                        var x = step
                        while (x < w) {
                            drawCircle(dotCol, radius = if (isThumbnail) 1.1f else 1.8f, center = Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }
                NotePagePattern.NEON_LENS -> {
                    val cx = w * 0.50f
                    val cy = if (isThumbnail) h * 0.50f else h * 0.28f
                    val baseR = size.minDimension * (if (isThumbnail) 0.42f else 0.34f)
                    listOf(1.35f, 1.05f, 0.78f, 0.52f).forEachIndexed { i, mult ->
                        drawCircle(
                            color = style.accentColor.copy(alpha = if (isThumbnail) 0.28f - i * 0.04f else 0.14f - i * 0.02f),
                            radius = baseR * mult,
                            center = Offset(cx, cy),
                            style = Stroke(width = if (isThumbnail) 3.5f else 5f)
                        )
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(style.accentColor.copy(alpha = if (isThumbnail) 0.28f else 0.12f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = baseR * 1.4f
                        ),
                        radius = baseR * 1.4f,
                        center = Offset(cx, cy)
                    )
                }
                NotePagePattern.CINEMA_SLATE -> {
                    // Warm spotlight glow from left + subtle cinema slate framing
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFF6C66A).copy(alpha = if (isThumbnail) 0.45f else 0.18f), Color.Transparent),
                            center = Offset(w * 0.18f, h * 0.25f),
                            radius = w * 0.55f
                        ),
                        radius = w * 0.55f,
                        center = Offset(w * 0.18f, h * 0.25f)
                    )
                    if (isThumbnail) {
                        val sW = w * 0.34f
                        val sH = h * 0.54f
                        drawRoundRect(
                            color = Color(0xFF151618),
                            topLeft = Offset(w * 0.58f, h * 0.36f),
                            size = Size(sW, sH),
                            cornerRadius = CornerRadius(4f)
                        )
                        drawLine(Color.White.copy(0.6f), Offset(w * 0.60f, h * 0.48f), Offset(w * 0.90f, h * 0.48f), 2f)
                        drawLine(Color.White.copy(0.4f), Offset(w * 0.60f, h * 0.64f), Offset(w * 0.88f, h * 0.64f), 1.5f)
                    }
                }
                NotePagePattern.OBSIDIAN_GOLD -> {
                    val gold = style.accentColor.copy(alpha = if (isThumbnail) 0.68f else 0.35f)
                    drawLine(gold, Offset(0f, h * 0.72f), Offset(w * 0.40f, 0f), strokeWidth = if (isThumbnail) 2f else 3f)
                    drawLine(gold.copy(alpha = gold.alpha * 0.6f), Offset(w * 0.08f, h), Offset(w * 0.48f, 0f), strokeWidth = 1.5f)
                    drawLine(gold, Offset(w * 0.66f, h), Offset(w, h * 0.18f), strokeWidth = if (isThumbnail) 2f else 3f)
                    drawLine(gold.copy(alpha = gold.alpha * 0.5f), Offset(w * 0.78f, h), Offset(w, h * 0.44f), strokeWidth = 1.5f)
                }
                NotePagePattern.PARCHMENT, NotePagePattern.TYPEWRITER -> {
                    // Subtle warm aged vignette
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color(0xFFB3986F).copy(alpha = 0.20f)),
                            center = Offset(w * 0.5f, h * 0.5f),
                            radius = size.maxDimension * 0.75f
                        )
                    )
                }
                NotePagePattern.GRADIENT_SOFT, NotePagePattern.SUNSET_GLOW -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(style.accentColor.copy(alpha = if (isThumbnail) 0.28f else 0.10f), Color.Transparent),
                            center = Offset(w * 0.85f, h * 0.15f),
                            radius = w * 0.65f
                        ),
                        radius = w * 0.65f,
                        center = Offset(w * 0.85f, h * 0.15f)
                    )
                }
                NotePagePattern.WAVE_STUDIO -> {
                    val col = style.accentColor.copy(alpha = if (isThumbnail) 0.30f else 0.13f)
                    for (waveIdx in 0..2) {
                        val path = Path()
                        val amp = if (isThumbnail) 8f else 18f
                        val baseY = h * (0.48f + waveIdx * 0.18f)
                        path.moveTo(0f, baseY)
                        var x = 0f
                        while (x <= w) {
                            val y = baseY + sin((x / w * 6.28f) + waveIdx * 1.1f) * amp
                            path.lineTo(x, y)
                            x += 10f
                        }
                        drawPath(path, col, style = Stroke(width = if (isThumbnail) 2f else 3f))
                    }
                }
                NotePagePattern.BLUEPRINT -> {
                    val step = if (isThumbnail) 16f else 32.dp.toPx()
                    val col = Color(0xFF7DD3FC).copy(alpha = 0.16f)
                    var x = step
                    while (x < w) {
                        drawLine(col, Offset(x, 0f), Offset(x, h), 1f)
                        x += step
                    }
                    var y = step
                    while (y < h) {
                        drawLine(col, Offset(0f, y), Offset(w, y), 1f)
                        y += step
                    }
                }
                NotePagePattern.MARBLE -> {
                    val vein = Path().apply {
                        moveTo(0f, h * 0.72f)
                        cubicTo(w * 0.30f, h * 0.48f, w * 0.62f, h * 0.60f, w, h * 0.24f)
                    }
                    drawPath(vein, Color(0xFF9EB4AD).copy(alpha = 0.24f), style = Stroke(if (isThumbnail) 2f else 3.5f))
                }
                NotePagePattern.STORYBOARD -> {
                    val pad = if (isThumbnail) 10f else 18.dp.toPx()
                    drawRoundRect(
                        color = style.accentColor.copy(alpha = 0.18f),
                        topLeft = Offset(pad, pad),
                        size = Size((w - pad * 2).coerceAtLeast(1f), (h - pad * 2).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(12f),
                        style = Stroke(1.5f)
                    )
                }
            }
        }
    }
}

fun NotePageStyle.fontFamily(): FontFamily =
    if (useMonospace) FontFamily.Monospace else FontFamily.Default

// ============================================================================
// PER-NOTE EXTRAS STORE (page styles, custom image, versions, reminders, vault, trash)
// ============================================================================

data class NoteVersionSnapshot(
    val id: String,
    val title: String,
    val body: String,
    val wordCount: Int,
    val savedAtMillis: Long
)

data class NoteExtraMetadata(
    val styleId: String = "theme_default",
    val customImagePath: String = "",
    val customImageDim: Float = 0.32f,
    val customImageDarkInk: Boolean = false,
    val reminderAtMillis: Long = 0L,
    val inVault: Boolean = false,
    val inTrash: Boolean = false,
    val versions: List<NoteVersionSnapshot> = emptyList()
)

class NoteExtrasStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun get(noteId: String): NoteExtraMetadata {
        if (noteId.isBlank()) return NoteExtraMetadata()
        val raw = prefs.getString("extra_$noteId", null) ?: return NoteExtraMetadata()
        return runCatching {
            val obj = JSONObject(raw)
            val versionsArr = obj.optJSONArray("versions") ?: JSONArray()
            val list = buildList {
                for (i in 0 until versionsArr.length()) {
                    val v = versionsArr.optJSONObject(i) ?: continue
                    add(
                        NoteVersionSnapshot(
                            id = v.optString("id", "v_$i"),
                            title = v.optString("title"),
                            body = v.optString("body"),
                            wordCount = v.optInt("words", 0),
                            savedAtMillis = v.optLong("ts", 0L)
                        )
                    )
                }
            }
            NoteExtraMetadata(
                styleId = obj.optString("styleId", "theme_default"),
                customImagePath = obj.optString("customImagePath", ""),
                customImageDim = obj.optDouble("customImageDim", 0.32).toFloat().coerceIn(0f, 0.80f),
                customImageDarkInk = obj.optBoolean("customImageDarkInk", false),
                reminderAtMillis = obj.optLong("reminderAtMillis", 0L),
                inVault = obj.optBoolean("inVault", false),
                inTrash = obj.optBoolean("inTrash", false),
                versions = list
            )
        }.getOrDefault(NoteExtraMetadata())
    }

    fun put(noteId: String, extra: NoteExtraMetadata) {
        if (noteId.isBlank()) return
        val obj = JSONObject().apply {
            put("styleId", extra.styleId)
            put("customImagePath", extra.customImagePath)
            put("customImageDim", extra.customImageDim.toDouble())
            put("customImageDarkInk", extra.customImageDarkInk)
            put("reminderAtMillis", extra.reminderAtMillis)
            put("inVault", extra.inVault)
            put("inTrash", extra.inTrash)
            val arr = JSONArray()
            extra.versions.take(15).forEach { v ->
                arr.put(
                    JSONObject().apply {
                        put("id", v.id)
                        put("title", v.title)
                        put("body", v.body)
                        put("words", v.wordCount)
                        put("ts", v.savedAtMillis)
                    }
                )
            }
            put("versions", arr)
        }
        prefs.edit { putString("extra_$noteId", obj.toString()) }
    }

    fun recordSnapshot(noteId: String, title: String, body: String, wordCount: Int) {
        if (body.isBlank() && title.isBlank()) return
        val current = get(noteId)
        val last = current.versions.firstOrNull()
        if (last != null && last.body == body && last.title == title) return
        val snap = NoteVersionSnapshot(
            id = "v_${System.currentTimeMillis()}",
            title = title,
            body = body,
            wordCount = wordCount,
            savedAtMillis = System.currentTimeMillis()
        )
        put(noteId, current.copy(versions = (listOf(snap) + current.versions).take(15)))
    }

    fun hasVaultPin(): Boolean = !prefs.getString(KEY_VAULT_HASH, null).isNullOrBlank()

    fun setVaultPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        val hash = sha256("$salt:$pin")
        prefs.edit {
            putString(KEY_VAULT_SALT, salt)
            putString(KEY_VAULT_HASH, hash)
        }
    }

    fun verifyVaultPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_VAULT_SALT, null) ?: return false
        val savedHash = prefs.getString(KEY_VAULT_HASH, null) ?: return false
        return sha256("$salt:$pin") == savedHash
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val PREFS_NAME = "skripzo_note_extras_v1"
        private const val KEY_VAULT_SALT = "vault_pin_salt"
        private const val KEY_VAULT_HASH = "vault_pin_hash"
    }
}
