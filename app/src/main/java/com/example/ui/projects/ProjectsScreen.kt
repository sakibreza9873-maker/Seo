package com.example.ui.projects

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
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
import com.example.ui.components.MinesafKpiItem
import com.example.ui.components.MinesafKpiStrip
import com.example.ui.components.MinesafNativeAdCard
import com.example.ui.components.MinesafStudioTopBar
import com.example.ui.components.MinesafTabSpec
import com.example.ui.components.MinesafUnderlineTabBar
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.viewmodel.MinesafMainViewModel

private enum class ProjectFilter(val label: String) {
    ALL("All Packs"),
    FAVORITES("Favorites"),
    VERSIONS("Versions")
}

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
    var searchExpanded by remember { mutableStateOf(false) }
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

    val favoriteCount = remember(projects) { projects.count { it.favorite } }
    val tabs = remember(projects.size, favoriteCount, versions.size) {
        listOf(
            MinesafTabSpec(ProjectFilter.ALL.name, "All (${projects.size})", "projects_filter_all"),
            MinesafTabSpec(ProjectFilter.FAVORITES.name, "Favorites ($favoriteCount)", "projects_filter_favorites"),
            MinesafTabSpec(ProjectFilter.VERSIONS.name, "Versions (${versions.size})", "projects_filter_versions")
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Crisp YouTube Studio Top Bar with inline search toggle + sync status pill
        MinesafStudioTopBar(
            title = "Projects",
            subtitle = "${projects.size} saved local-first SEO packs",
            actions = {
                IconButton(
                    onClick = {
                        searchExpanded = !searchExpanded
                        if (!searchExpanded) searchQuery = ""
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (searchExpanded) Icons.Outlined.Close else Icons.Outlined.Search,
                        contentDescription = if (searchExpanded) "Close Search" else "Search Projects",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (prefs.cloudSyncEnabled) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        0.75.dp,
                        if (prefs.cloudSyncEnabled) MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (prefs.cloudSyncEnabled) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = if (prefs.cloudSyncEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (prefs.cloudSyncEnabled) "Sync" else "Local",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (prefs.cloudSyncEnabled) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        )

        // Expandable Google-style Search Bar
        AnimatedVisibility(visible = searchExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search SEO projects, scripts, or platforms...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = minesafGlassTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("projects_search_input")
                )
            }
        }

        // Crisp Underline Tab Bar
        MinesafUnderlineTabBar(
            tabs = tabs,
            selectedKey = selectedFilter.name,
            onSelect = { key ->
                ProjectFilter.entries.firstOrNull { it.name == key }?.let { selectedFilter = it }
            }
        )

        // Compact Fluent KPI Strip + Focused List Viewport
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MinesafKpiStrip(
                items = listOf(
                    MinesafKpiItem("SEO Packs", "${projects.size}"),
                    MinesafKpiItem("Favorites", "$favoriteCount", highlight = favoriteCount > 0),
                    MinesafKpiItem("Versions", "${versions.size}")
                )
            )

            if (selectedFilter == ProjectFilter.VERSIONS) {
                if (versions.isEmpty()) {
                    EmptyProjectsState(
                        message = "No version history yet. Generate or refine SEO assets in Studio to track snapshots automatically.",
                        onOpenStudio = onOpenInStudio
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(versions, key = { it.versionId }) { ver ->
                            MinesafCard(contentPadding = 12.dp) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(filteredProjects, key = { _, project -> project.id }) { index, project ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
        contentPadding = 12.dp,
        contentSpacing = 10.dp,
        modifier = Modifier
            .clickable(onClick = onOpen)
            .testTag("project_card_${project.id}")
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = project.projectTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${project.platform} • v${project.versionNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onExport,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("export_project_${project.id}")
            ) {
                Icon(Icons.Outlined.IosShare, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("Export Pack", style = MaterialTheme.typography.labelMedium)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = if (project.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favorite Project",
                        tint = if (project.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onDuplicate, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Duplicate Project",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete Project",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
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
    MinesafCard(contentPadding = 24.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = "Your SEO Workspace Is Ready",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(2.dp))
            MinesafGradientButton(
                text = "Create in Studio",
                leadingIcon = Icons.Outlined.AutoAwesome,
                height = 46.dp,
                onClick = onOpenStudio,
                modifier = Modifier.testTag("empty_projects_open_studio_button")
            )
        }
    }
}
