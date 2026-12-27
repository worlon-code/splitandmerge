package com.splitandmerge.mkvslice.ui.progress

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.ui.components.AppCard
import com.splitandmerge.mkvslice.ui.components.AppTopBar
import com.splitandmerge.mkvslice.ui.components.DetailsCard
import com.splitandmerge.mkvslice.ui.components.EmptyState
import com.splitandmerge.mkvslice.ui.components.LeadIcon
import com.splitandmerge.mkvslice.ui.components.ListRow
import com.splitandmerge.mkvslice.ui.components.Note
import com.splitandmerge.mkvslice.ui.components.PageWithButton
import com.splitandmerge.mkvslice.ui.components.PieceBlocks
import com.splitandmerge.mkvslice.ui.components.ProgressLine
import com.splitandmerge.mkvslice.ui.components.ReadingMarks
import com.splitandmerge.mkvslice.ui.components.SectionTitle
import com.splitandmerge.mkvslice.ui.components.SideButton
import com.splitandmerge.mkvslice.ui.components.SidePane
import com.splitandmerge.mkvslice.ui.components.StatsCard
import com.splitandmerge.mkvslice.ui.components.Tone
import com.splitandmerge.mkvslice.ui.library.iconOf
import com.splitandmerge.mkvslice.ui.library.timeLeft
import com.splitandmerge.mkvslice.ui.library.word
import com.splitandmerge.mkvslice.util.format.formatFileSize
import kotlinx.coroutines.delay

@Composable
fun JobProgressScreen(
    viewModel: JobProgressViewModel,
    jobId: String,
    onNavigateToResult: (String) -> Unit,
    onCancelOrBack: () -> Unit,
    isTablet: Boolean = false
) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    // The job's own state moves on to the next page, not the button. A failed job stays here and says why.
    LaunchedEffect(state.status) {
        when (state.status) {
            JobStatus.DONE -> onNavigateToResult(jobId)
            JobStatus.CANCELLED -> onCancelOrBack()
            else -> Unit
        }
    }

    // A job that is still there some seconds after "Cancel" is being stopped by force
    var isCancelling by remember { mutableStateOf(false) }
    val status by rememberUpdatedState(state.status)
    LaunchedEffect(isCancelling) {
        if (!isCancelling) return@LaunchedEffect
        delay(5_000L)
        if (status == JobStatus.RUNNING || status == JobStatus.QUEUED) snackbar.showSnackbar("Force-stop requested")
        isCancelling = false
    }

    val isAmber = LocalAppLook.current == AppLook.AMBER
    val button: @Composable ColumnScope.() -> Unit = {
        when (state.status) {
            JobStatus.RUNNING, JobStatus.QUEUED -> SideButton(
                text = if (state.status == JobStatus.QUEUED) "Remove from queue" else "Cancel job",
                icon = Icons.Default.Close,
                enabled = !isCancelling,
                onClick = {
                    viewModel.cancelJob()
                    isCancelling = true
                },
                modifier = Modifier.fillMaxWidth()
            )
            else -> SideButton("Back", onCancelOrBack, Modifier.fillMaxWidth())
        }
    }
    val summary: @Composable ColumnScope.() -> Unit = { if (isAmber) FiguresSummary(state) else RingSummary(state) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            // The ring has the name below it
            AppTopBar(progressTitle(state), subtitle = state.fileName.takeIf { isAmber }, onBack = onCancelOrBack, isClose = true)
        }
    ) { padding ->
        if (isTablet && (state.pieces.isNotEmpty() || state.details.isNotEmpty()) && state.status != JobStatus.QUEUED) {
            Row(modifier = Modifier.fillMaxSize().padding(padding)) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1.2f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
                    content = summary
                )
                SidePane(Modifier.weight(1f)) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    ) {
                        PieceList(state)
                        DetailsCard(state.details)
                    }
                    Column(modifier = Modifier.padding(top = 8.dp), content = button)
                }
            }
        } else {
            PageWithButton(modifier = Modifier.padding(padding), button = button) {
                summary()
                if (state.status != JobStatus.QUEUED) PieceList(state)
                DetailsCard(state.details)
            }
        }
    }
}

internal fun progressTitle(state: ProgressState): String = when (state.status) {
    JobStatus.QUEUED -> "Waiting"
    JobStatus.RUNNING -> when (state.jobType) {
        JobType.SPLIT -> "Splitting"
        JobType.MERGE -> "Merging"
        JobType.SMOOTH -> "Smooth seeking"
        JobType.SET_DEFAULT_TRACKS -> "Default tracks"
    }
    JobStatus.DONE -> "${state.jobType.word} done"
    JobStatus.FAILED -> "${state.jobType.word} failed"
    JobStatus.CANCELLED -> "${state.jobType.word} cancelled"
}

private const val READING_TAKES_LONG = "This takes a few minutes for a large file."
private const val CAN_LEAVE = "You can leave this screen"

private fun stoppedText(state: ProgressState): String {
    val why = state.error?.trim()?.ifEmpty { null } ?: "The job stopped unexpectedly."
    return "${why.removeSuffix(".")}. You can try again from Jobs."
}

// ---------------------------------------------------------------- the first look: a ring

