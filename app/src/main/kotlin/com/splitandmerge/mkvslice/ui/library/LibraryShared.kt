package com.splitandmerge.mkvslice.ui.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.ui.components.JobDetailSheet
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// What the phone's and the tablet's Library have in common, so that both behave the same

/** Opens the page or the sheet that belongs to a tapped job, and asks about interrupted changes. */
@Composable
internal fun LibraryNavigation(
    viewModel: LibraryViewModel,
    jobs: List<Job>,
    onNavigateToJobDetail: (String) -> Unit,
    onNavigateToSplitResult: (String) -> Unit,
    onNavigateToMergeResult: (String) -> Unit
) {
    var detailSheetJob by remember { mutableStateOf<Job?>(null) }
    // The effect below runs once, so it has to read the newest list and not the one it started with,
    // which is still empty when the app opens
    val currentJobs by rememberUpdatedState(jobs)

    LaunchedEffect(Unit) {
        viewModel.navigationEvents.collect { command ->
            when (command) {
                is LibraryViewModel.NavCommand.ToProgress -> onNavigateToJobDetail(command.jobId)
                is LibraryViewModel.NavCommand.ToSplitResult -> onNavigateToSplitResult(command.jobId)
                is LibraryViewModel.NavCommand.ToMergeResult -> onNavigateToMergeResult(command.jobId)
                is LibraryViewModel.NavCommand.ToDetailSheet -> {
                    detailSheetJob = currentJobs.find { it.id == command.jobId }
                }
                LibraryViewModel.NavCommand.DoNothing -> {}
            }
        }
    }

    detailSheetJob?.let { job ->
        JobDetailSheet(
            job = job,
            onRetry = { viewModel.handleIntent(LibraryIntent.RetryJob(job.id)) },
            onResume = { viewModel.handleIntent(LibraryIntent.ResumeJob(job.id)) },
            onDelete = { viewModel.handleIntent(LibraryIntent.DeleteJob(job.id)) },
            onDismiss = { detailSheetJob = null }
        )
    }

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.rollbackMessages.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }

    val orphanJournals by viewModel.orphanJournals.collectAsState()
    orphanJournals.firstOrNull()?.let { orphan ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissOrphanDialog(orphan) },
            title = { Text("Interrupted Change Detected") },
            text = {
                Text("An interrupted change was detected for:\n\n${orphan.displayName}\n\nWould you like to roll back this change to its original state?")
            },
            confirmButton = {
                Button(onClick = { viewModel.performRollback(orphan) }) { Text("Rollback") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissOrphanDialog(orphan) }) { Text("Dismiss") }
            }
        )
    }
}

/** Lets the user pick one or several videos to split. Call the result to open the picker. */
@Composable
internal fun rememberSplitFilePicker(
    onPicked: (uri: String, filename: String) -> Unit,
    onSeveralPicked: (uris: List<String>) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { keepReadAccess(context, it) }
        when (uris.size) {
            0 -> {}
            1 -> onPicked(uris.single().toString(), displayNameOf(context, uris.single()))
            else -> onSeveralPicked(uris.map { it.toString() })
        }
    }
    return { launcher.launch(arrayOf("video/x-matroska", "video/mp4", "video/*")) }
}

/** Keeps the file readable for a waiting job or a later Retry, where its app allows that. */
internal fun keepReadAccess(context: Context, uri: Uri) {
    try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (e: SecurityException) {
        Timber.w("This file's access can't be kept for later")
    }
}

internal fun displayNameOf(context: Context, uri: Uri): String = try {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
} catch (e: Exception) {
    Timber.w("This file's name can't be read")
    null
} ?: "Unknown"

internal fun formatDate(timestamp: Long): String =
    SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date(timestamp))
