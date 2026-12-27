package com.splitandmerge.mkvslice.ui.mergeconfig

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
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.FactRow
import com.splitandmerge.mkvslice.ui.components.FolderValidationDialog
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.OutputFolderCard
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.PieceBlocks
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.components.StatsCard
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.ui.filedetails.clock
import com.splitandmerge.mkvslice.ui.mergeorder.MergePart
import com.splitandmerge.mkvslice.ui.mergeorder.lengthOf
import com.splitandmerge.mkvslice.ui.mergeorder.tracksText
import com.splitandmerge.mkvslice.ui.progress.PieceState
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.util.format.formatFileSize

/** The name and the folder of the new video. [parts] is what the page before knows about them, for the summary. */
@Composable
fun MergeConfigScreen(
    viewModel: MergeConfigViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onConfirm: (String) -> Unit,
    isTablet: Boolean = false,
    parts: List<MergePart> = emptyList()
) {
    val state by viewModel.state.collectAsState()
    val validationResult by viewModel.validationResult.collectAsState()

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.updateOutputFolder(uri.toString())
    }
    val count = state.partsUris.split(",").count { it.isNotBlank() }
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS

    val settings: @Composable () -> Unit = {
        OutlinedTextField(
            value = state.outputBaseName,
            onValueChange = viewModel::updateBaseName,
            label = { Text("Name") },
            isError = state.outputBaseName.isEmpty(),
            supportingText = if (state.outputBaseName.isEmpty()) ({ Text("Enter a name for the new video") }) else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutputFolderCard(state.outputFolder) { folderPicker.launch(null) }
    }
    val summary: @Composable () -> Unit = { if (isBlocks) FiguresSummary(count, parts) else FactsSummary(count, parts) }
    val start: @Composable () -> Unit = {
        if (state.outputFolder.isEmpty()) {
            Text("Choose where to save it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        MainButton(
            text = if (isBlocks && count > 1) "Join $count parts" else "Start merge",
            onClick = { viewModel.submitMergeJob(onConfirm) },
            icon = Icons.AutoMirrored.Filled.MergeType,
            enabled = state.outputFolder.isNotEmpty() && state.outputBaseName.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        )
    }

    Scaffold(
        topBar = { AppTopBar("Merge", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (isTablet) {
            // The second look has the figures on the left and what to fill in on the right
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(padding).fillMaxSize()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, bottom = 16.dp)
                ) { if (isBlocks) summary() else settings() }
                SidePane(Modifier.weight(1f)) {
                    PageWithButton(margin = 0.dp, button = { start() }) { if (isBlocks) settings() else summary() }
                }
            }
        } else {
            PageWithButton(Modifier.padding(padding), button = { start() }) {
                if (isBlocks) summary()
                settings()
                if (!isBlocks) summary()
            }
        }
    }

    FolderValidationDialog(
        validation = validationResult,
        onPickAgain = {
            viewModel.onPickFolderAgain()
            folderPicker.launch(null)
        },
        onDismiss = viewModel::dismissValidation
    )
}

@Composable
private fun FactsSummary(count: Int, parts: List<MergePart>) {
    AppCard(tone = Tone.CHOSEN, spacing = 0) {
        FactRow("Parts", "$count")
        if (parts.isNotEmpty()) FactRow("Total", listOfNotNull(sizeOf(parts), lengthOf(parts)?.let(::clock)).joinToString(" · "))
        tracksText(parts)?.let { FactRow("Tracks", it) }
    }
}

@Composable
private fun FiguresSummary(count: Int, parts: List<MergePart>) {
    StatsCard(
        listOfNotNull(
            "$count" to if (count == 1) "part" else "parts",
            lengthOf(parts)?.let { clock(it) to "length" },
            if (parts.isEmpty()) null else sizeOf(parts) to "size"
        )
    ) {
        if (parts.isNotEmpty()) {
            PieceBlocks(parts.mapIndexed { index, _ -> "${index + 1}" to PieceState.DONE }, weights = parts.map { it.sizeBytes.toFloat() })
        }
        tracksText(parts)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

private fun sizeOf(parts: List<MergePart>) = formatFileSize(parts.sumOf { it.sizeBytes })
