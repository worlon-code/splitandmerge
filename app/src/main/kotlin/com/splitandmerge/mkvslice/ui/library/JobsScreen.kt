package com.splitandmerge.mkvslice.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.components.SectionTitle

/** Every job, newest first. On a tablet the selected one is shown beside the list. */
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
    var filter by rememberSaveable { mutableStateOf(JobFilter.ALL) }
    // The jobs that are ticked, or null when none are being selected
    var ticked by rememberSaveable { mutableStateOf<List<String>?>(null) }
    val shown = state.jobs.filter(filter::matches)
    // Only what the list shows, so that nothing out of sight is cancelled or deleted
    val chosen = shown.filter { it.id in ticked.orEmpty() }
    val selectionBar: @Composable (Modifier) -> Unit = { modifier ->
        SelectionBar(
            chosen = chosen,
            onCancel = { jobs ->
                viewModel.handleIntent(LibraryIntent.CancelJobs(jobs.map { it.id }))
                ticked = null
            },
            onDelete = { jobs ->
                viewModel.handleIntent(LibraryIntent.DeleteJobs(jobs.map { it.id }))
                ticked = null
            },
            modifier = modifier
        )
    }
    BackHandler(enabled = ticked != null) { ticked = null }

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
                if (ticked == null) {
                    AppTopBar("Jobs", actions = {
                        JobsMenu(
                            canSelect = shown.isNotEmpty(),
                            onSelect = { ticked = emptyList() },
                            finished = state.jobs.count { it.status == JobStatus.DONE },
                            onClear = { viewModel.handleIntent(LibraryIntent.ClearFinished) }
                        )
                    })
                } else {
                    val hasAll = chosen.isNotEmpty() && chosen.size == shown.size
                    AppTopBar(selectionTitle(chosen.size), onBack = { ticked = null }, isClose = true, actions = {
                        QuietButton(
                            if (hasAll) "Select none" else "Select all",
                            onClick = { ticked = if (hasAll) emptyList() else shown.map { it.id } }
                        )
                    })
                }
            },
            bottomBar = {
                if (!isTablet) {
                    if (ticked == null) MainBottomBar(MainTab.JOBS, onSelectTab) else selectionBar(Modifier.navigationBarsPadding())
                }
            }
        ) { padding ->
            Row(modifier = Modifier.fillMaxSize().padding(padding)) {
                Column(modifier = Modifier.weight(if (isTablet) 0.45f else 1f)) {
                    // Cancelled jobs are rare, so they only get their own filter when there are some
                    val filters = JobFilter.entries.filter { option ->
                        option != JobFilter.CANCELLED || option == filter || state.jobs.any(option::matches)
                    }
                    FilterRow(filters, filter) { filter = it }
                    JobList(
                        jobs = shown,
                        isLoading = state.isInitialLoad,
                        emptyText = filter.emptyText,
                        selectedJobId = selectedJobId.takeIf { isTablet && ticked == null },
                        ticked = ticked,
                        onJobClick = { job ->
                            val before = ticked
                            if (before != null) ticked = if (job.id in before) before - job.id else before + job.id
                            if (isTablet) {
                                selectedJobId = job.id
                            } else if (before == null) {
                                viewModel.handleIntent(LibraryIntent.RowTapped(job.id))
                            }
                        },
                        onJobLongClick = { job ->
                            ticked = listOf(job.id)
                            if (isTablet) selectedJobId = job.id
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (isTablet && ticked != null) selectionBar(Modifier)
                }
                if (isTablet) {
                    JobDetailPane(state.jobs.find { it.id == selectedJobId }, viewModel.jobActions(), Modifier.weight(0.55f))
                }
            }
        }
    }
}

@Composable
private fun FilterRow(filters: List<JobFilter>, selected: JobFilter, onSelect: (JobFilter) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)
    ) {
        filters.forEach { option ->
            FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(option.label) })
        }
    }
}

@Composable
private fun JobList(
    jobs: List<Job>,
    isLoading: Boolean,
    emptyText: String,
    selectedJobId: String?,
    ticked: List<String>?,
    onJobClick: (Job) -> Unit,
    onJobLongClick: (Job) -> Unit,
    modifier: Modifier = Modifier
) {
    val now = System.currentTimeMillis()
    // Without keys, or a long list holds on to the job that was on top, and a new one stays hidden above it
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)
    ) {
        if (isLoading) {
            items(3) { ShimmerJobRow() }
        } else if (jobs.isEmpty()) {
            item {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
        } else {
            jobs.groupBy { jobDay(it.createdAt, now) }.forEach { (day, ofDay) ->
                item { SectionTitle(day) }
                items(ofDay) { job ->
                    val isTicked = ticked?.contains(job.id)
                    if (job.isActive) {
                        ActiveJobCard(job, job.id == selectedJobId, now, isTicked, { onJobLongClick(job) }) { onJobClick(job) }
                    } else {
                        JobItemRow(job, job.id == selectedJobId, now, isTicked, { onJobLongClick(job) }) { onJobClick(job) }
                    }
                }
            }
        }
    }
}

@Composable
private fun JobsMenu(canSelect: Boolean, onSelect: () -> Unit, finished: Int, onClear: () -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    var isAsking by remember { mutableStateOf(false) }
    IconButton(onClick = { isOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = "More") }
    DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
        DropdownMenuItem(
            text = { Text("Select jobs") },
            enabled = canSelect,
            onClick = {
                isOpen = false
                onSelect()
            }
        )
        DropdownMenuItem(
            text = { Text("Clear finished") },
            enabled = finished > 0,
            onClick = {
                isOpen = false
                isAsking = true
            }
        )
    }
    if (isAsking) {
        AlertDialog(
            onDismissRequest = { isAsking = false },
            title = { Text(if (finished == 1) "Clear 1 finished job?" else "Clear $finished finished jobs?") },
            text = { Text("They only leave this list. Your videos stay where they are. Failed and cancelled jobs stay in the list too, so that you can retry them.") },
            confirmButton = {
                MainButton("Clear", onClick = {
                    isAsking = false
                    onClear()
                })
            },
            dismissButton = { QuietButton("Keep", onClick = { isAsking = false }) }
        )
    }
}
