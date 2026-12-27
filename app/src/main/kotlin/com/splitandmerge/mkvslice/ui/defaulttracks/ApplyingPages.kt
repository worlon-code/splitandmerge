package com.splitandmerge.mkvslice.ui.defaulttracks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.BarRow
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListWithButton
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.Note
import com.splitandmerge.mkvslice.ui.components.NoticeBar
import com.splitandmerge.mkvslice.ui.components.PieceBlocks
import com.splitandmerge.mkvslice.ui.components.ProgressLine
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.components.StatsCard
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.ui.progress.PieceState
import com.splitandmerge.mkvslice.ui.result.DoneCard

/** Above this many files a block for each one would be too thin to see. */
private const val MOST_BLOCKS = 40

/** The files that the job works on. */
private fun batchOf(files: List<FileRowState>) = files.filter { it.isChecked && it.isMkv }

// ---------------------------------------------------------------- while the files are changed

@Composable
internal fun ApplyingPage(state: DefaultTracksUiState.Applying, files: List<FileRowState>, onCancel: () -> Unit) {
    val batch = batchOf(files)
    // Until the job runs, the rows still tell what was chosen and not how they ended
    val done = if (state.isWaiting) 0 else batch.count { it.status != "PENDING" }
    val current = if (state.isWaiting) null else batch.firstOrNull { it.status == "PENDING" }
    val percent = (state.progressPct * 100).toInt().coerceIn(0, 100)
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS
    fun pieceOf(file: FileRowState) = when {
        file.uri == current?.uri -> PieceState.RUNNING
        state.isWaiting || file.status == "PENDING" -> PieceState.WAITING
        file.status == "DONE" || file.status == "UNCHANGED" -> PieceState.DONE
        else -> PieceState.FAILED
    }

    ListWithButton(
        spacing = if (isBlocks) 0.dp else 8.dp,
        button = { SideButton("Cancel", onCancel, Modifier.fillMaxWidth()) }
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = if (isBlocks) 8.dp else 0.dp)) {
                if (isBlocks) {
                    StatsCard(listOf("$done / ${batch.size}" to "files", "$percent%" to "done")) {
                        if (batch.size <= MOST_BLOCKS) {
                            PieceBlocks(batch.mapIndexed { index, file -> "${index + 1}" to pieceOf(file) })
                        } else {
                            ProgressLine(state.progressPct)
                        }
                    }
                } else {
                    Text("$done of ${batch.size} · $percent%", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                    ProgressLine(state.progressPct)
                }
                Text(
                    when {
                        state.isWaiting -> "Waiting for its turn"
                        current != null -> "Changing ${current.displayName}"
                        else -> "Finishing…"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "You can leave this screen. The job goes on, and Jobs shows how it ends.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(batch) { file ->
            val piece = pieceOf(file)
            val own = file.applyProgress.coerceIn(0, 100)
            FileLine(
                name = file.displayName,
                text = when (piece) {
                    PieceState.WAITING -> "Waiting"
                    PieceState.RUNNING -> "Changing…"
                    else -> endOf(file)
                },
                piece = piece,
                icon = if (piece == PieceState.DONE && file.status == "UNCHANGED") Icons.Default.Info else iconOf(piece)
            ) {
                if (piece == PieceState.RUNNING && own > 0) {
                    if (isBlocks) Text("$own%", style = MaterialTheme.typography.bodyMedium) else ProgressLine(own / 100f, Modifier.width(64.dp))
                }
            }
        }
    }
}

/** How a file ended, in a word or two. */
private fun endOf(file: FileRowState): String = when (file.status) {
    "DONE" -> "Changed"
    "UNCHANGED" -> "Needed no change"
    else -> stateOf(file).first
}

private fun iconOf(piece: PieceState): ImageVector = when (piece) {
    PieceState.DONE -> Icons.Default.CheckCircle
    PieceState.RUNNING -> Icons.Default.Flag
    PieceState.WAITING -> Icons.Default.HourglassEmpty
    PieceState.FAILED -> Icons.Default.ErrorOutline
}

/** A file of the batch and how far it is, or how it ended. */
@Composable
private fun FileLine(name: String, text: String, piece: PieceState, icon: ImageVector, end: @Composable () -> Unit = {}) {
    val color = if (piece == PieceState.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val words: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            Text(
                name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (LocalAppLook.current == AppLook.BLOCKS) {
        BarRow(barColor = color) {
            words(Modifier.weight(1f))
            end()
        }
    } else {
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LeadIcon(icon, tint = color)
                words(Modifier.weight(1f))
                end()
            }
        }
    }
}

// ---------------------------------------------------------------- how it ended

@Composable
fun ResultsContent(jobId: String, viewModel: DefaultTracksViewModel, onDone: () -> Unit) {
    val files by viewModel.filesList.collectAsState()
    val summary = summarize(files)
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS
    val done: @Composable () -> Unit = { MainButton("Done", onDone, Modifier.fillMaxWidth()) }
    val figures: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = if (isBlocks) 8.dp else 0.dp)) {
            Figures(summary, batchOf(files), isBlocks)
            viewModel.scanNotice?.let { NoticeBar(it) }
        }
    }
    val rows: LazyListScope.() -> Unit = {
        // The files that may need help come first
        items(summary.problems) { FileLine(it.name, it.why, PieceState.FAILED, Icons.Default.ErrorOutline) }
        items(batchOf(files).filter { it.status == "DONE" || it.status == "UNCHANGED" }) { file ->
            val isSame = file.status == "UNCHANGED"
            FileLine(file.displayName, resultText(file), PieceState.DONE, if (isSame) Icons.Default.Info else Icons.Default.CheckCircle)
        }
    }
    val spacing = if (isBlocks) 0.dp else 8.dp

    if (LocalConfiguration.current.screenWidthDp >= 600) {
        Row(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.weight(1.2f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) { figures() }
            SidePane(Modifier.weight(1f)) { ListWithButton(margin = 0.dp, spacing = spacing, button = { done() }, list = rows) }
        }
    } else {
        ListWithButton(spacing = spacing, button = { done() }) {
            item { figures() }
            rows()
        }
    }
}

