package com.example.ui.projects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DeviceUtils
import com.example.data.local.ProjectEntity
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafGradientButton
import com.example.ui.components.MinesafIconBadge
import com.example.ui.components.MinesafNativeAdCard
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafSpecularTopHighlight
import com.example.ui.theme.minesafSubtleHeaderGradient
import com.example.viewmodel.MinesafMainViewModel

private enum class ProjectFilter(val label: String) {
    ALL("All SEO Packs"),
    FAVORITES("Favorites"),
    VERSIONS("Version History")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectsScreen(
    viewModel: MinesafMainViewModel,
    onOpenInStudio: () -> Unit
) {
    val projects by viewModel.localProjects.collectAsStateWithLifecycle()
    val versions by viewModel.projectVersions.collectAsStateWithLifecycle()
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val adsConfig by viewModel.adsConfig.collectAsStateWithLifecycle()
    val isAdFree by viewModel.isAdFreeUser.collectAsStateWithLifecycle()

    var selectedFilter by remember { mutableStateOf(ProjectFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredProjects = remember(projects, selectedFilter, searchQuery) {
        projects.filter { p ->
            val matchesQuery = searchQuery.isBlank() ||
                p.projectTitle.contains(searchQuery, ignoreCase = true) ||
                p.platform.contains(searchQuery, ignoreCase = true) ||
                p.scriptText.contains(searchQuery, ignoreCase = true)
            val matchesTab = when (selectedFilter) {
                ProjectFilter.ALL -> true
                ProjectFilter.FAVORITES -> p.favorite
                ProjectFilter.VERSIONS -> true
            }
            matchesQuery && matchesTab
        }
    }

    val isDark = LocalMinesafDarkTheme.current
    val favoriteCount = remember(projects) { projects.count { it.favorite } }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(minesafSubtleHeaderGradient(isDark))
                .statusBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Projects Workspace",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${projects.size} saved local-first SEO packs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (prefs.cloudSyncEnabled) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (prefs.cloudSyncEnabled) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = if (prefs.cloudSyncEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (prefs.cloudSyncEnabled) "Sync ON" else "Local Only",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (prefs.cloudSyncEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.75.dp)
                        .background(minesafSpecularTopHighlight(isDark))
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProjectMiniStatTile(label = "SEO Packs", value = "${projects.size}", modifier = Modifier.weight(1f))
                ProjectMiniStatTile(label = "Favorites", value = "$favoriteCount", modifier = Modifier.weight(1f))
                ProjectMiniStatTile(label = "Versions", value = "${versions.size}", modifier = Modifier.weight(1f))
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search SEO projects, scripts, or platforms...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = minesafGlassTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("projects_search_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProjectFilter.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedFilter == tab,
                        onClick = { selectedFilter = tab },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("projects_filter_${tab.name.lowercase()}")
                    )
                }
            }

            if (selectedFilter == ProjectFilter.VERSIONS) {
                if (versions.isEmpty()) {
                    EmptyProjectsState(
                        message = "No version history yet. Generate or refine SEO assets in Studio to track snapshots automatically.",
                        onOpenStudio = onOpenInStudio
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 86.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(versions, key = { it.versionId }) { ver ->
                            MinesafCard(contentPadding = 14.dp) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    MinesafIconBadge(icon = Icons.Outlined.History)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "v${ver.versionNumber} • ${ver.changeSummary}",
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = DeviceUtils.formatTimestamp(ver.createdAtMillis),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.navigationBarsPadding()) }
                    }
                }
            } else if (filteredProjects.isEmpty()) {
                EmptyProjectsState(
                    message = "No saved projects in this view yet. Generate your first local Script-to-SEO pack in Studio!",
                    onOpenStudio = onOpenInStudio
                )
            } else {
                val nativeInterval = adsConfig.nativeInterval.coerceIn(2, 20)
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 86.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(filteredProjects, key = { _, project -> project.id }) { index, project ->
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ProjectCardItem(
                                project = project,
                                onOpen = {
                                    viewModel.openProjectInStudio(project)
                                    onOpenInStudio()
                                },
                                onExport = { viewModel.exportProjectPack(project) },
                                onToggleFavorite = { viewModel.toggleProjectFavorite(project) },
                                onDuplicate = { viewModel.duplicateProject(project) },
                                onDelete = { viewModel.deleteProject(project) }
                            )
                            if ((index + 1) % nativeInterval == 0) {
                                MinesafNativeAdCard(
                                    slotKey = "projects_inline_${(index + 1) / nativeInterval}",
                                    adsConfig = adsConfig,
                                    isAdFree = isAdFree
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.navigationBarsPadding()) }
                }
            }
        }
    }
}

@Composable
private fun ProjectCardItem(
    project: ProjectEntity,
    onOpen: () -> Unit,
    onExport: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    MinesafCard(
        contentPadding = 14.dp,
        contentSpacing = 12.dp,
        showTopAccentStrip = true,
        modifier = Modifier
            .clickable(onClick = onOpen)
            .testTag("project_card_${project.id}")
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = project.projectTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${project.platform} • v${project.versionNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${project.outputLanguage} • ${DeviceUtils.formatTimestamp(project.updatedAtMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onExport,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("export_project_${project.id}")
            ) {
                Icon(Icons.Outlined.IosShare, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export SEO Pack", style = MaterialTheme.typography.labelMedium)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (project.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favorite Project",
                        tint = if (project.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDuplicate) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Duplicate Project",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete Project",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyProjectsState(
    message: String,
    onOpenStudio: () -> Unit
) {
    MinesafCard(contentPadding = 28.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "Your SEO Workspace Is Ready",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(2.dp))
            MinesafGradientButton(
                text = "Create in Studio",
                leadingIcon = Icons.Outlined.AutoAwesome,
                height = 48.dp,
                onClick = onOpenStudio,
                modifier = Modifier.testTag("empty_projects_open_studio_button")
            )
        }
    }
}

@Composable
private fun ProjectMiniStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val isDark = LocalMinesafDarkTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.65f else 0.78f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
