package com.splitandmerge.mkvslice.ui.defaulttracks

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.service.JobService
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.EmptyState
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.PercentRing
import com.splitandmerge.mkvslice.ui.components.ReadingMarks
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.StatsCard
import timber.log.Timber

/** Sets which audio and subtitles of MKV files play first, for one file or for a folder. */
@Composable
fun DefaultTracksFlowScreen(viewModel: DefaultTracksViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val files by viewModel.filesList.collectAsState()
    val drafts by viewModel.drafts.collectAsState()
    val context = LocalContext.current
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600
    val isAmber = LocalAppLook.current == AppLook.AMBER
    val backPresses = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && keepAccess(context, uri)) viewModel.processPickedFile(uri) else viewModel.cancelToPicker()
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null && keepAccess(context, uri)) viewModel.processPickedFolder(uri) else viewModel.cancelToPicker()
    }

    val editedFile = (state as? DefaultTracksUiState.ReadyList)?.editingFileUri?.let { uri -> files.find { it.uri == uri } }
    // On a tablet the editor is a pane beside the list, so the page is still the list
    val isEditorPage = editedFile != null && !isTablet

    Scaffold(
        topBar = {
            val title = when (state) {
                is DefaultTracksUiState.Applying -> "Applying changes"
                is DefaultTracksUiState.Results -> "Finished"
                else -> if (isEditorPage) (if (isAmber) editedFile?.displayName.orEmpty() else "Choose tracks") else "Default tracks"
            }
            AppTopBar(
                title = title,
                // The arrow does what the phone's own back does: the choices in the editor are kept
                onBack = { if (editedFile != null && backPresses != null) backPresses.onBackPressed() else onBack() },
                isClose = state is DefaultTracksUiState.Results
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            when (val current = state) {
                is DefaultTracksUiState.Idle -> StartPage(
                    onPickFile = { openPicker(context) { filePicker.launch(arrayOf("video/x-matroska", "video/*")) } },
                    onPickFolder = { openPicker(context) { folderPicker.launch(null) } }
                )
                is DefaultTracksUiState.Picking -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                is DefaultTracksUiState.Scanning -> ScanningPage(current.scannedCount, viewModel::cancelToPicker)
                is DefaultTracksUiState.Analyzing -> ReadingPage(current, viewModel::cancelToPicker)
                is DefaultTracksUiState.ReadyList -> ReadyPage(viewModel, files, editedFile, drafts, isTablet)
                is DefaultTracksUiState.Applying -> ApplyingPage(current, files) { cancelJob(context, current.jobId) }
                is DefaultTracksUiState.Results -> ResultsContent(current.jobId, viewModel, onBack)
            }
        }
    }
}

/** The change is made after the picker is long gone, so the right to write must last. */
private fun keepAccess(context: Context, uri: Uri): Boolean = try {
    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    true
} catch (e: Exception) {
    Timber.w(e, "No lasting access to what was picked")
    Toast.makeText(context, "The app may not change files there. Pick another place.", Toast.LENGTH_LONG).show()
    false
}

private fun openPicker(context: Context, open: () -> Unit) {
    try {
        open()
    } catch (e: ActivityNotFoundException) {
        Timber.w(e, "No file picker")
        Toast.makeText(context, "This phone has no app to pick files with.", Toast.LENGTH_LONG).show()
    }
}

private fun cancelJob(context: Context, jobId: String) {
    val intent = Intent(context, JobService::class.java).apply {
        action = JobService.ACTION_CANCEL
        putExtra(JobService.EXTRA_JOB_ID, jobId)
    }
    context.startService(intent)
}

// ---------------------------------------------------------------- start

@Composable
private fun StartPage(onPickFile: () -> Unit, onPickFolder: () -> Unit) {
    PageWithButton(button = {}) {
        if (LocalAppLook.current == AppLook.AMBER) {
            StatsCard(listOf("MKV" to "in place", "0" to "bytes copied"))
            Text(
                "Choose which audio and subtitles play first.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AppCard(spacing = 0) {
                val arrow: @Composable () -> Unit = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) }
                ListRow("Pick a file", subtitle = "One MKV file", lead = { LeadIcon(Icons.Default.Movie) }, trailing = arrow, onClick = onPickFile)
                ListRow("Pick a folder", subtitle = "All MKV files inside", lead = { LeadIcon(Icons.Default.Folder) }, trailing = arrow, onClick = onPickFolder)
            }
        } else {
            EmptyState(Icons.Default.Flag, "Which audio and subtitles play first", "Changes MKV files in place, without copying them.") {
                MainButton("Pick a file", onPickFile, Modifier.widthIn(max = 320.dp).fillMaxWidth(), icon = Icons.Default.Movie)
                SideButton("Pick a folder", onPickFolder, Modifier.widthIn(max = 320.dp).fillMaxWidth(), icon = Icons.Default.Folder)
            }
        }
    }
}

// ---------------------------------------------------------------- looking for files and reading them

@Composable
private fun ScanningPage(found: Int, onCancel: () -> Unit) {
    val foundText = if (found == 1) "1 file found so far" else "$found files found so far"
    PageWithButton(button = { SideButton("Cancel", onCancel, Modifier.fillMaxWidth()) }) {
        if (LocalAppLook.current == AppLook.AMBER) {
            StatsCard(listOf("$found" to if (found == 1) "file found" else "files found")) { ReadingMarks() }
            Text("Looking in the folder…", style = MaterialTheme.typography.titleMedium)
        } else {
            RingWords(null, "Looking in the folder…", foundText)
        }
    }
}

@Composable
private fun ReadingPage(state: DefaultTracksUiState.Analyzing, onCancel: () -> Unit) {
    val percent = if (state.totalCount == 0) 0 else state.analyzedCount * 100 / state.totalCount
    PageWithButton(button = { SideButton("Cancel", onCancel, Modifier.fillMaxWidth()) }) {
        if (LocalAppLook.current == AppLook.AMBER) {
            StatsCard(listOf("$percent%" to "read", "${state.analyzedCount} / ${state.totalCount}" to "files")) { ReadingMarks() }
            Text("Reading tracks…", style = MaterialTheme.typography.titleMedium)
            Text(
                state.currentFile,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            RingWords(percent, "Reading tracks…", "${state.analyzedCount} of ${filesWord(state.totalCount)}", state.currentFile)
        }
    }
}

@Composable
private fun RingWords(percent: Int?, title: String, text: String, file: String = "") {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp)
    ) {
        PercentRing(percent)
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
        if (file.isNotEmpty()) {
            Text(
                file,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
