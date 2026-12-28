package com.splitandmerge.mkvslice.ui.smooth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splitandmerge.mkvslice.domain.smooth.SmoothSize
import com.splitandmerge.mkvslice.domain.smooth.SmoothTime
import com.splitandmerge.mkvslice.ui.components.FolderValidationDialog
import com.splitandmerge.mkvslice.ui.components.OutputFolderCard
import com.splitandmerge.mkvslice.util.format.formatFileSize

/** Re-encodes one or several videos, so that a player can jump anywhere in them at once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmoothScreen(
    viewModel: SmoothViewModel,
    onBack: () -> Unit,
    onStarted: () -> Unit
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Smooth Seeking", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    ) { padding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(16.dp)
        ) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth()
            ) {
                item {
                    Text(
                        text = "Some videos take long to go on after you jump in them. This makes a new copy that goes on " +
                            "at once. The picture is encoded again, which takes time and costs a little quality. " +
                            "The sound and subtitles stay the same, and your original video is not changed. " +
                            "The copy of an AV1 video is H.264 or HEVC. " +
                            "When you open another app meanwhile, a small window stays on the screen. It keeps the work fast.",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Some apps don't know the type of rarer formats and call them just a file
                        OutlinedButton(
                            onClick = { videoPicker.launch(arrayOf("video/*", "application/octet-stream")) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Pick videos", maxLines = 1) }
                        OutlinedButton(onClick = { videoFolderPicker.launch(null) }, modifier = Modifier.weight(1f)) {
                            Text("Pick a folder", maxLines = 1)
                        }
                    }
                }
                state.folderNotice?.let { notice ->
                    item { Text(notice, fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
                }
                if (state.videos.isNotEmpty()) {
                    items(state.videos, key = { it.uri }) { video ->
                        VideoCard(
                            video = video,
                            onChoose = { viewModel.choose(video.uri, it) },
                            onRemove = { viewModel.remove(video.uri) }
                        )
                    }
                    item { SizeChoice(state.size, viewModel::updateSize) }
                    item { OutputFolderCard(state.outputFolder) { outputFolderPicker.launch(null) } }
                }
            }
            if (state.chosen.isNotEmpty()) {
                Text(
                    text = workText(state),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp).widthIn(max = 720.dp).fillMaxWidth()
                )
            }
            Button(
                onClick = { viewModel.start() },
                enabled = state.canStart,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.padding(top = 12.dp).widthIn(max = 720.dp).fillMaxWidth().height(56.dp)
            ) {
                Text(startButtonText(state), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SizeChoice(size: SmoothSize, onChange: (SmoothSize) -> Unit) {
    val sizes = listOf(SmoothSize.SMALLER to "Smaller", SmoothSize.SAME to "Same size", SmoothSize.BETTER to "Better")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("New Picture", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            sizes.forEachIndexed { i, (choice, name) ->
                SegmentedButton(
                    selected = size == choice,
                    onClick = { onChange(choice) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = sizes.size)
                ) { Text(name) }
            }
        }
        Text(sizeText(size), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun VideoCard(video: VideoToSmooth, onChoose: (Boolean) -> Unit, onRemove: () -> Unit) {
    val canChoose = video.need == SmoothNeed.NEEDED || video.need == SmoothNeed.SMOOTH
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .toggleable(video.isChosen, enabled = canChoose, role = Role.Checkbox, onValueChange = onChoose)
                    .padding(start = 16.dp, top = 12.dp, bottom = 12.dp)
            ) {
                if (canChoose) Checkbox(checked = video.isChosen, onCheckedChange = null)
                Column(modifier = Modifier.weight(1f)) {
                    Text(video.filename, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = videoText(video),
                        fontSize = 12.sp,
                        color = if (video.need == SmoothNeed.IMPOSSIBLE) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Close, contentDescription = "Remove ${video.filename}")
            }
        }
    }
}

internal fun videoText(video: VideoToSmooth): String = when (video.need) {
    SmoothNeed.UNKNOWN -> "Looking at the video…"
    SmoothNeed.NEEDED -> "Needs it: jump points are up to %.0f seconds apart. ".format(video.gapSeconds) + formatFileSize(video.sizeBytes)
    SmoothNeed.SMOOTH -> "Already smooth: jump points are at most %.1f seconds apart. ".format(video.gapSeconds) + formatFileSize(video.sizeBytes)
    SmoothNeed.IMPOSSIBLE -> "Left out. ${video.problem}"
}

internal fun sizeText(size: SmoothSize): String = when (size) {
    SmoothSize.SMALLER -> "The new file is about a third smaller. You may see it in fast scenes."
    SmoothSize.SAME -> "The new file is about as large as the original. You will hardly see a difference."
    SmoothSize.BETTER -> "The new file is about half as large again, to keep as much of the picture as possible."
}

internal fun workText(state: SmoothState): String =
    "This phone needs ${SmoothTime.text(state.chosen.sumOf { it.workSeconds })} for this. It goes on in the background. " +
        "Keep the phone charging. It can get warm."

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
