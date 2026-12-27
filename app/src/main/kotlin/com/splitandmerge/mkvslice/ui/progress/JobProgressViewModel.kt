package com.splitandmerge.mkvslice.ui.progress

import android.content.Context
import android.content.Intent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.domain.merger.MergeFormatters
import com.splitandmerge.mkvslice.domain.merger.PartMode
import com.splitandmerge.mkvslice.domain.merger.PartModeDetector
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.PartStatus
import com.splitandmerge.mkvslice.domain.storage.savedFile
import com.splitandmerge.mkvslice.service.JobService
import com.splitandmerge.mkvslice.domain.progress.JobPhaseHint
import com.splitandmerge.mkvslice.domain.progress.JobProgressTracker
import com.splitandmerge.mkvslice.domain.smooth.SmoothDetails
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ProgressState(
    val jobId: String = "",
    val fileName: String = "",
    val jobType: JobType = JobType.SPLIT,
    val status: JobStatus = JobStatus.QUEUED,
    val pct: Int = 0,                       // 0..100 overall
    val phaseLabel: String = "",            // "Part 2 of 3", or the step of a job without parts
    val speed: String? = null,              // "118 MB/s", or "1.5x" when a video is re-encoded
    val secondsLeft: Int? = null,
    val phaseHint: JobPhaseHint? = null,
    val pieces: List<Piece> = emptyList(),
    val line: WaitingLine? = null,          // only for a job that waits
    val sourceBytes: Long? = null,
    val error: String? = null,
    val details: List<Pair<String, String>> = emptyList()
) {
    val isAnalyzing get() = phaseHint == JobPhaseHint.Analyzing || phaseHint == JobPhaseHint.Checking
}

