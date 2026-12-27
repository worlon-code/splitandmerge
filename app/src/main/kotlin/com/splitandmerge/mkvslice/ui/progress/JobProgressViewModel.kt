package com.splitandmerge.mkvslice.ui.progress

import android.content.Context
import android.content.Intent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.domain.merger.MergeFormatters
import com.splitandmerge.mkvslice.domain.merger.PartMode
import com.splitandmerge.mkvslice.domain.merger.PartModeDetector
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.PartStatus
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ProgressState(
    val jobId: String = "",
    val fileName: String = "Loading...",
    val jobType: JobType = JobType.SPLIT,
    val status: JobStatus = JobStatus.QUEUED,
    val pct: Int = 0,                       // 0..100 overall
    val phaseLabel: String = "",            // e.g. "Step 1 of 3 · Staging part 2 of 3"
    val speedFormatted: String = "—",
    val etaFormatted: String = "—",
    val phaseHint: JobPhaseHint? = null,
    val details: List<Pair<String, String>> = emptyList()
)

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

    init {
        observeJob()
    }

    private var isExactMerge: Boolean? = null

    private fun observeJob() {
        viewModelScope.launch {
            combine(
                jobDao.observeById(jobId),
                jobProgressTracker.phaseHints
            ) { jobEntity, hints ->
                Pair(jobEntity, hints[jobId])
            }.collect { (jobEntity, hint) ->
                if (jobEntity != null) {
                    val pct = jobEntity.progressPct.coerceIn(0, 100)
                    val totalParts = jobEntity.totalParts ?: (jobEntity.requestedParts ?: 1)
                    val isMerge = jobEntity.type == JobType.MERGE

                    val isSmooth = jobEntity.type == JobType.SMOOTH
                    val resolvedHint = if (jobEntity.type == JobType.SPLIT || isSmooth) hint else null

                    val statusMessage = when (resolvedHint) {
                        JobPhaseHint.Analyzing -> "Analyzing video structure"
                        // Only a smooth seeking job checks, and it has its own words
                        JobPhaseHint.Checking -> null
                        JobPhaseHint.Finalizing -> "Finalizing"
                        null -> null
                    }

                    // Compute phase label
                    val phaseLabel = if (isSmooth && jobEntity.status == JobStatus.RUNNING) {
                        smoothLabel(hint)
                    } else if (statusMessage != null && jobEntity.type == JobType.SPLIT) {
                        statusMessage
                    } else if (isMerge && jobEntity.status == JobStatus.RUNNING) {
                        val isExact = isExactMerge ?: isMergeOfExactParts().also { isExactMerge = it }
                        mergeLabel(pct, totalParts, isExact)
                    } else if (!isMerge && jobEntity.status == JobStatus.RUNNING) {
                        val current = currentPart(jobDao.getPartsForJob(jobId), totalParts)
                        "Splitting part $current of $totalParts"
                    } else {
                        when (jobEntity.status) {
                            JobStatus.QUEUED    -> "In Queue…"
                            JobStatus.CANCELLED -> "Job Cancelled"
                            JobStatus.FAILED    -> "Execution Failed"
                            JobStatus.DONE      -> "Processing Complete"
                            else                -> ""
                        }
                    }

                    // Speed: DB stores MB/s; convert to bytes/sec for the formatter. Re-encoding goes by playing time.
                    val speedBytesPerSec = ((jobEntity.speedMbs ?: 0.0) * 1024.0 * 1024.0).toLong()
                    val speedFormatted = if (isSmooth && jobEntity.status == JobStatus.RUNNING) {
                        jobEntity.speedMbs?.takeIf { it > 0 }?.let { "%.1fx".format(it) } ?: "—"
                    } else if (speedBytesPerSec > 0 && jobEntity.status == JobStatus.RUNNING)
                        MergeFormatters.formatSpeed(speedBytesPerSec)
                    else "—"

                    val etaFormatted = if ((jobEntity.etaSeconds ?: 0) > 0 && jobEntity.status == JobStatus.RUNNING)
                        MergeFormatters.formatEta(jobEntity.etaSeconds!!.toLong())
                    else "—"

                    _state.value = ProgressState(
                        jobId = jobEntity.id,
                        fileName = jobEntity.outputBaseName,
                        jobType = jobEntity.type,
                        status = jobEntity.status,
                        pct = pct,
                        phaseLabel = phaseLabel,
                        speedFormatted = speedFormatted,
                        etaFormatted = etaFormatted,
                        phaseHint = resolvedHint,
                        details = SmoothDetails.rows(jobEntity.jobDetails)
                    )
                }
            }
        }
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

/** What a smooth seeking job is doing. */
internal fun smoothLabel(hint: JobPhaseHint?): String = when (hint) {
    JobPhaseHint.Analyzing -> "Looking at the video"
    JobPhaseHint.Checking -> "Checking the fastest way on this phone"
    JobPhaseHint.Finalizing -> "Putting the tracks together"
    null -> "Re-encoding the picture"
}

/** Goes by the same percentages as the merger itself: a third for each of its three steps. */
internal fun mergeLabel(pct: Int, totalParts: Int, isExactMerge: Boolean): String {
    fun part(of: Int) = (pct * totalParts / of + 1).coerceIn(1, totalParts.coerceAtLeast(1))
    return when {
        isExactMerge -> "Merging part ${part(100)} of $totalParts"
        pct < 33 -> "Step 1 of 3 · Staging part ${part(33)} of $totalParts"
        pct < 66 -> "Step 2 of 3 · Merging"
        else -> "Step 3 of 3 · Copying to output"
    }
}
