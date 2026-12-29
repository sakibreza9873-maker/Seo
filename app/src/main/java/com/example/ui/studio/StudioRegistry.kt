package com.example.ui.studio

import com.example.data.ai.StudioUtilityToolId

enum class StudioToolCategory(val label: String) {
    WORKSPACE("Workspace"),
    AI("AI Tools"),
    UTILITY("Utilities"),
    TEMPLATES("Templates")
}

enum class StudioToolIconKind {
    SCRIPT_NOTES,
    TELEPROMPTER,
    VOXIQ,
    RANKIQ,
    HOOKIQ,
    CUTIQ,
    SCANIQ,
    CHAPTERIQ,
    TONESHIFT,
    TITLELAB,
    CAPTION_CLEAN,
    SPONSOR_SAFE,
    EXPORT_PACK,
    HASHTAG_COUNTER,
    SCRIPT_TIMER,
    CHAR_LINE_COUNTER,
    SYMBOL_PACK,
    TIMESTAMP_VALIDATOR,
    BIO_DISCLAIMER_PACK,
    KEYWORD_DENSITY,
    TEXT_CASE_CLEANER,
    UPLOAD_REMINDER,
    FEED_PREVIEW,
    SCRIPT_PACE_CHECKER,
    HOOK_TITLE_ANALYZER,
    DESC_HASHTAG_BUILDER
}

sealed interface StudioToolTarget {
    data object ScriptNotes : StudioToolTarget
    data object Teleprompter : StudioToolTarget
    data object UploadReminder : StudioToolTarget
    data object FeedPreview : StudioToolTarget
    data class AiModule(val engineId: String?) : StudioToolTarget
    data class UtilitySheet(val toolId: StudioUtilityToolId) : StudioToolTarget
}

/**
 * Single extensible registry driving every Studio tab, drawer, and Global Smart Search.
 * Adding an entry here automatically surfaces it in the matching tab, search index, and sheet flow.
 */
data class StudioToolSpec(
    val id: String,
    val title: String,
    val shortSubtitle: String,
    val workspaceSubtitle: String = shortSubtitle,
    val actionLabel: String = "Open",
    val category: StudioToolCategory,
    val tag: String,
    val iconKind: StudioToolIconKind,
    val target: StudioToolTarget,
    val keywords: List<String> = emptyList()
)

