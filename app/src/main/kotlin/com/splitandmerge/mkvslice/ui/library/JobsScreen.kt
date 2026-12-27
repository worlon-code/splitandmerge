package com.splitandmerge.mkvslice.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.model.Job

/** Every job, newest first. On a tablet the selected one is shown beside the list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobsScreen(
    viewModel: LibraryViewModel,
    isTablet: Boolean,
    onSelectTab: (MainTab) -> Unit,
    onNavigateToJobDetail: (String) -> Unit,
    onNavigateToSplitResult: (String) -> Unit,
    onNavigateToMergeResult: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    var selectedJobId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = { job: Job -> viewModel.handleIntent(LibraryIntent.RowTapped(job.id)) }

    LibraryNavigation(
        viewModel = viewModel,
        jobs = state.jobs,
        onNavigateToJobDetail = onNavigateToJobDetail,
        onNavigateToSplitResult = onNavigateToSplitResult,
        onNavigateToMergeResult = onNavigateToMergeResult
    )

    Row(modifier = Modifier.fillMaxSize()) {
        if (isTablet) MainRail(MainTab.JOBS, onSelectTab)
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Jobs", fontWeight = FontWeight.Bold) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                )
            },
            bottomBar = { if (!isTablet) MainBottomBar(MainTab.JOBS, onSelectTab) }
        ) { padding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(padding)
            ) {
                LazyColumn(modifier = Modifier.weight(if (isTablet) 0.4f else 1f).padding(horizontal = 16.dp)) {
                    if (state.isInitialLoad) {
                        items(3) { ShimmerJobRow() }
                    } else if (state.jobs.isEmpty()) {
                        item {
                            Text(
                                text = "No jobs yet.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        }
                    } else {
                        // Without keys, or a long list holds on to the job that was on top, and a new one
                        // stays hidden above it
                        items(state.jobs) { job ->
                            JobItemRow(job, isSelected = job.id == selectedJobId) {
                                if (isTablet) selectedJobId = job.id else open(job)
                            }
                        }
                    }
                }
                if (isTablet) {
                    JobDetailPane(state.jobs.find { it.id == selectedJobId }, open, Modifier.weight(0.6f))
                }
            }
        }
    }
}
