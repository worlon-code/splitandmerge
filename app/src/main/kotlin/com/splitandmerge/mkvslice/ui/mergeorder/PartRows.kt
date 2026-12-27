package com.splitandmerge.mkvslice.ui.mergeorder

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.RowDivider
import com.splitandmerge.mkvslice.ui.components.Tag
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook

/**
 * The parts in the order they are joined. The handle of a row drags it, and a tap on the handle opens
 * a menu that moves it by one place. With [isOrderFixed], the parts know their own place.
 */
@Composable
internal fun PartRows(parts: List<MergePart>, isOrderFixed: Boolean, onMove: (from: Int, to: Int) -> Unit, onRemove: (id: String) -> Unit) {
    // The list as it looks while a row is dragged. It is stored once the row is let go.
    var shown by remember(parts) { mutableStateOf(parts) }
    var draggedId by remember(parts) { mutableStateOf<String?>(null) }
    var offset by remember(parts) { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<String, Int>() }
    val gap = with(LocalDensity.current) { GAP.toPx() }
    val stored by rememberUpdatedState(parts)

    fun drag(id: String, by: Float) {
        if (draggedId != id) return
        offset += by
        while (true) {
            val at = shown.indexOfFirst { it.id == id }
            val step = if (offset > 0) 1 else -1
            val next = shown.getOrNull(at + step) ?: return
            val room = (heights[next.id] ?: return) + gap
            if (offset * step < room / 2) return
            shown = shown.toMutableList().apply { add(at + step, removeAt(at)) }
            offset -= room * step
        }
    }

    fun drop(id: String) {
        if (draggedId != id) return
        val from = stored.indexOfFirst { it.id == id }
        val to = shown.indexOfFirst { it.id == id }
        draggedId = null
        offset = 0f
        if (from >= 0 && to >= 0 && from != to) onMove(from, to)
    }

    Column(verticalArrangement = Arrangement.spacedBy(GAP), modifier = Modifier.fillMaxWidth()) {
        shown.forEachIndexed { index, part ->
            key(part.id) {
                val isDragged = draggedId == part.id
                PartRow(
                    part = part,
                    number = index + 1,
                    total = shown.size,
                    isOrderFixed = isOrderFixed,
                    onUp = { onMove(index, index - 1) }.takeIf { index > 0 },
                    onDown = { onMove(index, index + 1) }.takeIf { index < shown.lastIndex },
                    onRemove = { onRemove(part.id) },
                    handle = Modifier.draggable(
                        state = rememberDraggableState { drag(part.id, it) },
                        orientation = Orientation.Vertical,
                        onDragStarted = { draggedId = part.id },
                        onDragStopped = { drop(part.id) }
                    ),
                    modifier = Modifier
                        .onSizeChanged { heights[part.id] = it.height }
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragged) offset else 0f
                            alpha = if (isDragged) 0.92f else 1f
                        }
                )
            }
        }
    }
}

private val GAP = 8.dp

@Composable
private fun PartRow(
    part: MergePart,
    number: Int,
    total: Int,
    isOrderFixed: Boolean,
    onUp: (() -> Unit)?,
    onDown: (() -> Unit)?,
    onRemove: () -> Unit,
    handle: Modifier,
    modifier: Modifier
) {
    val isWrong = part.errorDetails != null
    val row: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                PartName(part.name)
                Text(
                    text = part.errorDetails ?: partFacts(part),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isWrong) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isOrderFixed) Tag("$number of $total", Tone.MAIN) else if (total > 1) MoveHandle(part.name, onUp, onDown, handle)
            IconButton(onClick = onRemove) { Icon(Icons.Default.Close, contentDescription = "Remove ${part.name}") }
        }
    }
    if (LocalAppLook.current == AppLook.AMBER && !isWrong) {
        Column(modifier.background(MaterialTheme.colorScheme.background)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.height(IntrinsicSize.Min).padding(bottom = 8.dp)
            ) {
                Box(Modifier.width(3.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                row()
            }
            RowDivider()
        }
    } else {
        AppCard(modifier = modifier, tone = if (isWrong) Tone.ERROR else Tone.PLAIN, padding = PaddingValues(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberDot(number)
                row()
            }
        }
    }
}

@Composable
private fun NumberDot(number: Int) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)) {
        Text("$number", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelMedium)
    }
}

/** The file's name, with the word that says which part it is standing out. */
@Composable
private fun PartName(name: String) {
    val short = shortMiddle(name)
    val word = partWordIn(short)
    val mark = SpanStyle(
        fontWeight = FontWeight.Bold,
        background = MaterialTheme.colorScheme.primaryContainer,
        color = MaterialTheme.colorScheme.onPrimaryContainer
    )
    Text(
        text = buildAnnotatedString {
            append(short)
            if (word != null) addStyle(mark, word.first, word.last + 1)
        },
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        maxLines = 3,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun MoveHandle(name: String, onUp: (() -> Unit)?, onDown: (() -> Unit)?, handle: Modifier) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isOpen = true }, modifier = handle) {
            Icon(Icons.Default.DragHandle, contentDescription = "Move $name")
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuItem(text = { Text("Move up") }, enabled = onUp != null, onClick = { isOpen = false; onUp?.invoke() })
            DropdownMenuItem(text = { Text("Move down") }, enabled = onDown != null, onClick = { isOpen = false; onDown?.invoke() })
        }
    }
}
