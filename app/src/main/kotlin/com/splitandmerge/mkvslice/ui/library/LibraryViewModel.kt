package com.splitandmerge.mkvslice.ui.library

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.service.JobService
import com.splitandmerge.mkvslice.data.db.DefaultTrackFileResultDao
import com.splitandmerge.mkvslice.domain.defaulttracks.FlagJournal
import com.splitandmerge.mkvslice.domain.defaulttracks.RollbackResult
import com.splitandmerge.mkvslice.platform.io.FileSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface LibraryIntent {
    data class RowTapped(val jobId: String) : LibraryIntent
    data class RetryJob(val jobId: String) : LibraryIntent
    data class ResumeJob(val jobId: String) : LibraryIntent
    data class DeleteJob(val jobId: String) : LibraryIntent
    /** Stops the ones that run and takes the ones that wait out of the queue. */
    data class CancelJobs(val jobIds: List<String>) : LibraryIntent
    /** Takes the ones that ended off the list. Their videos stay. */
    data class DeleteJobs(val jobIds: List<String>) : LibraryIntent
    /** Takes every finished job off the list. Its videos stay. */
    data object ClearFinished : LibraryIntent
}

data class LibraryState(
    val jobs: List<Job> = emptyList(),
    val isInitialLoad: Boolean = true
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val jobDao: JobDao,
    private val defaultTrackFileResultDao: DefaultTrackFileResultDao,
    private val fileSystem: FileSystem,
    @ApplicationContext private val context: Context
) : ViewModel() {

    data class OrphanJournal(
        val cacheFile: java.io.File,
        val jobId: String,
        val fileIndex: Int,
        val displayName: String,
        val uri: String
    )

    private val _orphanJournals = MutableStateFlow<List<OrphanJournal>>(emptyList())
    val orphanJournals: StateFlow<List<OrphanJournal>> = _orphanJournals

    private val dismissedJournals = mutableSetOf<String>()

    private val _rollbackMessages = Channel<String>(Channel.BUFFERED)
    val rollbackMessages = _rollbackMessages.receiveAsFlow()

    // A job at work has a journal too, so this only asks about journals while nothing is running
    private var isJobRunning = true

    private fun checkForOrphanJournals() {
        viewModelScope.launch { _orphanJournals.value = if (isJobRunning) emptyList() else findOrphanJournals() }
    }

    private suspend fun findOrphanJournals(): List<OrphanJournal> {
        val files = context.cacheDir.listFiles { _, name ->
            name.startsWith("defaulttracks_") && name.endsWith(".journal")
        } ?: emptyArray()

        return files.filter { it.name !in dismissedJournals }.mapNotNull { file ->
            val parts = file.name.removePrefix("defaulttracks_").removeSuffix(".journal").split("_")
            val fileIndex = parts.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
            val row = defaultTrackFileResultDao.getResultsForJob(parts[0]).getOrNull(fileIndex)
            if (row == null) {
                // Its job was deleted, so nothing tells which video these bytes belong to
                file.delete()
                null
            } else {
                OrphanJournal(file, parts[0], fileIndex, row.displayName, row.uri)
            }
        }
    }

    fun performRollback(orphan: OrphanJournal) {
        dismissOrphanDialog(orphan)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                fileSystem.openFileDescriptor(orphan.uri, "rw")?.use {
                    FlagJournal(context.cacheDir, orphan.jobId, orphan.fileIndex).rollback(it)
                }
            }
            timber.log.Timber.i("Rollback of an interrupted change: ${result?.javaClass?.simpleName ?: "file can't be opened"}")
            _rollbackMessages.send(
                if (result is RollbackResult.SUCCESS) {
                    "${orphan.displayName} is back to its original state"
                } else {
                    "${orphan.displayName} could not be rolled back. It has changed since, or can't be opened."
                }
            )
        }
    }

    fun dismissOrphanDialog(orphan: OrphanJournal) {
        dismissedJournals.add(orphan.cacheFile.name)
        checkForOrphanJournals()
    }

    sealed class NavCommand {
        object DoNothing : NavCommand()
        data class ToProgress(val jobId: String) : NavCommand()
        data class ToSplitResult(val jobId: String) : NavCommand()
        data class ToMergeResult(val jobId: String) : NavCommand()
        data class ToDetailSheet(val jobId: String, val status: JobStatus) : NavCommand()
    }

    private val _navigationEvents = Channel<NavCommand>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    val state: StateFlow<LibraryState> = combine(
            jobDao.observeAll(),
            jobDao.observeFinishedParts(),
            jobDao.observeJobFiles().onStart { emit(emptyList()) }
        ) { entities, finished, files ->
            val finishedParts = finished.associate { it.jobId to it.parts }
            val filesOf = files.associateBy { it.jobId }
            val jobList = entities.map { entity ->
                Job(
                    id = entity.id,
                    type = entity.type,
                    status = entity.status,
                    createdAt = entity.createdAt,
                    updatedAt = entity.updatedAt,
                    inputPathUri = entity.sourceUri,
                    outputPathUri = entity.outputDirUri,
                    outputBaseName = entity.outputBaseName,
                    mode = entity.mode,
                    requestedParts = entity.requestedParts,
                    maxPartBytes = entity.targetCapBytes,
                    manifestPath = entity.manifestPath,
                    errorDetails = entity.errorMessage,
                    details = entity.jobDetails,
                    progress = entity.progressPct / 100f,
                    totalParts = entity.totalParts,
                    // Without the folder, as in jobs from older versions, there is nothing to go on from
                    finishedParts = if (entity.type == JobType.SPLIT && entity.outputUri != null) {
                        finishedParts[entity.id] ?: 0
                    } else {
                        0
                    },
                    etaSeconds = entity.etaSeconds,
                    files = filesOf[entity.id]?.files ?: 0,
                    bytes = filesOf[entity.id]?.bytes
                )
            }
            LibraryState(jobs = jobList, isInitialLoad = false)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = LibraryState(jobs = emptyList(), isInitialLoad = true)
        )

    val jobs: StateFlow<List<Job>> = state
        .map { it.jobs }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            jobDao.observeAll()
                .map { jobs -> jobs.any { it.status == JobStatus.RUNNING } }
                .distinctUntilChanged()
                .collect {
                    isJobRunning = it
                    checkForOrphanJournals()
                }
        }
    }

    fun handleIntent(intent: LibraryIntent) {
        viewModelScope.launch {
            when (intent) {
                is LibraryIntent.RowTapped -> {
                    val job = jobDao.getById(intent.jobId) ?: return@launch
                    val command = when (job.status) {
                        // A waiting job opens too, so that it can be cancelled there
                        JobStatus.QUEUED, JobStatus.RUNNING -> NavCommand.ToProgress(job.id)
                        JobStatus.DONE -> when (job.type) {
                            JobType.SPLIT -> NavCommand.ToSplitResult(job.id)
                            // Both make one new video, so they share the page
                            JobType.MERGE, JobType.SMOOTH -> NavCommand.ToMergeResult(job.id)
                            // It changes files in place, so it has no result page
                            JobType.SET_DEFAULT_TRACKS -> NavCommand.ToDetailSheet(job.id, job.status)
                        }
                        JobStatus.CANCELLED, JobStatus.FAILED -> NavCommand.ToDetailSheet(job.id, job.status)
                    }
                    _navigationEvents.send(command)
                }
                is LibraryIntent.RetryJob -> {
                    jobDao.requeueJob(intent.jobId, System.currentTimeMillis())
                    startQueue()
                }
                is LibraryIntent.ResumeJob -> {
                    jobDao.requeueJob(intent.jobId, System.currentTimeMillis(), resume = true)
                    startQueue()
                }
                is LibraryIntent.DeleteJob -> {
                    jobDao.deleteById(intent.jobId)
                }
                is LibraryIntent.CancelJobs -> {
                    val cancel = Intent(context, JobService::class.java).apply {
                        action = JobService.ACTION_CANCEL
                        putExtra(JobService.EXTRA_JOB_IDS, intent.jobIds.toTypedArray())
                    }
                    context.startService(cancel)
                }
                // Older Android takes at most 999 values in one statement
                is LibraryIntent.DeleteJobs -> intent.jobIds.chunked(500).forEach { jobDao.deleteEnded(it) }
                LibraryIntent.ClearFinished -> jobDao.deleteFinished()
            }
        }
    }

    /** Has [JobService] look for waiting jobs. */
    private fun startQueue() {
        val serviceIntent = Intent(context, JobService::class.java)
        try {
            context.startForegroundService(serviceIntent)
        } catch (e: Exception) {
            context.startService(serviceIntent)
        }
    }
}
