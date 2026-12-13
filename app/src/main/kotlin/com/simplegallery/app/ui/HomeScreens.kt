package com.simplegallery.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.simplegallery.app.data.Album
import com.simplegallery.app.data.Media
import com.simplegallery.app.data.Thumbnail

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    tab: HomeTab,
    onTabChange: (HomeTab) -> Unit,
    media: List<Media>?,
    albums: List<Album>,
    columns: Int,
    onCycleColumns: () -> Unit,
    partialAccess: Boolean,
    onManageAccess: () -> Unit,
    photosGridState: LazyGridState,
    albumsGridState: LazyGridState,
    onOpenMedia: (Media) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    selection: SelectionActions,
    onOpenTrash: () -> Unit,
    onImportFromPhotos: () -> Unit,
    onImportFromFiles: () -> Unit,
    /** Opens the "Media management" setting; null hides the entry (already granted, or Android 11). */
    onSkipConfirmations: (() -> Unit)?,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            if (selection.active && tab == HomeTab.PHOTOS) {
                SelectionTopBar(selection, visibleCount = media.orEmpty().size)
                return@Scaffold
            }
            TopAppBar(
                title = { Text(if (tab == HomeTab.PHOTOS) "Photos" else "Albums") },
                actions = {
                    if (tab == HomeTab.PHOTOS) {
                        IconButton(onClick = onCycleColumns) {
                            Icon(Icons.Outlined.GridView, contentDescription = "Change grid size")
                        }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Import from Google Photos") },
                                leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
                                onClick = { menuOpen = false; onImportFromPhotos() },
                            )
                            DropdownMenuItem(
                                text = { Text("Import from Drive or OneDrive") },
                                leadingIcon = { Icon(Icons.Outlined.CloudDownload, contentDescription = null) },
                                onClick = { menuOpen = false; onImportFromFiles() },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Trash") },
                                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                                onClick = { menuOpen = false; onOpenTrash() },
                            )
                            if (onSkipConfirmations != null) {
                                DropdownMenuItem(
                                    text = { Text("Skip confirmation prompts…") },
                                    leadingIcon = { Icon(Icons.Outlined.DoneAll, contentDescription = null) },
                                    onClick = { menuOpen = false; onSkipConfirmations() },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == HomeTab.PHOTOS,
                    onClick = { onTabChange(HomeTab.PHOTOS) },
                    icon = {
                        Icon(
                            if (tab == HomeTab.PHOTOS) Icons.Filled.PhotoLibrary else Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                        )
                    },
                    label = { Text("Photos") },
                )
                NavigationBarItem(
                    selected = tab == HomeTab.ALBUMS,
                    onClick = { onTabChange(HomeTab.ALBUMS) },
                    icon = {
                        Icon(
                            if (tab == HomeTab.ALBUMS) Icons.Filled.Collections else Icons.Outlined.Collections,
                            contentDescription = null,
                        )
                    },
                    label = { Text("Albums") },
                )
            }
        },
    ) { padding ->
        when {
            media == null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }
            media.isEmpty() && !partialAccess -> EmptyState(Modifier.padding(padding))
            tab == HomeTab.PHOTOS -> MediaGrid(
                items = media,
                columns = columns,
                state = photosGridState,
                onOpen = onOpenMedia,
                contentPadding = padding,
                selection = selection,
                header = if (partialAccess) {
                    {
                        item(key = "partial-access", span = { GridItemSpan(maxLineSpan) }) {
                            PartialAccessBanner(onManageAccess)
                        }
                    }
                } else {
                    null
                },
            )
            else -> AlbumsGrid(albums, albumsGridState, onOpenAlbum, padding)
        }
    }
}

@Composable
private fun PartialAccessBanner(onManage: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(8.dp)) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "You've allowed access to selected photos only.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onManage) { Text("Manage") }
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), Alignment.Center) {
        Text(
            "No photos or videos yet",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AlbumsGrid(
    albums: List<Album>,
    state: LazyGridState,
    onOpen: (Album) -> Unit,
    padding: PaddingValues,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        state = state,
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 8.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(albums, key = { it.bucketId }) { album ->
            Column(Modifier.clickable { onOpen(album) }) {
                AsyncImage(
                    model = Thumbnail(album.cover.uri),
                    contentDescription = album.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Text(
                    album.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    album.count.toString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumScreen(
    name: String,
    items: List<Media>,
    columns: Int,
    gridState: LazyGridState,
    onCycleColumns: () -> Unit,
    onBack: () -> Unit,
    onOpenMedia: (Media) -> Unit,
    selection: SelectionActions,
) {
    Scaffold(
        topBar = {
            if (selection.active) {
                SelectionTopBar(selection, visibleCount = items.size)
                return@Scaffold
            }
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${items.size} items",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onCycleColumns) {
                        Icon(Icons.Outlined.GridView, contentDescription = "Change grid size")
                    }
                },
            )
        },
    ) { padding ->
        if (items.isEmpty()) {
            EmptyState(Modifier.padding(padding))
        } else {
            MediaGrid(
                items = items,
                columns = columns,
                state = gridState,
                onOpen = onOpenMedia,
                contentPadding = padding,
                selection = selection,
            )
        }
    }
}