@Composable
private fun RingSummary(state: ProgressState) {
    when (state.status) {
        JobStatus.QUEUED -> {
            EmptyState(Icons.AutoMirrored.Filled.FormatListBulleted, placeText(state.line), startsText(state.line))
            NextJobCard(state.line)
        }
        JobStatus.FAILED -> EmptyState(Icons.Default.ErrorOutline, "The ${state.jobType.noun} stopped", stoppedText(state))
        else -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)
        ) {
            Ring(state)
            Text(
                state.fileName,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 16.dp)
            )
            Text(
                // While the app reads there are no figures yet
                listOfNotNull(state.phaseLabel, state.speed.takeIf { !state.isAnalyzing }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Text(
                if (state.isAnalyzing) READING_TAKES_LONG else CAN_LEAVE,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun Ring(state: ProgressState) {
    val progress by animateFloatAsState(targetValue = state.pct / 100f, label = "progress")
    val size = Modifier.size(204.dp)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(contentAlignment = Alignment.Center) {
        if (state.isAnalyzing) {
            CircularProgressIndicator(modifier = size, strokeWidth = 14.dp, trackColor = track, strokeCap = StrokeCap.Butt)
            Text("…", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        } else {
            CircularProgressIndicator(progress = { progress }, modifier = size, strokeWidth = 14.dp, trackColor = track, strokeCap = StrokeCap.Butt)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${state.pct}%", fontSize = 42.sp, fontWeight = FontWeight.Bold)
                state.secondsLeft?.let(::timeLeft)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

// ---------------------------------------------------------------- the second look: figures and blocks

@Composable
private fun FiguresSummary(state: ProgressState) {
    val blocks = state.pieces.map { it.label to it.state }
    when (state.status) {
        JobStatus.QUEUED -> {
            StatsCard(
                listOfNotNull(
                    placeWord(state.line?.place ?: 1) to "in line",
                    state.pieces.size.takeIf { it > 0 && state.jobType == JobType.SPLIT }?.let { "$it" to if (it == 1) "part" else "parts" }
                )
            ) { if (blocks.isNotEmpty()) PieceBlocks(blocks) }
            Text(startsText(state.line), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.line != null) SectionTitle("Ahead of it")
            NextJobCard(state.line)
        }
        JobStatus.FAILED -> {
            val finished = state.pieces.count { it.state == PieceState.DONE }
            val stat = if (state.jobType == JobType.SPLIT && blocks.isNotEmpty()) {
                "$finished of ${blocks.size}" to "parts kept"
            } else {
                "${state.pct}%" to "done"
            }
            StatsCard(listOf(stat)) { if (blocks.isNotEmpty()) PieceBlocks(blocks) }
            Note(stoppedText(state), title = "The ${state.jobType.noun} stopped", tone = Tone.ERROR)
        }
        else -> {
            StatsCard(
                if (state.isAnalyzing) {
                    listOfNotNull("…" to "reading", state.sourceBytes?.let { formatFileSize(it) to "file" })
                } else {
                    listOfNotNull(
                        "${state.pct}%" to "done",
                        state.secondsLeft?.let(::timeLeft)?.let { it.removeSuffix(" left") to "left" },
                        state.speed?.let { speedFigure(it) }
                    )
                }
            ) {
                if (blocks.isNotEmpty()) PieceBlocks(blocks) else if (state.isAnalyzing) ReadingMarks()
            }
            Text(state.phaseLabel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
            Text(
                when {
                    !state.isAnalyzing -> CAN_LEAVE
                    state.jobType == JobType.SPLIT -> "Cuts can only be made at some places in a video. $READING_TAKES_LONG"
                    else -> READING_TAKES_LONG
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** "118 MB/s" as the figure 118 with "MB/s" below it. */
internal fun speedFigure(speed: String): Pair<String, String> =
    if (' ' in speed) speed.substringBefore(' ') to speed.substringAfter(' ') else speed to "speed"

// ---------------------------------------------------------------- shared

private val JobType.noun get() = if (this == JobType.SPLIT || this == JobType.MERGE) word.lowercase() else "job"

internal fun placeText(line: WaitingLine?) = if (line == null) "Next in line" else "${placeWord(line.place)} in line"

internal fun startsText(line: WaitingLine?) = when {
    line == null -> "It starts in a moment."
    line.place == 2 -> "Starts when \"${line.nextName}\" is done."
    else -> "${line.place - 1} jobs come before it."
}

@Composable
private fun NextJobCard(line: WaitingLine?) {
    if (line == null) return
    AppCard {
        ListRow(
            title = line.nextName,
            subtitle = if (line.isNextRunning) "${line.nextType.word} · ${line.nextPct}%" else "${line.nextType.word} · waiting",
            lead = { LeadIcon(iconOf(line.nextType)) }
        )
        if (line.isNextRunning) ProgressLine(line.nextPct / 100f)
    }
}

@Composable
private fun PieceList(state: ProgressState) {
    if (state.pieces.isEmpty()) return
    val hasParts = state.pieces.first().label.toIntOrNull() != null
    if (LocalAppLook.current == AppLook.TEAL) SectionTitle(if (hasParts) "Parts" else "Steps")
    AppCard(spacing = 0) {
        state.pieces.forEach { piece ->
            ListRow(
                title = piece.name,
                subtitle = piece.note,
                lead = {
                    LeadIcon(
                        when (piece.state) {
                            PieceState.DONE -> Icons.Default.CheckCircle
                            PieceState.RUNNING -> iconOf(state.jobType)
                            PieceState.WAITING -> Icons.Default.HourglassEmpty
                            PieceState.FAILED -> Icons.Default.ErrorOutline
                        },
                        tint = if (piece.state == PieceState.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            )
        }
    }
}
