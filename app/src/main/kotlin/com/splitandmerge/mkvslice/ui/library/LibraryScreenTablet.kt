package com.splitandmerge.mkvslice.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.FloatingActionButton
import com.splitandmerge.mkvslice.domain.model.JobStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreenTablet(
    viewModel: LibraryViewModel,
    onNavigateToSettings: () -> Unit,
    onStartSplitFlow: (uri: String, filename: String) -> Unit,
    onStartMergeFlow: () -> Unit,
    onStartDefaultTracksFlow: () -> Unit,
    onNavigateToJobDetail: (String) -> Unit,
    onNavigateToSplitResult: (String) -> Unit,
    onNavigateToMergeResult: (String) -> Unit,
    onStartSplitManyFlow: (uris: List<String>) -> Unit = {},
    onStartSmoothFlow: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val jobs = state.jobs
    // The id and not the job, so that the details follow the job while it runs
    var selectedJobId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedJob = jobs.find { it.id == selectedJobId }

    LibraryNavigation(
        viewModel = viewModel,
        jobs = jobs,
        onNavigateToJobDetail = onNavigateToJobDetail,
        onNavigateToSplitResult = onNavigateToSplitResult,
        onNavigateToMergeResult = onNavigateToMergeResult
    )
    val pickFileToSplit = rememberSplitFilePicker(onStartSplitFlow, onStartSplitManyFlow)

    Row(modifier = Modifier.fillMaxSize()) {
        NavigationRail(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Spacer(modifier = Modifier.weight(1f))
            NavigationRailItem(
                selected = true,
                onClick = { selectedJobId = null },
                icon = { Icon(Icons.Default.CallSplit, contentDescription = "Home") },
                label = { Text("Home") }
            )
            NavigationRailItem(
                selected = false,
                onClick = onNavigateToSettings,
                icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                label = { Text("Settings") }
            )
            Spacer(modifier = Modifier.weight(1f))
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Video Splitter", fontWeight = FontWeight.Bold) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            },
            floatingActionButton = {
                Column(horizontalAlignment = Alignment.End) {
                    FloatingActionButton(
                        onClick = onStartSmoothFlow,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FastForward, contentDescription = "Smooth Seeking")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Smooth seeking")
                        }
                    }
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
                        onClick = pickFileToSplit,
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
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(padding)
            ) {
                // Left Pane: Job List
                Column(
                    modifier = Modifier
                        .weight(0.4f)
                        .fillMaxHeight()
                        .padding(16.dp)
                ) {
                    // Held upright, the pane has no room for both on one line
                    Text(
                        text = "Recent Jobs",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onStartDefaultTracksFlow) {
                            Icon(Icons.Default.Flag, contentDescription = "Set Default Tracks")
                        }
                        IconButton(onClick = pickFileToSplit) {
                            Icon(Icons.Default.CallSplit, contentDescription = "Split")
                        }
                        IconButton(onClick = onStartMergeFlow) {
                            Icon(Icons.Default.CallMerge, contentDescription = "Merge")
                        }
                        IconButton(onClick = onStartSmoothFlow) {
                            Icon(Icons.Default.FastForward, contentDescription = "Smooth Seeking")
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        if (state.isInitialLoad) {
                            items(3) {
                                ShimmerJobRow()
                            }
                        } else if (jobs.isEmpty()) {
                            item {
                                Text(
                                    text = "No recent jobs. Tap Split or Merge to start.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 24.dp)
                                )
                            }
                        } else {
                            // A tap shows the job beside the list. The button there opens it.
                            // Without keys, or a long list holds on to the job that was on top, and a
                            // new one stays hidden above it.
                            items(jobs) { job ->
                                JobItemRow(
                                    job = job,
                                    isSelected = job.id == selectedJobId,
                                    onClick = { selectedJobId = job.id }
                                )
                            }
                        }
                    }
                }

                // Right Pane: Detail Pane
                Column(
                    modifier = Modifier
                        .weight(0.6f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (selectedJob == null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Select a job from the list to view details",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val job = selectedJob
                        Text(
                            text = "Job Details",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.align(Alignment.Start)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(24.dp)) {
                                Text(
                                    text = job.outputBaseName,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Type: ${job.type.name}")
                                Text("Status: ${job.status.name}")
                                Text("Created At: ${formatDate(job.createdAt)}")
                                if (job.errorDetails != null) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Error: ${job.errorDetails}",
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.height(24.dp))
                                Button(
                                    onClick = { viewModel.handleIntent(LibraryIntent.RowTapped(job.id)) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = when (job.status) {
                                            JobStatus.CANCELLED, JobStatus.FAILED -> "Show details"
                                            JobStatus.QUEUED, JobStatus.RUNNING -> "Open progress"
                                            JobStatus.DONE -> "Open result"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
