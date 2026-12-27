package com.splitandmerge.mkvslice.ui.splitmany

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.FolderValidationDialog
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.OutputFolderCard
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.splitconfig.HowToSplit
import com.splitandmerge.mkvslice.ui.splitconfig.NameField
import com.splitandmerge.mkvslice.util.format.formatFileSize

/** Several videos, split with the same settings. A tablet has the videos on the left and the settings on the right. */
@Composable
fun SplitManyScreen(
    viewModel: SplitManyViewModel,
    isTablet: Boolean,
    onBack: () -> Unit,
    onStarted: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(state.isStarted) { if (state.isStarted) onStarted() }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.updateOutputFolder(uri.toString())
    }

    val videos: @Composable () -> Unit = {
        state.videos.forEach { video ->
            key(video.uri) {
                VideoCard(
                    video = video,
                    parts = state.partsOf(video),
                    onRename = { viewModel.rename(video.uri, it) },
                    onRemove = { viewModel.remove(video.uri) }
                )
            }
        }
    }
    val settings: @Composable () -> Unit = {
        SectionTitle("Same for all")
        HowToSplit(
            isByNumber = state.isByNumber,
            onByNumber = viewModel::splitByNumber,
            parts = state.partsCount,
            onParts = viewModel::updatePartsCount,
            alsoUnderCap = state.alsoUnderCap,
            onAlsoUnderCap = viewModel::keepUnderCap,
            sizeGb = state.sizeCapGb,
            onSize = viewModel::updateSizeCap
        )
        OutputFolderCard(state.outputFolder) { folderPicker.launch(null) }
    }
    val start: @Composable () -> Unit = {
        val hint = state.missing ?: "They are split one after the other."
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MainButton(
            text = startButtonText(state),
            onClick = { viewModel.start() },
            icon = Icons.AutoMirrored.Filled.CallSplit,
            enabled = state.canStart,
            modifier = Modifier.fillMaxWidth()
        )
    }

    Scaffold(
        topBar = { AppTopBar(if (state.videos.size == 1) "Split 1 video" else "Split ${state.videos.size} videos", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (isTablet) {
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
                    PageWithButton(margin = 0.dp, button = { start() }) { settings() }
                }
            }
        } else {
            PageWithButton(Modifier.padding(padding), button = { start() }) {
                videos()
                settings()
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

@Composable
private fun VideoCard(video: VideoToSplit, parts: Int, onRename: (String) -> Unit, onRemove: () -> Unit) {
    val unreadable = video.check == VideoCheck.UNREADABLE
    AppCard(padding = PaddingValues(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(video.filename, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = videoText(video, parts),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (unreadable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Close, contentDescription = "Remove ${video.filename}")
            }
        }
        if (!unreadable) Column(Modifier.padding(end = 10.dp)) { NameField(video.baseName, onRename) }
    }
}

internal fun videoText(video: VideoToSplit, parts: Int): String = when (video.check) {
    VideoCheck.READING -> "Reading the video…"
    VideoCheck.UNREADABLE -> "This file can't be read, so it is skipped."
    VideoCheck.READY -> formatFileSize(video.sizeBytes) + when (parts) {
        0 -> ""
        1 -> " · stays in 1 part"
        else -> " · about $parts parts"
    }
}

internal fun startButtonText(state: SplitManyState): String = when {
    state.videos.any { it.check == VideoCheck.READING } -> "Reading the videos…"
    state.ready.size == 1 -> "Split 1 video"
    else -> "Split ${state.ready.size} videos"
}
