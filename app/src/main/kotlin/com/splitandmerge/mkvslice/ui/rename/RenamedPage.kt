package com.splitandmerge.mkvslice.ui.rename

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.domain.rename.RenameBatchResult
import com.splitandmerge.mkvslice.domain.rename.RenameResult
import com.splitandmerge.mkvslice.domain.rename.RenameStatus
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.BarRow
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListWithButton
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.Note
import com.splitandmerge.mkvslice.ui.components.ProgressLine
import com.splitandmerge.mkvslice.ui.components.RingWords
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.components.StatsCard
import com.splitandmerge.mkvslice.ui.result.DoneCard

@Composable
internal fun RenamingPage(state: RenameVideosUiState.Processing, onStop: () -> Unit) {
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS
    val part = if (state.total > 0) state.current.toFloat() / state.total else 0f
    ListWithButton(spacing = 0.dp, button = { SideButton("Stop", onStop, Modifier.fillMaxWidth()) }) {
        item {
            Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isBlocks) {
                    StatsCard(listOf("${state.current} / ${state.total}" to "files")) { ProgressLine(part) }
                } else {
                    RingWords((part * 100).toInt(), "Renaming…", "${state.current} of ${state.total} files")
                }
                Text(
                    "If you stop, the files that are already renamed keep their new names.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (isBlocks) items(state.done.asReversed()) { ResultRow(it) }
    }
}

@Composable
internal fun RenamedPage(batch: RenameBatchResult, isTablet: Boolean, onDone: () -> Unit) {
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS
    val spacing = if (isBlocks) 0.dp else 8.dp
    // What may need help comes first
    val results = batch.results.sortedBy {
        when (it.status) {
            is RenameStatus.Failed -> 0
            is RenameStatus.Success -> 2
            else -> 1
        }
    }
    val done: @Composable () -> Unit = { MainButton("Done", onDone, Modifier.fillMaxWidth()) }
    val figures: @Composable () -> Unit = {
        Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Figures(batch, isBlocks)
            if (batch.successCount > 0) {
                Text(
                    "The old names stay in this list, in case you want one back.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    val rows: LazyListScope.() -> Unit = { items(results) { ResultRow(it) } }

    if (isTablet && !isBlocks) {
        Row(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.weight(1.15f).padding(horizontal = 16.dp)) { figures() }
            SidePane(Modifier.weight(1f)) { ListWithButton(margin = 0.dp, spacing = spacing, button = { done() }, list = rows) }
        }
    } else {
        ListWithButton(spacing = spacing, button = { done() }) {
            item { figures() }
            rows()
        }
    }
}

@Composable
private fun Figures(batch: RenameBatchResult, isBlocks: Boolean) {
    val leftOut = batch.skippedCount + batch.excludedCount
    if (isBlocks) {
        StatsCard(
            listOfNotNull(
                "${batch.successCount}" to "renamed",
                "${batch.failedCount}" to "failed",
                if (leftOut > 0) "$leftOut" to "left out" else null
            )
        )
        return
    }
    val title = "${batch.successCount} renamed" + if (batch.failedCount + leftOut > 0) ", ${batch.failedCount + leftOut} not" else ""
    val counts = "${batch.failedCount} failed" + if (leftOut > 0) " · $leftOut left out" else ""
    if (batch.failedCount + leftOut == 0) DoneCard(title, counts) else Note("$counts. Those files keep their old names.", title = title)
}

@Composable
private fun ResultRow(result: RenameResult) {
    val problem = problemOf(result.status)
    val hasFailed = result.status is RenameStatus.Failed
    val icon = if (problem == null) Icons.Default.CheckCircle else if (hasFailed) Icons.Default.Warning else Icons.Default.Info
    val color = if (hasFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val words: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            Text(
                if (problem == null) result.newName else result.oldName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                problem ?: "was ${result.oldName}",
                style = MaterialTheme.typography.bodySmall,
                color = if (hasFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (LocalAppLook.current == AppLook.BLOCKS) {
        BarRow(barColor = color) {
            words(Modifier.weight(1f))
            Icon(icon, contentDescription = null, tint = color)
        }
    } else {
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LeadIcon(icon, tint = color)
                words(Modifier.weight(1f))
            }
        }
    }
}
