package com.simplegallery.app.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.simplegallery.app.data.Media

/** Everything a grid screen needs to show and act on a multi-selection. */
class SelectionActions(
    val selection: Set<Long>,
    val onChange: (ids: Collection<Long>, selected: Boolean) -> Unit,
    val onClear: () -> Unit,
    val onSelectAll: () -> Unit,
    val onShare: () -> Unit,
    val onUpload: (CloudService) -> Unit,
    /** True when every selected item is already a favorite, so the heart button removes them. */
    val allFavorite: Boolean,
    val onFavorite: () -> Unit,
    val onDelete: () -> Unit,
) {
    val active: Boolean get() = selection.isNotEmpty()
}

@Composable
fun SelectionTopBar(actions: SelectionActions, visibleCount: Int) {
    var uploadMenu by remember { mutableStateOf(false) }
    SelectionBar(count = actions.selection.size, onClear = actions.onClear) {
        if (actions.selection.size < visibleCount) {
            IconButton(onClick = actions.onSelectAll) {
                Icon(Icons.Outlined.SelectAll, contentDescription = "Select all")
            }
        }
        IconButton(onClick = actions.onShare) {
            Icon(Icons.Outlined.Share, contentDescription = "Share")
        }
        IconButton(onClick = actions.onFavorite) {
            Icon(
                if (actions.allFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = if (actions.allFavorite) "Remove from favorites" else "Add to favorites",
            )
        }
        Box {
            IconButton(onClick = { uploadMenu = true }) {
                Icon(Icons.Outlined.CloudUpload, contentDescription = "Upload to cloud")
            }
            CloudUploadMenu(uploadMenu, onDismiss = { uploadMenu = false }, onPick = actions.onUpload)
        }
        IconButton(onClick = actions.onDelete) {
            Icon(Icons.Outlined.Delete, contentDescription = "Move to trash")
        }
    }
}

/** Top bar shown while items are selected: a clear button, "N selected", then [actions]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionBar(count: Int, onClear: () -> Unit, actions: @Composable RowScope.() -> Unit) {
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.Close, contentDescription = "Clear selection")
            }
        },
        title = { Text("$count selected") },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            navigationIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            actionIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    )
}

/** Opens the system share sheet for one or many items, granting read access to each. */
fun shareMedia(context: Context, items: List<Media>) {
    if (items.isEmpty()) return
    context.startActivity(Intent.createChooser(buildShareIntent(items), null))
}

/** ACTION_SEND(_MULTIPLE) for [items] with read access granted to the receiving app. */
fun buildShareIntent(items: List<Media>): Intent {
    val uris = items.map { it.uri }
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    }
    intent.type = shareMimeType(items)
    // The read grant travels with ClipData, which must list every URI for multi-shares.
    intent.clipData = ClipData.newRawUri(null, uris[0]).apply {
        uris.drop(1).forEach { addItem(ClipData.Item(it)) }
    }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return intent
}

// The narrowest MIME type covering every item: "image/jpeg", "image/<any>", or "<any>/<any>" for a photo+video mix.
private fun shareMimeType(items: List<Media>): String {
    val types = items.map { it.mimeType.ifBlank { if (it.isVideo) "video/*" else "image/*" } }.distinct()
    if (types.size == 1) return types[0]
    val families = types.map { it.substringBefore('/') }.distinct()
    return if (families.size == 1) "${families[0]}/*" else "*/*"
}
