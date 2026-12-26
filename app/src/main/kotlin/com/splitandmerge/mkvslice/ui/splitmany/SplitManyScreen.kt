package com.splitandmerge.mkvslice.ui.splitmany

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.ui.components.FolderValidationDialog
import com.splitandmerge.mkvslice.ui.components.SizeField
import com.splitandmerge.mkvslice.ui.components.rememberFolderName
import com.splitandmerge.mkvslice.util.format.formatFileSize

/** Split several videos with the same settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitManyScreen(
    viewModel: SplitManyViewModel,
    onBack: () -> Unit,
    onStarted: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(state.isStarted) { if (state.isStarted) onStarted() }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.updateOutputFolder(uri.toString())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Split Several Videos", fontWeight = FontWeight.Bold) },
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
                        text = "These settings are for all of the videos. They are split one after the other.",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item { SplitSettings(state, viewModel) }
                item { OutputFolder(state.outputFolder) { folderPicker.launch(null) } }
                item { Text("Videos", fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                items(state.videos, key = { it.uri }) { video ->
                    VideoCard(
                        video = video,
                        parts = state.partsOf(video),
                        onRename = { viewModel.rename(video.uri, it) },
                        onRemove = { viewModel.remove(video.uri) }
                    )
                }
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

    state.notEnoughSpace?.let { space ->
        AlertDialog(
            onDismissRequest = viewModel::dismissProblem,
            title = { Text("Not enough space") },
            text = {
                Text(
                    "All of the parts need about ${formatFileSize(space.needed)}, and ${formatFileSize(space.have)} " +
                        "is free in this folder. Videos that don't fit will fail, and the others still finish."
                )
            },
            confirmButton = { TextButton(onClick = { viewModel.start(anyway = true) }) { Text("Start anyway") } },
            dismissButton = { TextButton(onClick = viewModel::dismissProblem) { Text("Cancel") } }
        )
    }
    FolderValidationDialog(
        validation = state.folderProblem,
        onPickAgain = {
            viewModel.dismissProblem()
            folderPicker.launch(null)
        },
        onDismiss = viewModel::dismissProblem
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SplitSettings(state: SplitManyState, viewModel: SplitManyViewModel) {
    val modes = listOf(SplitMode.EXACT_PARTS to "Parts", SplitMode.SIZE_CAP_ONLY to "Size Cap", SplitMode.BOTH to "Both")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Split Mode", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { i, (mode, name) ->
                SegmentedButton(
                    selected = state.mode == mode,
                    onClick = { viewModel.updateMode(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = modes.size)
                ) { Text(name) }
            }
        }
        if (state.mode != SplitMode.SIZE_CAP_ONLY) {
            Text("Number of Parts: ${state.partsCount}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Slider(
                value = state.partsCount.toFloat(),
                onValueChange = { viewModel.updatePartsCount(it.toInt()) },
                valueRange = 2f..50f,
                steps = 47
            )
        }
        if (state.mode != SplitMode.EXACT_PARTS) {
            SizeField(
                sizeGb = state.sizeCapGb,
                onSizeChange = { viewModel.updateSizeCap(it ?: 0f) },
                label = "Size Cap per Part (GB)",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun OutputFolder(folder: String, onChange: () -> Unit) {
    Card(
        onClick = onChange,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Icon(Icons.Default.Folder, contentDescription = "Change folder")
            Column {
                Text("Output Folder", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(rememberFolderName(folder).ifEmpty { "Select Output Folder" }, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun VideoCard(video: VideoToSplit, parts: Int, onRename: (String) -> Unit, onRemove: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = video.filename,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRemove) {
                    Icon(Icons.Default.Close, contentDescription = "Remove ${video.filename}")
                }
            }
            val unreadable = video.check == VideoCheck.UNREADABLE
            if (!unreadable) {
                OutlinedTextField(
                    value = video.baseName,
                    onValueChange = onRename,
                    label = { Text("Output Base Name") },
                    isError = video.baseName.isBlank(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = videoText(video, parts),
                fontSize = 12.sp,
                color = if (unreadable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

internal fun videoText(video: VideoToSplit, parts: Int): String = when (video.check) {
    VideoCheck.READING -> "Reading the video…"
    VideoCheck.UNREADABLE -> "This file can't be read, so it is skipped."
    VideoCheck.READY -> formatFileSize(video.sizeBytes) + when (parts) {
        0 -> ""
        1 -> ", stays in 1 part"
        else -> ", about $parts parts"
    }
}

internal fun startButtonText(state: SplitManyState): String = when {
    state.videos.any { it.check == VideoCheck.READING } -> "Reading the videos…"
    state.ready.size == 1 -> "Split 1 video"
    else -> "Split ${state.ready.size} videos"
}
