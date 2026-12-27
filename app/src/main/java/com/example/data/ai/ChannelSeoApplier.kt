package com.example.data.ai

import com.example.data.local.CreatorChannelEntity
import com.example.data.local.CustomChannelLink
import java.util.Locale

/**
 * Applies a selected creator channel's saved profile (keywords/tone, default description snippet,
 * social & custom links, and common hashtags) deterministically to AI-generated SEO assets.
 * Optional blank fields are skipped gracefully with zero empty lines or placeholders.
 */
object ChannelSeoApplier {

    /**
     * Builds the compact brand/channel context prompt string fed into CoreEngine & LocalMetadataGenerator.
     */
    fun buildBrandContext(channel: CreatorChannelEntity?): String {
        if (channel == null || channel.name.isBlank()) return ""
        val parts = mutableListOf<String>()
        parts.add("Channel: ${channel.name.trim()}")
        val niche = channel.nicheKeywords.trim()
        if (niche.isNotBlank()) {
            parts.add("Niche: $niche")
            parts.add("Tone: $niche")
        }
        return parts.joinToString(", ")
    }

    /**
     * Splits channel niche/keywords by comma, semicolon, or newline into clean deduplicated tokens.
     */
    fun parseChannelKeywords(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split(Regex("[,;\\n]+"))
            .map { it.trim().trim('#') }
            .filter { it.length >= 2 }
            .distinctBy { it.lowercase(Locale.ROOT) }
    }

    /**
     * Parses common hashtags into clean deduplicated `#Tag` tokens.
     */
    fun parseCommonHashtags(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split(Regex("[\\s,;\\n]+"))
            .map { token ->
                val cleaned = token.trim().trimEnd('.', ',', ';', '!', '?')
                    .replace(Regex("""[^#a-zA-Z0-9_\u0900-\u097F]"""), "")
                when {
                    cleaned.isBlank() || cleaned == "#" -> ""
                    cleaned.startsWith("#") -> cleaned
                    else -> "#$cleaned"
                }
            }
            .filter { it.length >= 2 }
            .distinctBy { it.lowercase(Locale.ROOT) }
    }

    /**
     * Merges channel niche keywords naturally into generated SEO keywords/tags (deduplicated).
     */
    fun mergeKeywords(
        generatedKeywords: List<String>,
        channel: CreatorChannelEntity?
    ): List<String> {
        val channelKeywords = parseChannelKeywords(channel?.nicheKeywords.orEmpty())
        if (channelKeywords.isEmpty()) return generatedKeywords
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        for (kw in generatedKeywords) {
            val clean = kw.trim()
            if (clean.isNotBlank() && seen.add(clean.lowercase(Locale.ROOT))) {
                result.add(clean)
            }
        }
        for (ck in channelKeywords) {
            if (seen.add(ck.lowercase(Locale.ROOT))) {
                result.add(ck)
            }
        }
        return result
    }

    /**
     * Merges channel common hashtags alongside generated video-specific hashtags (deduplicated, `#`-prefixed).
     */
    fun mergeHashtags(
        generatedHashtags: List<String>,
        channel: CreatorChannelEntity?
    ): List<String> {
        val commonTags = parseCommonHashtags(channel?.commonHashtags.orEmpty())
        if (commonTags.isEmpty()) return generatedHashtags
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        for (tag in generatedHashtags) {
            val normalized = normalizeHashtag(tag)
            if (normalized.isNotBlank() && seen.add(normalized.lowercase(Locale.ROOT))) {
                result.add(normalized)
            }
        }
        for (tag in commonTags) {
            if (seen.add(tag.lowercase(Locale.ROOT))) {
                result.add(tag)
            }
        }
        return result
    }

    /**
     * Naturally blends the channel's primary niche keyword into titles if absent and length permits.
     */
    fun enrichTitles(
        generatedTitles: List<String>,
        channel: CreatorChannelEntity?
    ): List<String> {
        val primaryKeyword = parseChannelKeywords(channel?.nicheKeywords.orEmpty()).firstOrNull()
            ?: return generatedTitles
        if (generatedTitles.isEmpty()) return generatedTitles
        val pkLower = primaryKeyword.lowercase(Locale.ROOT)
        return generatedTitles.mapIndexed { idx, rawTitle ->
            val title = rawTitle.trim()
            if (idx == 0 && title.isNotBlank() && !title.lowercase(Locale.ROOT).contains(pkLower)) {
                val candidate = "$title | $primaryKeyword"
                if (candidate.length <= 72) candidate else title
            } else {
                title
            }
        }
    }

    /**
     * Appends the channel's non-blank Default Description Snippet and Social/Custom links cleanly
     * without duplicate blocks or empty placeholder lines.
     */
    fun appendChannelFooterToDescription(
        baseDescription: String,
        channel: CreatorChannelEntity?
    ): String {
        val cleanBase = baseDescription.trim()
        if (channel == null) return cleanBase

        val sections = mutableListOf<String>()
        if (cleanBase.isNotBlank()) sections.add(cleanBase)

        val snippet = channel.defaultDescriptionSnippet.trim()
        if (snippet.isNotBlank() && !cleanBase.contains(snippet, ignoreCase = true)) {
            sections.add(snippet)
        }

        val linkLines = buildSocialLinkLines(channel).filter { line ->
            !cleanBase.contains(line.substringAfter(": ").trim(), ignoreCase = true)
        }
        if (linkLines.isNotEmpty()) {
            sections.add(linkLines.joinToString("\n"))
        }

        return sections.joinToString("\n\n").trim()
    }

    fun buildSocialLinkLines(channel: CreatorChannelEntity): List<String> {
        val lines = mutableListOf<String>()
        channel.youtubeUrl.trim().takeIf { it.isNotBlank() }?.let { lines.add("YouTube: $it") }
        channel.facebookUrl.trim().takeIf { it.isNotBlank() }?.let { lines.add("Facebook: $it") }
        channel.instagramUrl.trim().takeIf { it.isNotBlank() }?.let { lines.add("Instagram: $it") }
        channel.xUrl.trim().takeIf { it.isNotBlank() }?.let { lines.add("X: $it") }
        channel.telegramUrl.trim().takeIf { it.isNotBlank() }?.let { lines.add("Telegram: $it") }
        val custom: List<CustomChannelLink> = channel.parseCustomLinks()
        for (item in custom) {
            val url = item.url.trim()
            if (url.isBlank()) continue
            val label = item.label.trim()
            if (label.isNotBlank()) {
                lines.add("$label: $url")
            } else {
                lines.add(url)
            }
        }
        return lines
    }

    private fun normalizeHashtag(raw: String): String {
        val cleaned = raw.trim().trimEnd('.', ',', ';', '!', '?')
            .replace(Regex("""[^#a-zA-Z0-9_\u0900-\u097F]"""), "")
        return when {
            cleaned.isBlank() || cleaned == "#" -> ""
            cleaned.startsWith("#") -> cleaned
            else -> "#$cleaned"
        }
    }
}