@HiltViewModel
class JobProgressViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val jobDao: JobDao,
    private val jobProgressTracker: JobProgressTracker,
    private val partModeDetector: PartModeDetector,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(ProgressState())
    val state: StateFlow<ProgressState> = _state.asStateFlow()

    private val jobId: String = checkNotNull(savedStateHandle.get<String>("jobId"))

    private var isExactMerge: Boolean? = null

    private val sourceBytes = MutableStateFlow<Long?>(null)

    // After the values above, because the work starts at once and reads them
    init {
        observeJob()
    }

    private fun observeJob() {
        viewModelScope.launch {
            combine(
                jobDao.observeById(jobId),
                jobProgressTracker.phaseHints,
                jobDao.observeAll().map { waitingLine(it, jobId) }.onStart { emit(null) }.distinctUntilChanged(),
                sourceBytes
            ) { job, hints, line, bytes -> job?.let { stateOf(it, hints[jobId], line, bytes) } }
                .collect { if (it != null) _state.value = it }
        }
        viewModelScope.launch {
            val job = jobDao.getById(jobId) ?: return@launch
            if (job.type == JobType.SPLIT) sourceBytes.value = withContext(Dispatchers.IO) { sizeOf(job.sourceUri) }
        }
    }

    private suspend fun stateOf(job: JobEntity, hint: JobPhaseHint?, line: WaitingLine?, bytes: Long?): ProgressState {
        val pct = job.progressPct.coerceIn(0, 100)
        val total = job.totalParts ?: job.requestedParts ?: 1
        val isRunning = job.status == JobStatus.RUNNING
        // A merge and a change of default tracks have no such steps
        val ownHint = if (job.type == JobType.SPLIT || job.type == JobType.SMOOTH) hint else null
        val isExact = job.type == JobType.MERGE && (isExactMerge ?: isMergeOfExactParts().also { isExactMerge = it })
        val parts = if (job.type == JobType.SPLIT || isExact) jobDao.getPartsForJob(jobId) else emptyList()

        val label = when (job.status) {
            JobStatus.RUNNING -> when (job.type) {
                JobType.SPLIT -> splitLabel(ownHint, parts, total)
                JobType.MERGE -> mergeLabel(pct, total, isExact)
                JobType.SMOOTH -> smoothLabel(ownHint)
                JobType.SET_DEFAULT_TRACKS -> "Changing default tracks"
            }
            JobStatus.QUEUED -> "Waiting"
            JobStatus.CANCELLED -> "Cancelled"
            JobStatus.FAILED -> "Failed"
            JobStatus.DONE -> "Done"
        }

        // The database has MB/s. Re-encoding goes by playing time.
        val speed = job.speedMbs?.takeIf { isRunning && it > 0 }?.let {
            if (job.type == JobType.SMOOTH) "%.1fx".format(it) else MergeFormatters.formatSpeed((it * 1024.0 * 1024.0).toLong())
        }

        return ProgressState(
            jobId = job.id,
            fileName = job.outputBaseName,
            jobType = job.type,
            status = job.status,
            pct = pct,
            phaseLabel = label,
            speed = speed,
            secondsLeft = job.etaSeconds?.takeIf { isRunning && it > 0 },
            phaseHint = ownHint,
            pieces = piecesOf(job, parts, ownHint, isExact),
            line = line,
            sourceBytes = bytes,
            error = job.errorMessage,
            details = SmoothDetails.rows(job.jobDetails)
        )
    }

    private fun sizeOf(address: String): Long? = try {
        savedFile(context, address)?.length()?.takeIf { it > 0 }
    } catch (e: Exception) {
        null
    }

    private suspend fun isMergeOfExactParts(): Boolean = withContext(Dispatchers.IO) {
        jobDao.getPartsForJob(jobId).firstOrNull()?.sourceUri
            ?.let { partModeDetector.detectMode(it) == PartMode.MKVSLICE } ?: false
    }

    /**
     * Sends ACTION_CANCEL to [JobService] for the running job (A1).
     * Does NOT touch the DB — JobService writes the CANCELLED status after
     * cancelAndJoin completes, so the DB observer in the screen drives navigation.
     */
    fun cancelJob() {
        val intent = Intent(context, JobService::class.java).apply {
            action = JobService.ACTION_CANCEL
            putExtra(JobService.EXTRA_JOB_ID, jobId)
        }
        context.startService(intent)
    }
}

/** The part that is being made: the one marked so, or else the one after the finished parts. */
internal fun currentPart(parts: List<PartEntity>, totalParts: Int): Int {
    val running = parts.firstOrNull { it.status == PartStatus.RUNNING }?.index
    return (running ?: (parts.count { it.status == PartStatus.DONE } + 1)).coerceIn(1, totalParts.coerceAtLeast(1))
}

internal fun splitLabel(hint: JobPhaseHint?, parts: List<PartEntity>, totalParts: Int): String = when (hint) {
    JobPhaseHint.Analyzing -> "Finding where to cut…"
    JobPhaseHint.Finalizing -> "Finishing up"
    else -> "Part ${currentPart(parts, totalParts)} of $totalParts"
}

/** What a smooth seeking job is doing. */
internal fun smoothLabel(hint: JobPhaseHint?): String = when (hint) {
    JobPhaseHint.Analyzing -> "Looking at the video"
    JobPhaseHint.Checking -> "Checking the fastest way on this phone"
    JobPhaseHint.Finalizing -> "Putting the tracks together"
    null -> "Re-encoding the picture"
}

/** Goes by the same percentages as the merger itself: a third for each of its three steps. */
internal fun mergeLabel(pct: Int, totalParts: Int, isExactMerge: Boolean): String {
    return when {
        isExactMerge -> "Part ${partAt(pct, totalParts, of = 100)} of $totalParts"
        pct < 33 -> "Step 1 of 3 · Copying part ${partAt(pct, totalParts, of = 33)} of $totalParts"
        pct < 66 -> "Step 2 of 3 · Joining the parts"
        else -> "Step 3 of 3 · Saving the new file"
    }
}
