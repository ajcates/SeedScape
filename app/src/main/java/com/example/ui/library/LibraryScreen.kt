package com.example.ui.library

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.CollectionEntity
import com.example.data.db.SavedWallpaperEntity
import com.example.engine.model.WallpaperScript
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.SeedscapeViewModel
import java.io.File

private enum class LibraryTab(val label: String) {
    SAVED("Saved"),
    PRESETS("Presets"),
    FAVORITES("Favorites"),
    COLLECTIONS("Collections")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: SeedscapeViewModel,
    onOpenStudio: () -> Unit,
    onOpenStyle: (WallpaperScript) -> Unit
) {
    val savedWallpapers by viewModel.savedWallpapers.collectAsStateWithLifecycle()
    val presets by viewModel.allPresets.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteScriptIds.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val allScripts by viewModel.allScripts.collectAsStateWithLifecycle()
    val thumbnails by viewModel.thumbnails.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(LibraryTab.SAVED) }
    var showCreateCollection by remember { mutableStateOf(false) }
    var selectedCollectionFilter by remember { mutableStateOf<CollectionEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Personal Library", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "${savedWallpapers.size} saved · ${presets.size} presets · ${collections.size} collections",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selectedTab == LibraryTab.COLLECTIONS) {
                FilledTonalIconButton(
                    onClick = { showCreateCollection = true },
                    modifier = Modifier.testTag("create_collection_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create collection")
                }
            }
        }

        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            LibraryTab.entries.forEachIndexed { idx, tab ->
                SegmentedButton(
                    selected = selectedTab == tab,
                    onClick = {
                        selectedTab = tab
                        selectedCollectionFilter = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(idx, LibraryTab.entries.size),
                    label = {
                        Text(
                            tab.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}")
                )
            }
        }

        when (selectedTab) {
            LibraryTab.SAVED -> {
                val itemsToShow = if (selectedCollectionFilter != null) {
                    savedWallpapers.filter { it.collectionId == selectedCollectionFilter!!.id }
                } else savedWallpapers

                if (itemsToShow.isEmpty()) {
                    LibraryEmptyState(
                        icon = Icons.Rounded.PhotoLibrary,
                        title = "No saved creations yet",
                        subtitle = "Customize any wallpaper style in Studio and tap Save to store its seed, parameters, and preview here."
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 164.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(itemsToShow, key = { it.id }) { item ->
                            SavedWallpaperCard(
                                item = item,
                                onOpen = {
                                    if (viewModel.openSavedWallpaperInStudio(item)) onOpenStudio()
                                    else viewModel.emitMessage("Script '${item.scriptId}' is no longer installed")
                                },
                                onDelete = { viewModel.deleteSavedWallpaper(item) }
                            )
                        }
                    }
                }
            }

            LibraryTab.PRESETS -> {
                if (presets.isEmpty()) {
                    LibraryEmptyState(
                        icon = Icons.Rounded.Tune,
                        title = "No parameter presets yet",
                        subtitle = "Save parameter presets from Studio to reuse favorite color palettes and geometry recipes across seeds."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(presets, key = { it.id }) { preset ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        if (viewModel.openPresetInStudio(preset)) onOpenStudio()
                                        else viewModel.emitMessage("Script '${preset.scriptId}' not found")
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(preset.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${preset.scriptId} · v${preset.scriptVersion} · seed ${preset.seed}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deletePreset(preset.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete preset")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LibraryTab.FAVORITES -> {
                val favScripts = remember(allScripts, favorites) {
                    allScripts.filter { it.id in favorites }
                }
                if (favScripts.isEmpty()) {
                    LibraryEmptyState(
                        icon = Icons.Rounded.Favorite,
                        title = "No favorite styles yet",
                        subtitle = "Tap the heart icon on any style in Explore or Studio to bookmark your go-to generators."
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 164.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(favScripts, key = { it.id }) { script ->
                            LaunchedEffect(script.id) { viewModel.requestThumbnail(script) }
                            val thumb = thumbnails[script.id]
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.72f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onOpenStyle(script) }
                            ) {
                                Box(Modifier.fillMaxSize()) {
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb.asImageBitmap(),
                                            contentDescription = script.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .fillMaxWidth()
                                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                                            .padding(12.dp)
                                    ) {
                                        Text(script.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text(script.category, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LibraryTab.COLLECTIONS -> {
                if (collections.isEmpty()) {
                    LibraryEmptyState(
                        icon = Icons.Rounded.CollectionsBookmark,
                        title = "Organize with Collections",
                        subtitle = "Group saved wallpapers into themed collections and use them for automatic scheduled wallpaper rotation.",
                        actionLabel = "New Collection",
                        onAction = { showCreateCollection = true }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(collections, key = { it.id }) { col ->
                            val count = savedWallpapers.count { it.collectionId == col.id }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        selectedCollectionFilter = col
                                        selectedTab = LibraryTab.SAVED
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(col.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            if (col.description.isNotBlank()) "${col.description} · $count items" else "$count wallpapers",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteCollection(col.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete collection")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateCollection) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateCollection = false },
            title = { Text("New Collection") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Collection Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = { TextButton(onClick = { showCreateCollection = false }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        viewModel.createCollection(name, desc)
                        showCreateCollection = false
                    }
                ) { Text("Create") }
            }
        )
    }
}

@Composable
private fun SavedWallpaperCard(
    item: SavedWallpaperEntity,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val bitmap = remember(item.thumbnailPath) {
        if (item.thumbnailPath.isNotBlank() && File(item.thumbnailPath).exists()) {
            BitmapFactory.decodeFile(item.thumbnailPath)
        } else null
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
    ) {
        Box(Modifier.fillMaxSize()) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete saved wallpaper", tint = Color.White)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .padding(12.dp)
            ) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "seed: ${item.seed}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LibraryEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}
