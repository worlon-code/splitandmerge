package com.splitandmerge.mkvslice.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.smooth.SmoothDetails
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppSheet
import com.splitandmerge.mkvslice.ui.components.DetailsCard
import com.splitandmerge.mkvslice.ui.components.FactRow
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.MainButton
import com.splitandmerge.mkvslice.ui.components.Note
import com.splitandmerge.mkvslice.ui.components.ProgressLine
import com.splitandmerge.mkvslice.ui.components.QuietButton
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.Tag
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.util.format.formatFileSize
import kotlin.math.roundToInt

/** What can be done with a job from its details. */
class JobActions(
    val open: (Job) -> Unit,
    val retry: (Job) -> Unit,
    val resume: (Job) -> Unit,
    val delete: (Job) -> Unit
)

internal fun iconOf(type: JobType): ImageVector = when (type) {
    JobType.SPLIT -> Icons.Default.CallSplit
    JobType.MERGE -> Icons.Default.CallMerge
    JobType.SET_DEFAULT_TRACKS -> Icons.Default.Flag
    JobType.SMOOTH -> Icons.Default.FastForward
}

/** The state of a job in one word, or how far it is. */
@Composable
internal fun JobTag(job: Job) = when (job.status) {
    JobStatus.RUNNING -> Tag("${(job.progress * 100).roundToInt()}%", Tone.MAIN)
    JobStatus.QUEUED -> Tag(job.status.word)
    JobStatus.DONE -> Tag(job.status.word, Tone.CHOSEN)
    JobStatus.FAILED -> Tag(job.status.word, Tone.ERROR)
    JobStatus.CANCELLED -> Tag(job.status.word)
}

/** The details of a job on a phone, in a sheet from the bottom. */
@Composable
fun JobDetailSheet(job: Job, actions: JobActions, onDismiss: () -> Unit) {
    fun closing(action: (Job) -> Unit): (Job) -> Unit = {
        action(it)
        onDismiss()
    }
    AppSheet(onDismiss = onDismiss) {
        JobDetails(
            job = job,
            actions = JobActions(closing(actions.open), closing(actions.retry), closing(actions.resume), closing(actions.delete)),
            modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)
        )
    }
}

/** Everything about one job and what can be done with it. The phone's sheet and the tablet's pane both show this. */
@Composable
fun JobDetails(job: Job, actions: JobActions, modifier: Modifier = Modifier) {
    val canResume = job.status != JobStatus.DONE && job.finishedParts > 0 && !job.isActive
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LeadIcon(iconOf(job.type), description = job.type.word)
            Column(modifier = Modifier.weight(1f)) {
                Text(job.outputBaseName, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${job.type.word} · ${lastEvent(job)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            JobTag(job)
        }

        val kept = if (canResume) finishedPartsText(job.finishedParts, job.totalParts) else ""
        if (job.status == JobStatus.FAILED) {
            Note(title = job.errorDetails ?: "This job failed, and nothing says why", text = kept, tone = Tone.ERROR)
        } else if (canResume) {
            Note(text = kept, tone = Tone.CHOSEN)
        }
        if (job.status == JobStatus.RUNNING) {
            AppCard {
                Text(jobNow(job), style = MaterialTheme.typography.bodyMedium)
                ProgressLine(job.progress)
            }
        }

        JobFacts(job)
        DetailsCard(SmoothDetails.rows(job.details))
        if (job.errorDetails != null) TechnicalDetails(job)
        JobButtons(job, canResume, actions)
    }
}

/** When the last thing happened to a job. */
private fun lastEvent(job: Job): String {
    fun at(millis: Long) = jobMoment(millis, System.currentTimeMillis())
    return when (job.status) {
        JobStatus.QUEUED -> "Added ${at(job.createdAt)}"
        JobStatus.RUNNING -> "Running"
        JobStatus.DONE -> "Finished ${at(job.updatedAt)}"
        JobStatus.FAILED -> "Failed ${at(job.updatedAt)}"
        JobStatus.CANCELLED -> "Cancelled ${at(job.updatedAt)}"
    }
}

@Composable
private fun JobFacts(job: Job) {
    AppCard(spacing = 0) {
        val parts = job.totalParts ?: job.requestedParts
        if (job.type == JobType.SPLIT && parts != null) FactRow("Parts", "$parts")
        if (job.type == JobType.MERGE && job.files > 0) FactRow("Parts joined", "${job.files}")
        if (job.type == JobType.SET_DEFAULT_TRACKS && job.files > 0) FactRow("Files", "${job.files}")
        if (job.status == JobStatus.DONE && (job.bytes ?: 0) > 0) FactRow("Size", formatFileSize(job.bytes ?: 0))
        FactRow("Added", formatDate(job.createdAt))
        if (!job.isActive) FactRow("Ended", formatDate(job.updatedAt))
    }
}

/** The whole message, and the number that the app's logs know this job by. */
@Composable
private fun TechnicalDetails(job: Job) {
    var isOpen by rememberSaveable(job.id) { mutableStateOf(false) }
    Column {
        QuietButton(if (isOpen) "Hide technical details" else "Show technical details", onClick = { isOpen = !isOpen })
        AnimatedVisibility(visible = isOpen) {
            AppCard {
                SelectionContainer {
                    Text(
                        "${job.errorDetails}\n\n${job.type.name} ${job.id}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun JobButtons(job: Job, canResume: Boolean, actions: JobActions) {
    if (job.isActive) {
        MainButton("Open progress", onClick = { actions.open(job) }, icon = Icons.AutoMirrored.Filled.OpenInNew, modifier = Modifier.fillMaxWidth())
        return
    }
    if (canResume) {
        MainButton("Resume", onClick = { actions.resume(job) }, icon = Icons.Default.PlayArrow, modifier = Modifier.fillMaxWidth())
    }
    // Changed default tracks are in the videos themselves, so there is no page to open
    if (job.status == JobStatus.DONE && job.type != JobType.SET_DEFAULT_TRACKS) {
        MainButton("Open result", onClick = { actions.open(job) }, icon = Icons.AutoMirrored.Filled.OpenInNew, modifier = Modifier.fillMaxWidth())
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (canResume) {
            SideButton("Start over", onClick = { actions.retry(job) }, icon = Icons.Default.Refresh, modifier = Modifier.weight(1f))
        } else if (job.status != JobStatus.DONE) {
            MainButton("Retry", onClick = { actions.retry(job) }, icon = Icons.Default.Refresh, modifier = Modifier.weight(1f))
        }
        QuietButton(
            "Delete from list",
            onClick = { actions.delete(job) },
            icon = Icons.Default.Delete,
            isDanger = true,
            modifier = Modifier.weight(1f)
        )
    }
}

internal fun finishedPartsText(finished: Int, total: Int?): String = when {
    total == null || total < finished -> "$finished finished ${if (finished == 1) "part is" else "parts are"} kept."
    finished == total -> "All $total parts are finished. Only the last step is missing."
    else -> "$finished of $total parts are finished. Resume makes only the rest."
}
