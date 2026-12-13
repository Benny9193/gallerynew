package com.simplegallery.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.simplegallery.app.data.Media
import com.simplegallery.app.data.Thumbnail
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

private sealed interface GridEntry {
    val key: Any

    /** A month header; [ids] are the items under it, for "select the whole month". */
    data class Header(val label: String, val month: YearMonth, val ids: List<Long>) : GridEntry {
        override val key: Any get() = "header-$month"
    }

    data class Item(val media: Media) : GridEntry {
        override val key: Any get() = media.id
    }
}

/** Inserts a "Month Year" header wherever the month changes. [items] must be newest first. */
private fun buildEntries(items: List<Media>): List<GridEntry> {
    val zone = ZoneId.systemDefault()
    fun monthOf(media: Media) = YearMonth.from(Instant.ofEpochMilli(media.dateMillis).atZone(zone))

    val entries = ArrayList<GridEntry>(items.size + 24)
    var start = 0
    while (start < items.size) {
        val month = monthOf(items[start])
        var end = start + 1
        while (end < items.size && monthOf(items[end]) == month) end++
        val run = items.subList(start, end)
        entries += GridEntry.Header(formatMonth(items[start].dateMillis), month, run.map { it.id })
        run.mapTo(entries) { GridEntry.Item(it) }
        start = end
    }
    return entries
}

/**
 * Month-grouped grid. With [selection] set, long-press starts selecting, taps toggle items
 * while a selection exists, and each month header gets a select-all toggle.
 */
@Composable
fun MediaGrid(
    items: List<Media>,
    columns: Int,
    state: LazyGridState,
    onOpen: (Media) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    selection: SelectionActions? = null,
    header: (LazyGridScope.() -> Unit)? = null,
) {
    val entries = remember(items) { buildEntries(items) }
    val haptics = LocalHapticFeedback.current
    val selectedIds = selection?.selection.orEmpty()
    val selecting = selectedIds.isNotEmpty()

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = state,
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        header?.invoke(this)
        items(
            items = entries,
            key = { it.key },
            span = { if (it is GridEntry.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            contentType = { if (it is GridEntry.Header) 0 else 1 },
        ) { entry ->
            when (entry) {
                is GridEntry.Header -> MonthHeader(
                    label = entry.label,
                    showToggle = selecting,
                    allSelected = selecting && entry.ids.all { it in selectedIds },
                    onToggle = { all -> selection?.onChange?.invoke(entry.ids, all) },
                )
                is GridEntry.Item -> {
                    val media = entry.media
                    val isSelected = media.id in selectedIds
                    MediaTile(
                        media = media,
                        selected = isSelected,
                        selectionMode = selecting,
                        onClick = {
                            if (selecting) selection?.onChange?.invoke(listOf(media.id), !isSelected) else onOpen(media)
                        },
                        onLongClick = if (selection == null) {
                            null
                        } else {
                            {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                selection.onChange(listOf(media.id), true)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthHeader(label: String, showToggle: Boolean, allSelected: Boolean, onToggle: (selectAll: Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 12.dp, top = 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        if (showToggle) {
            IconButton(onClick = { onToggle(!allSelected) }) {
                Icon(
                    if (allSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (allSelected) "Deselect $label" else "Select all of $label",
                    tint = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaTile(
    media: Media,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    // Selected tiles shrink into a rounded card so the selection reads at a glance.
    val inset by animateDpAsState(if (selected) 12.dp else 0.dp, label = "tileInset")
    val corner by animateDpAsState(if (selected) 12.dp else 0.dp, label = "tileCorner")

    Box(
        modifier
            .aspectRatio(1f)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { this.selected = selected },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(inset)
                .clip(RoundedCornerShape(corner))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AsyncImage(
                model = Thumbnail(media.uri),
                contentDescription = media.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (media.isFavorite && !selectionMode) {
                Icon(
                    Icons.Filled.Favorite,
                    contentDescription = "Favorite",
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .size(16.dp),
                )
            }
            if (media.isVideo) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        formatDuration(media.durationMs),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        if (selectionMode) {
            Icon(
                if (selected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .size(24.dp)
                    .background(
                        if (selected) MaterialTheme.colorScheme.surface else Color.Black.copy(alpha = 0.25f),
                        CircleShape,
                    ),
            )
        }
    }
}
