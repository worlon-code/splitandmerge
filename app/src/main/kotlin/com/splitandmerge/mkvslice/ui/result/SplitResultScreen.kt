package com.splitandmerge.mkvslice.ui.result

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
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

@Composable
fun SplitResultScreen(
    jobId: String,
    onMergePartsShortcut: () -> Unit,
    onNavigateHome: () -> Unit,
    viewModel: SplitResultViewModel = hiltViewModel(),
    isTablet: Boolean = false
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS

    Scaffold(
        topBar = {
            AppTopBar("Split done", subtitle = state.baseName.takeIf { it.isNotEmpty() }, onBack = onNavigateHome, isClose = true)
        }
    ) { padding ->
        val error = state.error
        when {
            state.isLoading -> ResultLoading(padding)
            error != null -> ResultError(padding, error, onNavigateHome)
            else -> ResultPage(
                isTablet = isTablet,
                padding = padding,
                summary = {
                    val folder = folderPathFromAddress(state.folder)
                    if (isBlocks) {
                        StatsCard(splitStats(state)) { PieceBlocks(state.outputs.mapIndexed { index, _ -> "${index + 1}" to PieceState.DONE }) }
                        if (folder.isNotEmpty()) {
                            Text("Saved in $folder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        DoneCard(savedText(state.partCount), folder)
                    }
                },
                list = {
                    AppCard(spacing = 0) {
                        state.outputs.forEach { part ->
                            val canPlay = part.uri.isNotEmpty() && part.seconds > 0
                            ListRow(
                                title = part.name,
                                subtitle = partLine(part, isPlaceInVideo = isBlocks),
                                lead = { LeadIcon(Icons.Default.Movie) },
                                // Splits from before the addresses were saved can't be shared from here
                                trailing = if (part.uri.isEmpty()) null else {
                                    {
                                        IconButton(onClick = { shareVideo(context, part.uri) }) {
                                            Icon(Icons.Default.Share, contentDescription = "Share")
                                        }
                                    }
                                },
                                onClick = if (canPlay) ({ playVideo(context, part.uri) }) else null
                            )
                        }
                    }
                    if (state.outputs.any { it.uri.isNotEmpty() && it.seconds > 0 }) {
                        Text("Tap a part to play it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                buttons = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (state.folder.isNotEmpty()) {
                            SideButton("Open folder", { openFolder(context, state.folder) }, Modifier.weight(1f), Icons.Default.Folder)
                        }
                        MainButton("Merge back", onMergePartsShortcut, Modifier.weight(1f), Icons.Default.CallMerge)
                    }
                }
            )
        }
    }
}

internal fun savedText(parts: Int) = "$parts ${if (parts == 1) "part" else "parts"} saved"

/** "0:43:12 · 4.7 GB", or with the place in the whole video, "0:00 to 43:12 · 4.7 GB". */
internal fun partLine(part: OutputFile, isPlaceInVideo: Boolean): String = listOfNotNull(
    when {
        part.seconds <= 0 -> null
        isPlaceInVideo -> "${clock(part.startSeconds)} to ${clock(part.endSeconds)}"
        else -> clock(part.seconds)
    },
    if (part.sizeBytes > 0) formatFileSize(part.sizeBytes) else "Size not known"
).joinToString(" · ")

private fun splitStats(state: SplitResultUiState): List<Pair<String, String>> {
    val bytes = state.outputs.sumOf { it.sizeBytes }
    val seconds = state.outputs.sumOf { it.seconds }
    return listOfNotNull(
        "${state.partCount}" to if (state.partCount == 1) "part" else "parts",
        if (bytes > 0) formatFileSize(bytes) to "total" else null,
        if (seconds > 0) clock(seconds) to "length" else null
    )
}
