package com.example.ui.studio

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ProjectEntity
import com.example.data.local.ScriptNoteEntity
import com.example.data.model.ReferralReward
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SmartSearchScope(val label: String) {
    ALL("All"),
    TOOLS("Tools"),
    PROJECTS("Projects"),
    REFERRALS("Referrals")
}

data class ReferredUserSearchItem(
    val uid: String,
    val name: String,
    val handle: String,
    val joinedLabel: String,
    val isActive: Boolean
)

internal fun buildReferredUsersFromRewards(rewards: List<ReferralReward>): List<ReferredUserSearchItem> {
    val dateFmt = SimpleDateFormat("dd MMM", Locale.ENGLISH)
    return rewards
        .groupBy { it.refereeUid.ifBlank { it.refereeName.lowercase().ifBlank { it.id } } }
        .values
        .map { group ->
            val latest = group.maxByOrNull { it.createdAt?.toDate()?.time ?: 0L } ?: group.first()
            val displayName = latest.refereeName.trim().ifBlank { "Creator" }
            val safeHandle = "@" + displayName.lowercase()
                .replace(Regex("[^a-z0-9]+"), "")
                .take(16)
                .ifBlank { "creator" }
            val joinedDate = latest.createdAt?.toDate()?.let { "Joined ${dateFmt.format(it)}" } ?: "Invited"
            val hasActive = group.any {
                it.status.equals("unlocked", ignoreCase = true) ||
                    it.status.equals("pending_hold", ignoreCase = true) ||
                    it.paidAmountInr > 0L
            }
            ReferredUserSearchItem(
                uid = latest.refereeUid.ifBlank { latest.id },
                name = displayName,
                handle = safeHandle,
                joinedLabel = joinedDate,
                isActive = hasActive
            )
        }
        .sortedByDescending { it.isActive }
}

internal fun formatRelativeUpdated(millis: Long): String {
    if (millis <= 0L) return "recently"
    val diffMs = (System.currentTimeMillis() - millis).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when {
        mins < 5L -> "just now"
        mins < 60L -> "${mins}m ago"
        hours < 24L -> "today"
        days == 1L -> "yesterday"
        days < 30L -> "${days}d ago"
        else -> SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(millis))
    }
}

/**
 * Live debounced Global Smart Search overlay querying Tools, Saved Projects & Notes, and Referred Users.
 */
