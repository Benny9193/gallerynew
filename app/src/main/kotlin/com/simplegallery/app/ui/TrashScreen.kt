package com.simplegallery.app.ui

import android.app.Activity
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.simplegallery.app.data.Media
import kotlin.math.ceil

/**
 * Items in the system trash. Android empties it itself 30 days after an item was trashed.
 * Every tap selects (trashed items cannot be opened); restore and permanent delete each go
 * through Android's own confirmation dialog.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    items: List<Media>?,
    columns: Int,
    selection: Set<Long>,
    onSelectionChange: (ids: Collection<Long>, selected: Boolean) -> Unit,
    onClearSelection: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val gridState = rememberLazyGridState()

    // How many items the pending system dialog covers, for the confirmation toast.
    val pendingCount = remember { intArrayOf(0) }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            val n = pendingCount[0]
            Toast.makeText(context, if (n == 1) "Restored" else "Restored $n items", Toast.LENGTH_SHORT).show()
            onClearSelection()
        }
    }
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            val n = pendingCount[0]
            Toast.makeText(context, if (n == 1) "Deleted forever" else "Deleted $n items forever", Toast.LENGTH_SHORT).show()
            onClearSelection()
        }
    }

    fun restore(targets: List<Media>) {
        if (targets.isEmpty()) return
        pendingCount[0] = targets.size
        val request = MediaStore.createTrashRequest(context.contentResolver, targets.map { it.uri }, false)
        restoreLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
    }

    fun deleteForever(targets: List<Media>) {
        if (targets.isEmpty()) return
        pendingCount[0] = targets.size
        val request = MediaStore.createDeleteRequest(context.contentResolver, targets.map { it.uri })
        deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
    }

    val all = items.orEmpty()
    val selected = remember(all, selection) { all.filter { it.id in selection } }

    Scaffold(
        topBar = {
            if (selection.isNotEmpty()) {
                SelectionBar(count = selection.size, onClear = onClearSelection) {
                    if (selection.size < all.size) {
                        IconButton(onClick = { onSelectionChange(all.map { it.id }, true) }) {
                            Icon(Icons.Outlined.SelectAll, contentDescription = "Select all")
                        }
                    }
                    IconButton(onClick = { restore(selected) }) {
                        Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore")
                    }
                    IconButton(onClick = { deleteForever(selected) }) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete forever")
                    }
                }
            } else {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = { Text("Trash") },
                    actions = {
                        if (all.isNotEmpty()) {
                            TextButton(onClick = { deleteForever(all) }) { Text("Empty trash") }
                        }
                    },
                )
            }
        },
    ) { padding ->
        when {
            items == null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }
            items.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(padding).padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Trash is empty", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                Text(
                    "Deleted photos and videos stay here for 30 days.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                state = gridState,
                contentPadding = padding,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item(key = "info", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "Items are deleted forever 30 days after you trash them. Tap to select, then restore or delete.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
                items(items, key = { it.id }) { media ->
                    val isSelected = media.id in selection
                    Box {
                        MediaTile(
                            media = media,
                            selected = isSelected,
                            selectionMode = true,
                            onClick = { onSelectionChange(listOf(media.id), !isSelected) },
                            onLongClick = { onSelectionChange(listOf(media.id), !isSelected) },
                        )
                        Text(
                            daysLeftLabel(media.expiresMillis),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(4.dp)
                                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun daysLeftLabel(expiresMillis: Long): String {
    if (expiresMillis <= 0) return ""
    val days = ceil((expiresMillis - System.currentTimeMillis()) / 86_400_000.0).toInt().coerceAtLeast(0)
    return when (days) {
        0 -> "Today"
        1 -> "1 day"
        else -> "$days days"
    }
}
