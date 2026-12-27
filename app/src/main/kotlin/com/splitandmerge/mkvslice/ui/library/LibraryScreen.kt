package com.splitandmerge.mkvslice.ui.library

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.splitandmerge.mkvslice.ui.components.AppTopBar

@Composable
fun LibraryScreen(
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
    val jobs = state.jobs

    LibraryNavigation(
        viewModel = viewModel,
        jobs = jobs,
        onNavigateToJobDetail = onNavigateToJobDetail,
        onNavigateToSplitResult = onNavigateToSplitResult,
        onNavigateToMergeResult = onNavigateToMergeResult
    )
    val pickFileToSplit = rememberSplitFilePicker(onStartSplitFlow, onStartSplitManyFlow)
    val tasks = homeTasks(pickFileToSplit, onStartMergeFlow, onStartSmoothFlow, onStartDefaultTracksFlow, onStartRenameFlow)

    Scaffold(
        topBar = { AppTopBar("Video Splitter") },
        bottomBar = {
            MainBottomBar(MainTab.HOME) { tab ->
                when (tab) {
                    MainTab.HOME -> {}
                    MainTab.JOBS -> onOpenJobs()
                    MainTab.SETTINGS -> onNavigateToSettings()
                }
            }
        }
    ) { padding ->
        HomeContent(
            state = state,
            tasks = tasks,
            selectedJobId = null,
            onJobClick = { viewModel.handleIntent(LibraryIntent.RowTapped(it.id)) },
            onSeeAll = onOpenJobs,
            modifier = Modifier.padding(padding)
        )
    }
}
