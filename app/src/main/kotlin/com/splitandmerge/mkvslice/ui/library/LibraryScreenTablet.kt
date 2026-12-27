package com.splitandmerge.mkvslice.ui.library

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.splitandmerge.mkvslice.ui.components.AppTopBar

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
            topBar = { AppTopBar("Video Splitter") }
        ) { padding ->
            Row(modifier = Modifier.fillMaxSize().padding(padding)) {
                // A tap shows the job beside the list. The buttons there open it or start it again.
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
                    actions = viewModel.jobActions(),
                    modifier = Modifier.weight(0.5f)
                )
            }
        }
    }
}
