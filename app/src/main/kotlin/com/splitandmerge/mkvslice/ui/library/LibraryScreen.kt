package com.splitandmerge.mkvslice.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.provider.OpenableColumns
import androidx.compose.ui.platform.LocalContext

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.splitandmerge.mkvslice.ui.components.JobDetailSheet
import com.splitandmerge.mkvslice.ui.components.shimmer
import com.splitandmerge.mkvslice.ui.components.PulseDot
import androidx.compose.foundation.layout.size

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onNavigateToSettings: () -> Unit,
    onStartSplitFlow: (uri: String, filename: String) -> Unit,
    onStartMergeFlow: () -> Unit,
    onStartDefaultTracksFlow: () -> Unit,
    onNavigateToJobDetail: (String) -> Unit,
    onNavigateToSplitResult: (String) -> Unit,
    onNavigateToMergeResult: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val jobs = state.jobs
    val context = LocalContext.current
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

    val splitFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            // Keeps the file readable for a waiting job or a later Retry
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: SecurityException) {
                Timber.w("This file's access can't be kept for later")
            }
            // Get filename from URI
            var filename = "Unknown"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex >= 0) {
                    filename = cursor.getString(nameIndex)
                }
            }
            onStartSplitFlow(uri.toString(), filename)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MKV Slice", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                FloatingActionButton(
                    onClick = onStartDefaultTracksFlow,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Flag, contentDescription = "Set Default Tracks")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Set defaults")
                    }
                }
                FloatingActionButton(
                    onClick = onStartMergeFlow,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CallMerge, contentDescription = "New Merge")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Merge")
                    }
                }
                FloatingActionButton(
                    onClick = { splitFilePicker.launch(arrayOf("video/x-matroska", "video/mp4", "video/*")) },
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CallSplit, contentDescription = "New Split")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Split")
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            if (state.isInitialLoad) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    item {
                        Text(
                            text = "Recent Jobs",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    items(3) {
                        ShimmerJobRow()
                    }
                }
            } else if (jobs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No recent jobs. Tap Split or Merge to start.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    item {
                        Text(
                            text = "Recent Jobs",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    items(jobs) { job ->
                        JobItemRow(job = job, onClick = { viewModel.handleIntent(LibraryIntent.RowTapped(job.id)) })
                    }
                }
            }
        }
    }

    if (detailSheetJob != null) {
        JobDetailSheet(
            job = detailSheetJob!!,
            onRetry = { viewModel.handleIntent(LibraryIntent.RetryJob(detailSheetJob!!.id)) },
            onDelete = { viewModel.handleIntent(LibraryIntent.DeleteJob(detailSheetJob!!.id)) },
            onDismiss = { detailSheetJob = null }
        )
    }

    val orphanJournals by viewModel.orphanJournals.collectAsState()
    if (orphanJournals.isNotEmpty()) {
        val orphan = orphanJournals.first()
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { viewModel.dismissOrphanDialog(orphan) },
            title = { Text("Interrupted Change Detected") },
            text = {
                Text("An interrupted change was detected for:\n\n${orphan.displayName}\n\nWould you like to roll back this change to its original state?")
            },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = { viewModel.performRollback(orphan) }
                ) {
                    Text("Rollback")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { viewModel.dismissOrphanDialog(orphan) }
                ) {
                    Text("Dismiss")
                }
            }
        )
    }
}

@Composable
fun JobItemRow(job: Job, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (job.type == JobType.SPLIT) Icons.Default.CallSplit else Icons.Default.CallMerge,
                    contentDescription = job.type.name,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = job.outputBaseName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatDate(job.createdAt),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (job.status == JobStatus.RUNNING) {
                    PulseDot(modifier = Modifier.padding(end = 8.dp))
                }
                StatusChip(status = job.status)
            }
            
            if (job.status == JobStatus.RUNNING) {
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { job.progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun ShimmerJobRow() {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                    .shimmer()
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(16.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                        .shimmer()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.3f)
                        .height(12.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                        .shimmer()
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(width = 60.dp, height = 24.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                    .shimmer()
            )
        }
    }
}

@Composable
fun StatusChip(status: JobStatus) {
    val containerColor = when (status) {
        JobStatus.DONE -> MaterialTheme.colorScheme.primaryContainer
        JobStatus.RUNNING -> MaterialTheme.colorScheme.tertiaryContainer
        JobStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
        JobStatus.QUEUED -> MaterialTheme.colorScheme.surfaceVariant
        JobStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = when (status) {
        JobStatus.DONE -> MaterialTheme.colorScheme.onPrimaryContainer
        JobStatus.RUNNING -> MaterialTheme.colorScheme.onTertiaryContainer
        JobStatus.FAILED -> MaterialTheme.colorScheme.onErrorContainer
        JobStatus.QUEUED -> MaterialTheme.colorScheme.onSurfaceVariant
        JobStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .background(containerColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = status.name,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun formatDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