val STUDIO_TOOLS: List<StudioToolSpec> = listOf(
    // --- Workspace (2) ---
    StudioToolSpec(
        id = "script_notes",
        title = "Script Notes",
        shortSubtitle = "Write & voice notes",
        workspaceSubtitle = "Write, dictate & save voice notes",
        actionLabel = "Open",
        category = StudioToolCategory.WORKSPACE,
        tag = "Notes",
        iconKind = StudioToolIconKind.SCRIPT_NOTES,
        target = StudioToolTarget.ScriptNotes,
        keywords = listOf("note", "notes", "draft", "voice", "dictation", "write", "checklist", "memo", "idea")
    ),
    StudioToolSpec(
        id = "teleprompter",
        title = "Teleprompter",
        shortSubtitle = "Smooth auto-scroll",
        workspaceSubtitle = "Smooth auto-scroll & floating reader",
        actionLabel = "Launch",
        category = StudioToolCategory.WORKSPACE,
        tag = "Reader",
        iconKind = StudioToolIconKind.TELEPROMPTER,
        target = StudioToolTarget.Teleprompter,
        keywords = listOf("teleprompter", "prompter", "scroll", "reader", "floating", "mirror", "speech")
    ),
    StudioToolSpec(
        id = "upload_reminder",
        title = "Upload Reminder",
        shortSubtitle = "Checklist & upload streak",
        workspaceSubtitle = "Local reminders, 5-point checklist & streak",
        actionLabel = "Open",
        category = StudioToolCategory.WORKSPACE,
        tag = "Routine",
        iconKind = StudioToolIconKind.UPLOAD_REMINDER,
        target = StudioToolTarget.UploadReminder,
        keywords = listOf("upload", "reminder", "alarm", "schedule", "checklist", "streak", "consistency", "notify")
    ),

    // --- AI Studio (5) ---
    StudioToolSpec(
        id = "voxiq",
        title = "Media Extractor",
        shortSubtitle = "YT, IG, FB, Snap & phone uploads",
        category = StudioToolCategory.AI,
        tag = "Media",
        iconKind = StudioToolIconKind.VOXIQ,
        target = StudioToolTarget.AiModule(null),
        keywords = listOf("audio", "video", "extract", "transcript", "speech", "upload", "media", "youtube", "instagram", "reel", "facebook", "snapchat", "spotlight")
    ),
    StudioToolSpec(
        id = "rankiq",
        title = "RankIQ + Poll",
        shortSubtitle = "SEO titles, tags & community polls",
        category = StudioToolCategory.AI,
        tag = "SEO",
        iconKind = StudioToolIconKind.RANKIQ,
        target = StudioToolTarget.AiModule("msr_seo"),
        keywords = listOf("rank", "seo", "title", "tags", "hashtag", "keywords", "poll", "community", "description")
    ),
    StudioToolSpec(
        id = "hookiq",
        title = "HookIQ",
        shortSubtitle = "High-retention opening hooks",
        category = StudioToolCategory.AI,
        tag = "Hooks",
        iconKind = StudioToolIconKind.HOOKIQ,
        target = StudioToolTarget.AiModule("msr_hook"),
        keywords = listOf("hook", "intro", "opening", "retention", "curiosity", "viral")
    ),
    StudioToolSpec(
        id = "cutiq",
        title = "CutIQ",
        shortSubtitle = "Turn long scripts into Shorts & Reels",
        category = StudioToolCategory.AI,
        tag = "Shorts",
        iconKind = StudioToolIconKind.CUTIQ,
        target = StudioToolTarget.AiModule("msr_shorts"),
        keywords = listOf("cut", "shorts", "reels", "clip", "vertical", "repurpose")
    ),
    StudioToolSpec(
        id = "scaniq",
        title = "ScanIQ",
        shortSubtitle = "Brand & policy safety check",
        category = StudioToolCategory.AI,
        tag = "Safety",
        iconKind = StudioToolIconKind.SCANIQ,
        target = StudioToolTarget.AiModule("msr_verify"),
        keywords = listOf("scan", "safety", "policy", "brand", "verify", "check", "risk", "audit")
    ),

    // --- Fast Utilities (6) ---
    StudioToolSpec(
        id = "chapteriq",
        title = "ChapterIQ",
        shortSubtitle = "Auto YouTube timestamps",
        category = StudioToolCategory.UTILITY,
        tag = "Chapters",
        iconKind = StudioToolIconKind.CHAPTERIQ,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.CHAPTER_IQ),
        keywords = listOf("chapter", "chapters", "timestamps", "youtube", "markers", "timeline")
    ),
    StudioToolSpec(
        id = "toneshift",
        title = "ToneShift",
        shortSubtitle = "Rewrite tone & style",
        category = StudioToolCategory.UTILITY,
        tag = "Tone",
        iconKind = StudioToolIconKind.TONESHIFT,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.TONE_SHIFT),
        keywords = listOf("tone", "rewrite", "style", "funny", "serious", "crisp", "story")
    ),
    StudioToolSpec(
        id = "titlelab",
        title = "TitleLab",
        shortSubtitle = "Score & compare titles",
        category = StudioToolCategory.UTILITY,
        tag = "A/B Score",
        iconKind = StudioToolIconKind.TITLELAB,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.TITLE_LAB),
        keywords = listOf("title", "lab", "score", "compare", "ctr", "ab", "a/b", "headline")
    ),
    StudioToolSpec(
        id = "caption_clean",
        title = "Caption Clean",
        shortSubtitle = "Clean subtitles & text",
        category = StudioToolCategory.UTILITY,
        tag = "Clean",
        iconKind = StudioToolIconKind.CAPTION_CLEAN,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.CAPTION_SRT_CLEAN),
        keywords = listOf("caption", "captions", "subtitle", "subtitles", "clean", "text", "transcript", "format")
    ),
    StudioToolSpec(
        id = "sponsorsafe",
        title = "SponsorSafe",
        shortSubtitle = "Ad & sponsor safety check",
        category = StudioToolCategory.UTILITY,
        tag = "Verify",
        iconKind = StudioToolIconKind.SPONSOR_SAFE,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.SPONSOR_SAFE_CHECK),
        keywords = listOf("sponsor", "safe", "ad", "brand", "verify", "check", "suitability", "compliance")
    ),
    StudioToolSpec(
        id = "export_pack",
        title = "Export Pack",
        shortSubtitle = "Download or share bundle",
        category = StudioToolCategory.UTILITY,
        tag = "Export",
        iconKind = StudioToolIconKind.EXPORT_PACK,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.EXPORT_BUNDLE),
        keywords = listOf("export", "pack", "bundle", "download", "share", "copy", "save")
    ),

    // --- Batch 1: Offline Utility Tools (6 Utilities + 2 Templates = 8) ---
    StudioToolSpec(
        id = "hashtag_counter",
        title = "Hashtag Counter",
        shortSubtitle = "Count, clean & dedupe tags",
        category = StudioToolCategory.UTILITY,
        tag = "30 Max",
        iconKind = StudioToolIconKind.HASHTAG_COUNTER,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.HASHTAG_COUNTER),
        keywords = listOf("hashtag", "tags", "counter", "clean", "duplicate", "dedupe", "30", "instagram", "youtube")
    ),
    StudioToolSpec(
        id = "script_timer",
        title = "Script Timer",
        shortSubtitle = "Speaking time & Shorts check",
        category = StudioToolCategory.UTILITY,
        tag = "Length",
        iconKind = StudioToolIconKind.SCRIPT_TIMER,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.SCRIPT_TIMER),
        keywords = listOf("timer", "length", "duration", "pace", "wpm", "shorts", "long", "reading", "time")
    ),
    StudioToolSpec(
        id = "char_line_counter",
        title = "Char & Line Counter",
        shortSubtitle = "YT Title, Desc & IG Bio limits",
        category = StudioToolCategory.UTILITY,
        tag = "Limits",
        iconKind = StudioToolIconKind.CHAR_LINE_COUNTER,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.CHAR_LINE_COUNTER),
        keywords = listOf("character", "char", "line", "word", "counter", "limit", "bio", "100", "150", "5000")
    ),
    StudioToolSpec(
        id = "timestamp_validator",
        title = "Timestamp Check",
        shortSubtitle = "Validate YouTube chapter rules",
        category = StudioToolCategory.UTILITY,
        tag = "Rules",
        iconKind = StudioToolIconKind.TIMESTAMP_VALIDATOR,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.TIMESTAMP_VALIDATOR),
        keywords = listOf("timestamp", "validator", "chapters", "youtube", "00:00", "order", "gap", "check")
    ),
    StudioToolSpec(
        id = "keyword_density",
        title = "Keyword Density",
        shortSubtitle = "Top repeated words & %",
        category = StudioToolCategory.UTILITY,
        tag = "Analyzer",
        iconKind = StudioToolIconKind.KEYWORD_DENSITY,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.KEYWORD_DENSITY),
        keywords = listOf("keyword", "density", "word", "frequency", "repeat", "seo", "analyze")
    ),
    StudioToolSpec(
        id = "text_case_cleaner",
        title = "Text Case & Clean",
        shortSubtitle = "Case convert & strip hidden junk",
        category = StudioToolCategory.UTILITY,
        tag = "Format",
        iconKind = StudioToolIconKind.TEXT_CASE_CLEANER,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.TEXT_CASE_CLEANER),
        keywords = listOf("case", "uppercase", "lowercase", "title", "sentence", "clean", "spaces", "lines", "format")
    ),
    StudioToolSpec(
        id = "feed_preview",
        title = "Feed Preview",
        shortSubtitle = "Test thumbnail & title CTR",
        category = StudioToolCategory.UTILITY,
        tag = "Offline",
        iconKind = StudioToolIconKind.FEED_PREVIEW,
        target = StudioToolTarget.FeedPreview,
        keywords = listOf("thumbnail", "preview", "feed", "mobile", "shorts", "title", "ctr", "youtube", "offline", "simulator")
    ),

    // --- Templates (2) ---
    StudioToolSpec(
        id = "bio_disclaimer_pack",
        title = "Bio & Disclaimers",
        shortSubtitle = "Sec 107, affiliate & bios",
        category = StudioToolCategory.TEMPLATES,
        tag = "Templates",
        iconKind = StudioToolIconKind.BIO_DISCLAIMER_PACK,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.BIO_DISCLAIMER_PACK),
        keywords = listOf("bio", "disclaimer", "copyright", "107", "affiliate", "sponsor", "template", "disclosure")
    ),
    StudioToolSpec(
        id = "symbol_pack",
        title = "Emoji & Symbols",
        shortSubtitle = "1-tap arrows, stars & dividers",
        category = StudioToolCategory.TEMPLATES,
        tag = "Copy",
        iconKind = StudioToolIconKind.SYMBOL_PACK,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.SYMBOL_PACK),
        keywords = listOf("emoji", "symbol", "arrows", "divider", "bullets", "copy", "star", "check")
    ),
    // --- 3 New Creator Growth Tools ---
    StudioToolSpec(
        id = "script_pace_checker",
        title = "Script Duration & Pace Checker",
        shortSubtitle = "Hindi & English WPM, Shorts/Reels fit",
        category = StudioToolCategory.UTILITY,
        tag = "New",
        iconKind = StudioToolIconKind.SCRIPT_PACE_CHECKER,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.SCRIPT_PACE_CHECKER),
        keywords = listOf("pace", "duration", "wpm", "hindi", "english", "readability", "shorts", "reels", "timer", "speed")
    ),
    StudioToolSpec(
        id = "hook_title_analyzer",
        title = "Hook & Title Analyzer",
        shortSubtitle = "Power words, curiosity & mobile preview",
        category = StudioToolCategory.UTILITY,
        tag = "New",
        iconKind = StudioToolIconKind.HOOK_TITLE_ANALYZER,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.HOOK_TITLE_ANALYZER),
        keywords = listOf("hook", "title", "analyzer", "strength", "ctr", "power", "curiosity", "preview", "truncate")
    ),
    StudioToolSpec(
        id = "desc_hashtag_builder",
        title = "Description & Hashtag Builder",
        shortSubtitle = "Templates, social links & CTA presets",
        category = StudioToolCategory.TEMPLATES,
        tag = "New",
        iconKind = StudioToolIconKind.DESC_HASHTAG_BUILDER,
        target = StudioToolTarget.UtilitySheet(StudioUtilityToolId.DESC_HASHTAG_BUILDER),
        keywords = listOf("description", "hashtag", "builder", "template", "social", "links", "cta", "youtube", "instagram")
    )
)

internal fun StudioToolSpec.matchesQuery(query: String): Boolean {
    if (query.isBlank()) return true
    val q = query.trim().lowercase()
    return title.lowercase().contains(q) ||
        shortSubtitle.lowercase().contains(q) ||
        workspaceSubtitle.lowercase().contains(q) ||
        tag.lowercase().contains(q) ||
        keywords.any { it.contains(q) }
}
