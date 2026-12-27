package com.splitandmerge.mkvslice.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.EmptyState
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.ui.components.mutedFor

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
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 0.dp) {
        MainTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) }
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
                label = { Text(tab.label) }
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
    Task("Split", "Cut one or many", Icons.Default.CallSplit, "New Split", onSplit),
    Task("Merge", "Join parts back", Icons.Default.CallMerge, "New Merge", onMerge),
    Task("Smooth seeking", "Fix slow jumping", Icons.Default.FastForward, "Smooth Seeking", onSmooth),
    Task("Default tracks", "Audio, subtitles", Icons.Default.Flag, "Set Default Tracks", onDefaultTracks),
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
    val tone = if (task.title == "Split") Tone.MAIN else Tone.PLAIN
    AppCard(
        tone = tone,
        onClick = task.start,
        padding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        spacing = 2,
        modifier = modifier.heightIn(min = 104.dp)
    ) {
        Icon(
            task.icon,
            contentDescription = task.description,
            tint = if (tone == Tone.MAIN) LocalContentColor.current else MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Text(task.title, style = MaterialTheme.typography.labelLarge)
        Text(task.hint, style = MaterialTheme.typography.labelSmall, color = mutedFor(tone))
    }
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
    val active = state.jobs.filter { it.isActive }.sortedBy { it.status != JobStatus.RUNNING }
    val recent = state.jobs.filterNot { it.isActive }.take(RECENT_JOBS)
    val now = System.currentTimeMillis()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)
    ) {
        item { TaskTiles(tasks) }
        if (active.isNotEmpty()) {
            item { SectionTitle("Now") }
            items(active) { job -> ActiveJobCard(job, isSelected = job.id == selectedJobId, now = now) { onJobClick(job) } }
        }
        item {
            SectionTitle(
                "Recent",
                action = if (state.jobs.isEmpty()) null else ({ QuietButton("See all", onClick = onSeeAll) })
            )
        }
        if (state.isInitialLoad) {
            items(3) { ShimmerJobRow() }
        } else if (state.jobs.isEmpty()) {
            item {
                Text(
                    text = "No recent jobs. Tap Split or Merge to start.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        } else {
            items(recent) { job -> JobItemRow(job, isSelected = job.id == selectedJobId, now = now) { onJobClick(job) } }
        }
    }
}

/** The selected job beside a list on a tablet. */
@Composable
internal fun JobDetailPane(job: Job?, actions: JobActions, modifier: Modifier = Modifier) {
    SidePane(modifier) {
        if (job == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(Icons.AutoMirrored.Filled.List, "Job details", "Select a job from the list to view details")
            }
        } else {
            SectionTitle("Job details")
            JobDetails(job, actions)
        }
    }
}
