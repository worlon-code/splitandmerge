package com.splitandmerge.mkvslice.ui.result

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.DetailsCard
import com.splitandmerge.mkvslice.ui.components.FactRow
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.PieceBlocks
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.StatsCard
import com.splitandmerge.mkvslice.ui.components.openFolder
import com.splitandmerge.mkvslice.ui.components.playVideo
import com.splitandmerge.mkvslice.ui.components.shareVideo
import com.splitandmerge.mkvslice.ui.filedetails.clock
import com.splitandmerge.mkvslice.ui.progress.PieceState
import com.splitandmerge.mkvslice.util.format.folderPathFromAddress
import com.splitandmerge.mkvslice.util.format.formatFileSize

/** The new video of a merge, or of a re-encoding for smooth seeking. */
@Composable
fun MergeResultScreen(
    viewModel: MergeResultViewModel,
    onNavigateHome: () -> Unit,
    isTablet: Boolean = false
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS

    Scaffold(
        topBar = { AppTopBar(if (state.isSmooth) "Smooth seeking done" else "Merge done", onBack = onNavigateHome, isClose = true) }
    ) { padding ->
        val error = state.error
        when {
            state.isLoading -> ResultLoading(padding)
            error != null -> ResultError(padding, error, onNavigateHome)
            else -> ResultPage(
                isTablet = isTablet,
                padding = padding,
                summary = {
                    if (isBlocks) {
                        StatsCard(mergeStats(state)) {
                            if (state.partCount > 0 && !state.isSmooth) PieceBlocks((1..state.partCount).map { "$it" to PieceState.DONE })
                        }
                        Text(mergeText(state), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        DoneCard(if (state.isSmooth) "New copy ready" else "Joined without loss", mergeText(state))
                    }
                },
                list = {
                    AppCard(spacing = 0) {
                        ListRow(
                            title = state.outputFilename,
                            subtitle = if (isBlocks) null else {
                                "${formatFileSize(state.outputSizeBytes)} · ${clock(state.durationSeconds)}"
                            },
                            lead = { LeadIcon(Icons.Default.Videocam) },
                            maxTitleLines = 3
                        )
                        mergeFacts(state).forEach { (name, value) -> FactRow(name, value) }
                    }
                    DetailsCard(state.details)
                    if (folderPathFromAddress(state.outputUri, isFile = true).isNotEmpty()) {
                        SideButton(
                            "Open folder", { openFolder(context, state.outputUri, isFile = true) }, Modifier.fillMaxWidth(), Icons.Default.Folder
                        )
                    }
                },
                buttons = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SideButton("Share", { shareVideo(context, state.outputUri) }, Modifier.weight(1f), Icons.Default.Share)
                        MainButton("Play", { playVideo(context, state.outputUri) }, Modifier.weight(1f), Icons.Default.PlayArrow)
                    }
                }
            )
        }
    }
}

private fun mergeText(state: MergeResultUiState) = when {
    state.isSmooth -> "Only the picture is new. Your original is unchanged."
    state.partCount > 1 -> "All ${state.partCount} parts"
    else -> "All the parts you picked"
}

private fun mergeStats(state: MergeResultUiState): List<Pair<String, String>> = listOfNotNull(
    clock(state.durationSeconds) to "length",
    formatFileSize(state.outputSizeBytes) to "size",
    if (state.isSmooth) state.longestJumpSeconds?.let { "%.1f s".format(it) to "longest jump" } else clock(state.timeTakenMs / 1000.0) to "taken"
)

/** The rows about the new video. What it was made for comes first, so that no one has to scroll for it. */
internal fun mergeFacts(state: MergeResultUiState): List<Pair<String, String>> = listOfNotNull(
    state.longestJumpSeconds?.let { "Jumps" to "At most %.1f seconds apart".format(it) },
    "Audio" to tracks(state.audioTracks),
    "Subtitles" to tracks(state.subtitleTracks),
    if (state.chapterCount > 0) "Chapters" to "${state.chapterCount}" else null,
    if (state.attachmentCount > 0) "Attachments" to "${state.attachmentCount}" else null,
    "Container" to if (state.outputFilename.endsWith(".mp4", ignoreCase = true)) "MP4" else "MKV",
    folderPathFromAddress(state.outputUri, isFile = true).takeIf { it.isNotEmpty() }?.let { "Saved in" to it },
    // Several videos wait for each other, and this counts that too
    if (state.isSmooth) null else "Time taken" to timeTaken(state.timeTakenMs)
)

private fun tracks(count: Int) = when (count) {
    0 -> "None"
    1 -> "1 track"
    else -> "$count tracks"
}

internal fun timeTaken(millis: Long): String {
    val seconds = millis / 1000
    return if (seconds >= 60) "${seconds / 60} min ${seconds % 60} s" else "$seconds s"
}
