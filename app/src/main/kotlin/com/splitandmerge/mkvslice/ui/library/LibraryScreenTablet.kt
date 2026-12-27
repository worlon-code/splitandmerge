package com.splitandmerge.mkvslice.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
    onStartSmoothFlow: () -> Unit = {},
    onStartRenameFlow: () -> Unit = {},
    onOpenJobs: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    // The id and not the job, so that the details follow the job while it runs
    var selectedJobId by rememberSaveable { mutableStateOf<String?>(null) }

    LibraryNavigation(
        viewModel = viewModel,
        jobs = state.jobs,
        onNavigateToJobDetail = onNavigateToJobDetail,
        onNavigateToSplitResult = onNavigateToSplitResult,
        onNavigateToMergeResult = onNavigateToMergeResult
    )
    val pickFileToSplit = rememberSplitFilePicker(onStartSplitFlow, onStartSplitManyFlow)
    val tasks = homeTasks(pickFileToSplit, onStartMergeFlow, onStartSmoothFlow, onStartDefaultTracksFlow, onStartRenameFlow)

    Row(modifier = Modifier.fillMaxSize()) {
        MainRail(MainTab.HOME) { tab ->
            when (tab) {
                MainTab.HOME -> selectedJobId = null
                MainTab.JOBS -> onOpenJobs()
                MainTab.SETTINGS -> onNavigateToSettings()
            }
        }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Video Splitter", fontWeight = FontWeight.Bold) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                )
            }
        ) { padding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(padding)
            ) {
                // A tap shows the job beside the list. The button there opens it.
                HomeContent(
                    state = state,
                    tasks = tasks,
                    selectedJobId = selectedJobId,
                    onJobClick = { selectedJobId = it.id },
                    onSeeAll = onOpenJobs,
                    modifier = Modifier.weight(0.5f)
                )
                JobDetailPane(
                    job = state.jobs.find { it.id == selectedJobId },
                    onOpen = { viewModel.handleIntent(LibraryIntent.RowTapped(it.id)) },
                    modifier = Modifier.weight(0.5f)
                )
            }
        }
    }
}