@Composable
fun StudioGlobalSmartSearchResults(
    query: String,
    scope: SmartSearchScope,
    onSelectScope: (SmartSearchScope) -> Unit,
    tools: List<StudioToolSpec>,
    projects: List<ProjectEntity>,
    notes: List<ScriptNoteEntity>,
    referredUsers: List<ReferredUserSearchItem>,
    onSelectTool: (StudioToolSpec) -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onOpenNotes: () -> Unit,
    onOpenReferrals: () -> Unit,
    modifier: Modifier = Modifier
) {
    val q = query.trim().lowercase()

    val matchedTools = remember(tools, q, scope) {
        if (scope != SmartSearchScope.ALL && scope != SmartSearchScope.TOOLS) emptyList()
        else tools.filter { it.matchesQuery(q) }
    }
    val matchedProjects = remember(projects, q, scope) {
        if (scope != SmartSearchScope.ALL && scope != SmartSearchScope.PROJECTS) emptyList()
        else if (q.isBlank()) projects.take(3)
        else projects.filter {
            it.projectTitle.lowercase().contains(q) ||
                it.scriptText.lowercase().contains(q) ||
                it.platform.lowercase().contains(q) ||
                it.hashtagsJson.lowercase().contains(q)
        }
    }
    val matchedNotes = remember(notes, q, scope) {
        if (scope != SmartSearchScope.ALL && scope != SmartSearchScope.PROJECTS) emptyList()
        else if (q.isBlank()) notes.filter { !it.archived }.take(3)
        else notes.filter { !it.archived && (
            it.title.lowercase().contains(q) ||
                it.body.lowercase().contains(q) ||
                it.tagLabel.lowercase().contains(q)
            )
        }
    }
    val matchedReferrals = remember(referredUsers, q, scope) {
        if (scope != SmartSearchScope.ALL && scope != SmartSearchScope.REFERRALS) emptyList()
        else if (q.isBlank()) referredUsers.take(4)
        else referredUsers.filter {
            it.name.lowercase().contains(q) ||
                it.handle.lowercase().contains(q) ||
                (if (it.isActive) "active" else "free").contains(q)
        }
    }

    val totalMatches = matchedTools.size + matchedProjects.size + matchedNotes.size + matchedReferrals.size

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Filter chips: All | Tools | Projects | Referrals
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmartSearchScope.entries.forEach { chip ->
                val selected = scope == chip
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) SkripzoNeuTokens.MintAccentSoft else Color.White,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) SkripzoNeuTokens.MintRing else SkripzoNeuTokens.Divider
                    ),
                    shadowElevation = if (selected) 1.dp else 2.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Tab) { onSelectScope(chip) }
                        .testTag("search_scope_${chip.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = chip.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkSecondary
                        )
                    }
                }
            }
        }

        if (totalMatches == 0) {
            SkripzoNeuCard(cornerRadius = 20.dp, darkBlurPx = 22f, darkOffsetYPx = 8f, darkAlpha = 0.36f) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "No results found",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = SkripzoNeuTokens.InkPrimary
                    )
                    Text(
                        text = "Try searching another tool, script, or referral.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkripzoNeuTokens.InkSecondary
                    )
                }
            }
            return
        }

        if (matchedTools.isNotEmpty()) {
            SearchGroupLabel(title = "Tools", count = "${matchedTools.size}")
            SkripzoNeuCard(cornerRadius = 22.dp, darkBlurPx = 26f, darkOffsetYPx = 8f, darkAlpha = 0.38f) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    matchedTools.forEachIndexed { idx, tool ->
                        StudioListRow(
                            title = tool.title,
                            subtitle = tool.shortSubtitle,
                            iconKind = tool.iconKind,
                            trailingBadge = tool.tag,
                            showDividerBelow = idx < matchedTools.lastIndex,
                            onClick = { onSelectTool(tool) },
                            testTagName = "search_result_tool_${tool.id}"
                        )
                    }
                }
            }
        }

        if (matchedProjects.isNotEmpty() || matchedNotes.isNotEmpty()) {
            val count = matchedProjects.size + matchedNotes.size
            SearchGroupLabel(title = "Projects & Notes", count = "$count")
            SkripzoNeuCard(cornerRadius = 22.dp, darkBlurPx = 26f, darkOffsetYPx = 8f, darkAlpha = 0.38f) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val total = matchedNotes.size + matchedProjects.size
                    var cursor = 0
                    matchedNotes.forEach { note ->
                        cursor++
                        val snippet = note.title.ifBlank { "Untitled Note" }
                        StudioListRow(
                            title = snippet,
                            subtitle = "Updated ${formatRelativeUpdated(note.updatedAtMillis)} • Note",
                            iconKind = StudioToolIconKind.SCRIPT_NOTES,
                            showDividerBelow = cursor < total,
                            onClick = onOpenNotes,
                            testTagName = "search_result_note_${note.id}"
                        )
                    }
                    matchedProjects.forEach { project ->
                        cursor++
                        StudioListRow(
                            title = project.projectTitle.ifBlank { "Untitled Script" },
                            subtitle = "Updated ${formatRelativeUpdated(project.updatedAtMillis)} • Script",
                            iconKind = StudioToolIconKind.SCRIPT_NOTES,
                            showDividerBelow = cursor < total,
                            onClick = { onOpenProject(project) },
                            testTagName = "search_result_project_${project.id}"
                        )
                    }
                }
            }
        }

        if (matchedReferrals.isNotEmpty()) {
            SearchGroupLabel(title = "Referrals", count = "${matchedReferrals.size}")
            SkripzoNeuCard(cornerRadius = 22.dp, darkBlurPx = 26f, darkOffsetYPx = 8f, darkAlpha = 0.38f) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    matchedReferrals.forEachIndexed { idx, user ->
                        ReferralSearchRow(
                            item = user,
                            showDividerBelow = idx < matchedReferrals.lastIndex,
                            onClick = onOpenReferrals
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchGroupLabel(title: String, count: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            ),
            color = SkripzoNeuTokens.InkPrimary
        )
        Text(
            text = count,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = SkripzoNeuTokens.InkMuted
        )
    }
}

@Composable
private fun ReferralSearchRow(
    item: ReferredUserSearchItem,
    showDividerBelow: Boolean,
    onClick: () -> Unit
) {
    val initials = remember(item.name) {
        item.name.trim().split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "C" }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("search_result_referral_${item.uid}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(SkripzoNeuTokens.MintAccentSoft)
                    .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SkripzoNeuTokens.EmeraldActive
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SkripzoNeuTokens.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.handle} • ${item.joinedLabel}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = SkripzoNeuTokens.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (item.isActive) SkripzoNeuTokens.MintAccentSoft else Color(0xFFEDF3F1)
            ) {
                Text(
                    text = if (item.isActive) "Active" else "Free",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (item.isActive) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.InkMuted,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = SkripzoNeuTokens.InkMuted.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
        if (showDividerBelow) {
            HorizontalDivider(
                color = SkripzoNeuTokens.Divider,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}
