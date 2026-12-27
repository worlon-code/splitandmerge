package com.splitandmerge.mkvslice.ui.rename

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.EmptyState
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.NoticeBar
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.ReadingMarks
import com.splitandmerge.mkvslice.ui.components.RingWords
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.StatsCard
import com.splitandmerge.mkvslice.ui.components.SwitchRow
import com.splitandmerge.mkvslice.ui.components.Tone

/** The new name is written when the user says so, which needs more than the right to read. */
private class PickVideosToChange : ActivityResultContracts.OpenMultipleDocuments() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
}

/** Cleans up the names of videos, for picked files or a whole folder. */
@Composable
fun RenameVideosScreen(viewModel: RenameVideosViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val files by viewModel.filesList.collectAsState()
    val notice by viewModel.scanNotice.collectAsState()
    val keepScreenOn by viewModel.keepScreenOn.collectAsState()
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS
    var withSubfolders by rememberSaveable { mutableStateOf(false) }
    var lastFolder by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = state !is RenameVideosUiState.Idle) { viewModel.cancelToIdle() }
    KeepScreenOn(keepScreenOn && state is RenameVideosUiState.Processing)

    val filePicker = rememberLauncherForActivityResult(remember { PickVideosToChange() }) { uris ->
        if (uris.isNotEmpty()) {
            lastFolder = null
            viewModel.processPickedFiles(uris)
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            lastFolder = uri.toString()
            viewModel.processPickedFolder(uri, withSubfolders)
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = when (state) {
                    is RenameVideosUiState.Processing -> "Renaming"
                    is RenameVideosUiState.Results -> "Renamed"
                    else -> if (isBlocks) "Rename" else "Rename videos"
                },
                onBack = { if (state is RenameVideosUiState.Idle) onBack() else viewModel.cancelToIdle() },
                isClose = state is RenameVideosUiState.Results
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            when (val current = state) {
                is RenameVideosUiState.Idle -> StartPage(
                    withSubfolders = withSubfolders,
                    onSubfolders = { withSubfolders = it },
                    onPickFiles = { filePicker.launch(arrayOf("video/*", "application/x-matroska")) },
                    onPickFolder = { folderPicker.launch(null) }
                )
                is RenameVideosUiState.Scanning -> ScanningPage(current.scannedCount, viewModel::cancelToIdle)
                is RenameVideosUiState.ReadyList -> if (files.isEmpty()) {
                    NoVideosPage(
                        notice = notice,
                        // Looks in the same folder once more, now with the folders inside it
                        onSubfolders = lastFolder?.takeIf { !withSubfolders }?.let { folder ->
                            {
                                withSubfolders = true
                                viewModel.processPickedFolder(Uri.parse(folder), true)
                            }
                        },
                        onPickFolder = { folderPicker.launch(null) }
                    )
                } else {
                    NamesPage(viewModel, files, current.selectedRowId, notice, isTablet)
                }
                is RenameVideosUiState.Processing -> RenamingPage(current, viewModel::cancelToIdle)
                is RenameVideosUiState.Results -> RenamedPage(current.batchResult, isTablet, viewModel::cancelToIdle)
            }
        }
    }
}

@Composable
private fun KeepScreenOn(isOn: Boolean) {
    val view = LocalView.current
    DisposableEffect(isOn) {
        val window = (view.context as? Activity)?.window
        if (isOn) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

@Composable
private fun StartPage(withSubfolders: Boolean, onSubfolders: (Boolean) -> Unit, onPickFiles: () -> Unit, onPickFolder: () -> Unit) {
    PageWithButton(button = {}) {
        if (LocalAppLook.current == AppLook.BLOCKS) {
            AppCard(tone = Tone.MAIN) {
                val name = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                Text("Before", style = MaterialTheme.typography.bodySmall)
                Text("Sample.Film.2025.1080p.WEB-DL.mkv", style = name, textDecoration = TextDecoration.LineThrough)
                Text("After", style = MaterialTheme.typography.bodySmall)
                Text("Sample Film (2025).mkv", style = name)
            }
        } else {
            Text(
                "Removes site names, resolution and codec words from file names. You check every new name first.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        AppCard(spacing = 0) {
            val arrow: @Composable () -> Unit = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) }
            ListRow("Pick videos", subtitle = "One or several", lead = { LeadIcon(Icons.Default.Movie) }, trailing = arrow, onClick = onPickFiles)
            ListRow("Pick a folder", subtitle = "Every video in it", lead = { LeadIcon(Icons.Default.Folder) }, trailing = arrow, onClick = onPickFolder)
            SwitchRow("Include subfolders", withSubfolders, onSubfolders, hint = "Also looks in the folders inside it")
        }
    }
}

@Composable
private fun ScanningPage(found: Int, onCancel: () -> Unit) {
    val isBlocks = LocalAppLook.current == AppLook.BLOCKS
    PageWithButton(button = { SideButton(if (isBlocks) "Stop" else "Cancel", onCancel, Modifier.fillMaxWidth()) }) {
        if (isBlocks) {
            StatsCard(listOf("$found" to "found")) { ReadingMarks() }
            Text("Looking for videos…", style = MaterialTheme.typography.titleMedium)
        } else {
            RingWords(null, "Looking for videos…", "$found found")
        }
    }
}

@Composable
private fun NoVideosPage(notice: String?, onSubfolders: (() -> Unit)?, onPickFolder: () -> Unit) {
    if (LocalAppLook.current == AppLook.BLOCKS) {
        PageWithButton(button = { MainButton("Pick another folder", onPickFolder, Modifier.fillMaxWidth(), icon = Icons.Default.Folder) }) {
            notice?.let { NoticeBar(it) }
            StatsCard(listOf("0" to "videos"))
            if (onSubfolders != null) {
                AppCard { SwitchRow("Include subfolders", false, { onSubfolders() }, hint = "Looks again, with the folders inside it") }
            }
        }
    } else {
        Column {
            notice?.let { NoticeBar(it, Modifier.padding(horizontal = 16.dp)) }
            EmptyState(
                Icons.Default.Movie,
                "No videos found",
                if (onSubfolders != null) "Try another folder, or include subfolders." else "Try another folder."
            ) {
                val wide = Modifier.widthIn(max = 320.dp).fillMaxWidth()
                MainButton("Pick another folder", onPickFolder, wide, icon = Icons.Default.Folder)
                if (onSubfolders != null) SideButton("Include subfolders", onSubfolders, wide)
            }
        }
    }
}
