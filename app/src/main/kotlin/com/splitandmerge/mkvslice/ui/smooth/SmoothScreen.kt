package com.splitandmerge.mkvslice.ui.smooth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.smooth.SmoothSize
import com.splitandmerge.mkvslice.domain.smooth.SmoothTime
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.FolderValidationDialog
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.Note
import com.splitandmerge.mkvslice.ui.components.OutputFolderCard
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.Segments
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.components.StatsCard
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.util.format.formatFileSize

/** Re-encodes one or several videos, so that a player can jump anywhere in them at once. */
@Composable
fun SmoothScreen(
    viewModel: SmoothViewModel,
    onBack: () -> Unit,
    onStarted: () -> Unit,
    isTablet: Boolean = false
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(state.isStarted) { if (state.isStarted) onStarted() }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) viewModel.addVideos(uris)
    }
    val videoFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.addFolder(uri)
    }
    val outputFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.updateOutputFolder(uri.toString())
    }
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS
    val hasVideos = state.videos.isNotEmpty()

    val videos: @Composable () -> Unit = {
        About()
        if (isBlocks) JumpLegend(withExample = !hasVideos)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Some apps don't know the type of rarer formats and call them just a file
            SideButton("Add videos", { videoPicker.launch(arrayOf("video/*", "application/octet-stream")) }, Modifier.weight(1f), Icons.Default.Add)
            SideButton("Add folder", { videoFolderPicker.launch(null) }, Modifier.weight(1f), Icons.Default.Folder)
        }
        state.folderNotice?.let { Note(it) }
        for (video in state.videos) {
            key(video.uri) {
                VideoRow(video, onChoose = { viewModel.choose(video.uri, it) }, onRemove = { viewModel.remove(video.uri) })
            }
        }
    }
    val choices: @Composable () -> Unit = {
        if (hasVideos) {
            SizeChoice(state.size, viewModel::updateSize)
            OutputFolderCard(state.outputFolder) { outputFolderPicker.launch(null) }
        }
    }
    val work: @Composable () -> Unit = {
        if (state.chosen.isNotEmpty()) {
            StatsCard(listOf("≈ " + shortTime(state) to "on this device", "≈ " + formatFileSize(newBytes(state)) to if (state.chosen.size == 1) "new file" else "new files")) {
                Text(WORK_HINT, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    val start: @Composable () -> Unit = {
        MainButton(startButtonText(state), { viewModel.start() }, Modifier.fillMaxWidth(), Icons.Default.FastForward, enabled = state.canStart)
    }

    Scaffold(
        topBar = { AppTopBar("Smooth seeking", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (isTablet && hasVideos) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(padding).fillMaxSize()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, bottom = 16.dp)
                ) { videos() }
                SidePane(Modifier.weight(1f)) {
                    PageWithButton(margin = 0.dp, button = { start() }) {
                        choices()
                        work()
                    }
                }
            }
        } else {
            PageWithButton(
                Modifier.padding(padding),
                button = {
                    if (!isBlocks && state.chosen.isNotEmpty()) {
                        Text(workText(state), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    start()
                }
            ) {
                videos()
                choices()
                if (isBlocks) work()
            }
        }
    }

    if (state.warnings.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = viewModel::dismissProblem,
            title = { Text("Before you start") },
            text = { Text(state.warnings.joinToString("\n\n")) },
            confirmButton = { TextButton(onClick = { viewModel.start(anyway = true) }) { Text("Start anyway") } },
            dismissButton = { TextButton(onClick = viewModel::dismissProblem) { Text("Cancel") } }
        )
    }
    FolderValidationDialog(
        validation = state.folderProblem,
        onPickAgain = {
            viewModel.dismissProblem()
            outputFolderPicker.launch(null)
        },
        onDismiss = viewModel::dismissProblem
    )
}

/** What this page does. The rest of it opens with a tap, so that the videos stay in view. */
@Composable
private fun About() {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    Column {
        Note(
            title = "Makes a new copy that jumps at once",
            text = if (isOpen) {
                "Some videos take long to go on after you jump in them. This makes a new copy that goes on " +
                    "at once. The picture is encoded again, which takes time and costs a little quality. " +
                    "The sound and subtitles stay the same, and your original video is not changed. " +
                    "The copy of an AV1 video is H.264 or HEVC."
            } else {
                "Only the picture is encoded again. Your original stays as it is."
            },
            tone = Tone.STRONG
        )
        QuietButton(if (isOpen) "Show less" else "Learn more", { isOpen = !isOpen })
    }
}

@Composable
private fun JumpLegend(withExample: Boolean) {
    if (withExample) AppCard { JumpMarks(gapSeconds = 15.0, now = "A slow video") }
    Text("Each mark is a place a player can jump to.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SizeChoice(size: SmoothSize, onChange: (SmoothSize) -> Unit) {
    val sizes = listOf(SmoothSize.SMALLER to "Smaller", SmoothSize.SAME to "Same size", SmoothSize.BETTER to "Better")
    SectionTitle("New picture")
    Segments(sizes.map { it.second }, sizes.indexOfFirst { it.first == size }, { onChange(sizes[it].first) })
    Text(sizeText(size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

internal fun videoText(video: VideoToSmooth): String = when (video.need) {
    SmoothNeed.UNKNOWN -> "Looking at the video…"
    SmoothNeed.NEEDED -> "Jumps up to %.0f s apart · ".format(video.gapSeconds) + formatFileSize(video.sizeBytes)
    SmoothNeed.SMOOTH -> "Jumps at most %.1f s apart · ".format(video.gapSeconds) + formatFileSize(video.sizeBytes)
    SmoothNeed.IMPOSSIBLE -> video.problem
}

internal fun sizeText(size: SmoothSize): String = when (size) {
    SmoothSize.SMALLER -> "The new file is about a third smaller. You may see it in fast scenes."
    SmoothSize.SAME -> "The new file is about as large as the original. You will hardly see a difference."
    SmoothSize.BETTER -> "The new file is about half as large again, to keep as much of the picture as possible."
}

private const val WORK_HINT = "It goes on when you open another app. Leave its small window open then, so it stays fast. " +
    "Keep the phone charging. It can get warm."

internal fun workText(state: SmoothState): String =
    "This phone needs ${SmoothTime.text(state.chosen.sumOf { it.workSeconds })} for this, and the new files take about " +
        "${formatFileSize(newBytes(state))}. $WORK_HINT"

/** "42 minutes", without the "about" of the full sentence. */
private fun shortTime(state: SmoothState): String =
    SmoothTime.text(state.chosen.sumOf { it.workSeconds }).removePrefix("about ").replace("less than a minute", "1 minute").replace("minutes", "min").replace("minute", "min")

internal fun newBytes(state: SmoothState): Long = state.chosen.sumOf { it.resultBytes[state.size] ?: 0L }

internal fun startButtonText(state: SmoothState): String {
    val looked = state.videos.count { it.need != SmoothNeed.UNKNOWN }
    return when {
        state.videos.isEmpty() -> if (state.isScanning) "Looking for videos…" else "Start"
        state.isLooking -> "Looking at the videos… $looked of ${state.videos.size}"
        state.chosen.isEmpty() -> "No video chosen"
        state.chosen.size == 1 -> "Start 1 video"
        else -> "Start ${state.chosen.size} videos"
    }
}