private fun resultText(file: FileRowState): String {
    val tracks = listOfNotNull(audioWord(file)?.let { "Audio $it" }, subtitleWord(file)?.let { "subtitles $it" }).joinToString(" · ")
    return listOf(if (file.status == "UNCHANGED") "Needed no change" else "", tracks).filter { it.isNotEmpty() }.joinToString(" · ")
}

@Composable
private fun Figures(summary: DefaultTracksSummary, batch: List<FileRowState>, isBlocks: Boolean) {
    val rest = restText(summary)
    if (isBlocks) {
        StatsCard(
            listOfNotNull(
                "${summary.updated}" to "changed",
                "${summary.alreadyRight}" to "same",
                "${summary.failed + summary.skipped}" to if (summary.failed == 0 && summary.skipped > 0) "skipped" else "failed",
                if (summary.needsALook > 0) "${summary.needsALook}" to "to look at" else null
            )
        ) {
            if (batch.size in 1..MOST_BLOCKS) {
                PieceBlocks(
                    batch.mapIndexed { index, file ->
                        "${index + 1}" to when (file.status) {
                            "DONE" -> PieceState.DONE
                            "UNCHANGED" -> PieceState.WAITING
                            else -> PieceState.FAILED
                        }
                    }
                )
            }
        }
        if (rest.isNotEmpty()) {
            Text(rest, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val title = if (summary.updated == 0) "No file was changed" else "${filesWord(summary.updated)} changed"
    if (summary.updated == 0 && summary.problems.isNotEmpty()) {
        Note(rest, title = title, tone = Tone.WARNING)
    } else {
        DoneCard(title, rest)
    }
}
