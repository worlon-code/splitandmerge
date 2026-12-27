package com.splitandmerge.mkvslice.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.domain.model.JobStatus

// The pieces of the Home and Jobs screens. They take every colour, type and shape from the theme, so that
// another look only has to change the theme.

/** How many finished jobs Home shows. All of them are on the Jobs tab. */
private const val RECENT_JOBS = 5

enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    JOBS("Jobs", Icons.AutoMirrored.Filled.List),
    SETTINGS("Settings", Icons.Default.Settings)
}

@Composable
fun MainBottomBar(selected: MainTab, onSelect: (MainTab) -> Unit) {
    NavigationBar {
        MainTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer)
            )
        }
    }
}

@Composable
fun MainRail(selected: MainTab, onSelect: (MainTab) -> Unit) {
    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
        Spacer(modifier = Modifier.weight(1f))
        MainTab.entries.forEach { tab ->
            NavigationRailItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
                colors = NavigationRailItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer)
            )
        }
        Spacer(modifier = Modifier.weight(1f))
    }
}

/** What can be started from Home. */
class Task(
    val title: String,
    val hint: String,
    val icon: ImageVector,
    val description: String,
    val start: () -> Unit
)

@Composable
internal fun homeTasks(
    onSplit: () -> Unit,
    onMerge: () -> Unit,
    onSmooth: () -> Unit,
    onDefaultTracks: () -> Unit,
    onRename: () -> Unit
): List<Task> = listOf(
    Task("Split", "Cut one or many videos", Icons.Default.CallSplit, "New Split", onSplit),
    Task("Merge", "Join parts back", Icons.Default.CallMerge, "New Merge", onMerge),
    Task("Smooth seeking", "Fix slow jumping", Icons.Default.FastForward, "Smooth Seeking", onSmooth),
    Task("Default tracks", "Audio and subtitles", Icons.Default.Flag, "Set Default Tracks", onDefaultTracks),
    Task("Rename", "Clean up titles", Icons.Default.Edit, "Rename Videos", onRename)
)

@Composable
private fun TaskTiles(tasks: List<Task>) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // Beside the job details of a tablet held upright, three would be too narrow
        val perRow = if (maxWidth < 320.dp) 2 else 3
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tasks.chunked(perRow).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { TaskTile(it, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(perRow - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun TaskTile(task: Task, modifier: Modifier) {
    // The first task is the one that most people come for
    val isMain = task.title == "Split"
    Card(
        onClick = task.start,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (isMain) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (isMain) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(task.icon, contentDescription = task.description)
            Spacer(modifier = Modifier.height(8.dp))
            Text(task.title, style = MaterialTheme.typography.titleSmall)
            Text(task.hint, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

/** The tasks, the jobs at work and the last finished ones. */
@Composable
internal fun HomeContent(
    state: LibraryState,
    tasks: List<Task>,
    selectedJobId: String?,
    onJobClick: (Job) -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Jobs that wait or run come first, however old they are
    val active = state.jobs.filter { it.status == JobStatus.RUNNING || it.status == JobStatus.QUEUED }
        .sortedBy { it.status != JobStatus.RUNNING }
    val recent = state.jobs.filter { it !in active }.take(RECENT_JOBS)
    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item { SectionTitle("Start") }
        item { TaskTiles(tasks) }
        if (active.isNotEmpty()) {
            item { SectionTitle("Now") }
            items(active) { job -> JobItemRow(job, isSelected = job.id == selectedJobId) { onJobClick(job) } }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f)) { SectionTitle("Recent Jobs") }
                if (state.jobs.isNotEmpty()) TextButton(onClick = onSeeAll) { Text("See all") }
            }
        }
        if (state.isInitialLoad) {
            items(3) { ShimmerJobRow() }
        } else if (state.jobs.isEmpty()) {
            item {
                Text(
                    text = "No recent jobs. Tap Split or Merge to start.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }
        } else {
            items(recent) { job -> JobItemRow(job, isSelected = job.id == selectedJobId) { onJobClick(job) } }
        }
    }
}

/** The selected job beside a list on a tablet. */
@Composable
internal fun JobDetailPane(job: Job?, onOpen: (Job) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (job == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Select a job from the list to view details", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Column
        }
        Text(
            text = "Job Details",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.align(Alignment.Start)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(job.outputBaseName, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Type: ${job.type.name}")
                Text("Status: ${job.status.name}")
                Text("Created At: ${formatDate(job.createdAt)}")
                if (job.errorDetails != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Error: ${job.errorDetails}", color = MaterialTheme.colorScheme.error)
                }
                Spacer(modifier = Modifier.height(24.dp))
                Button(onClick = { onOpen(job) }, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        when (job.status) {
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
