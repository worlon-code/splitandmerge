package com.splitandmerge.mkvslice.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.splitandmerge.mkvslice.MainActivity
import com.splitandmerge.mkvslice.R
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.di.ApplicationScope
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.smooth.SmoothEncoder
import com.splitandmerge.mkvslice.domain.splitter.Splitter
import com.splitandmerge.mkvslice.engine.FfmpegEngine
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import com.splitandmerge.mkvslice.domain.progress.JobProgressTracker
import com.splitandmerge.mkvslice.domain.defaulttracks.DefaultTracksEngine
import com.splitandmerge.mkvslice.domain.defaulttracks.FILE_IS_RIGHT
import com.splitandmerge.mkvslice.domain.defaulttracks.defaultTracksJobStatus
import com.splitandmerge.mkvslice.ui.defaulttracks.whyJobFailed
import com.splitandmerge.mkvslice.ui.defaulttracks.whyNotChanged
import com.splitandmerge.mkvslice.domain.defaulttracks.model.EditSpec
import com.splitandmerge.mkvslice.data.db.DefaultTrackFileResultDao
import com.splitandmerge.mkvslice.data.db.entity.DefaultTrackFileResultEntity
import com.splitandmerge.mkvslice.data.db.entity.canBeCancelled
import com.splitandmerge.mkvslice.data.db.entity.failedIfNotEnded
import com.splitandmerge.mkvslice.data.db.entity.stoppedByTimeLimit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.long
import kotlinx.serialization.json.boolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import javax.inject.Inject
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.PartStatus
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull

@AndroidEntryPoint
class JobService : Service() {

    @Inject lateinit var jobDao: JobDao
    @Inject lateinit var splitter: Splitter
    @Inject lateinit var merger: com.splitandmerge.mkvslice.domain.merger.Merger
    @Inject lateinit var smoothEncoder: SmoothEncoder
    @Inject lateinit var ffmpegEngine: FfmpegEngine
    @Inject lateinit var startupReadyDeferred: CompletableDeferred<Unit>
    @Inject lateinit var jobProgressTracker: JobProgressTracker
    @Inject lateinit var defaultTracksEngine: DefaultTracksEngine
    @Inject lateinit var defaultTrackFileResultDao: DefaultTrackFileResultDao

    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private var wakeLock: PowerManager.WakeLock? = null

    private var isProcessing = false

    /** Set when Android ends the background work, so that the queue doesn't go on to the next job. */
    @Volatile private var timeLimitReached = false

    /** Id of the newest start request. Only touched on the main thread. */
    private var lastStartId = 0
    @Volatile private var currentJobId: String? = null
    private var currentJobType: com.splitandmerge.mkvslice.domain.model.JobType? = null

    /** Per-job coroutine handle — cancelled and joined by [cancelRunningJob] (A3). */
    private var currentJobCoroutine: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val action = intent?.action
        if (action == ACTION_CANCEL) {
            val jobIds = intent.getStringArrayExtra(EXTRA_JOB_IDS)?.toSet() ?: setOfNotNull(intent.getStringExtra(EXTRA_JOB_ID))
            serviceScope.launch {
                cancelJobs(jobIds)
                withContext(Dispatchers.Main) { if (!isProcessing) stopSelf(startId) }
            }
        } else {
            if (!isProcessing) {
                startProcessing()
            }
        }
        return START_STICKY
    }

    private fun startProcessing() {
        isProcessing = true
        timeLimitReached = false
        acquireWakeLock()

        try {
            startForeground(NOTIFICATION_ID, buildNotification("Checking for jobs...", 0))
        } catch (e: IllegalStateException) {
            // Android refuses this when the app is in the background, or has used up its hours for
            // the day. The jobs stay in the queue until the app starts the service again.
            Timber.w(e, "Not allowed to start background work")
            isProcessing = false
            releaseWakeLock()
            stopSelf()
            return
        }

        serviceScope.launch {
            // A6: wait for App.onCreate() startup sweep to complete before touching the queue.
            startupReadyDeferred.await()

            while (isActive) {
                val seenStartId = withContext(Dispatchers.Main) { lastStartId }
                val nextJob = jobDao.nextQueued()
                if (nextJob == null) {
                    // A job can be added right after the look above. Its start request finds
                    // isProcessing still true and does nothing, so look again when one came in.
                    val stopped = withContext(Dispatchers.Main) {
                        if (lastStartId == seenStartId) {
                            stopProcessing(seenStartId)
                            true
                        } else {
                            false
                        }
                    }
                    if (stopped) break else continue
                }

                currentJobId = nextJob.id
                // It may have been cancelled right after the look above
                if (jobDao.getById(nextJob.id)?.status != JobStatus.QUEUED) {
                    currentJobId = null
                    continue
                }
                currentJobType = nextJob.type
                updateNotification(jobNotificationText(nextJob, finishedParts = 0), 0)

                // Store per-job coroutine handle so cancelRunningJob() can join it (A3).
                var error: Exception? = null
                val running = serviceScope.launch {
                    try {
                        if (nextJob.type == com.splitandmerge.mkvslice.domain.model.JobType.SPLIT) {
                            splitter.runSplit(nextJob.id)
                        } else if (nextJob.type == com.splitandmerge.mkvslice.domain.model.JobType.MERGE) {
                            merger.runMerge(nextJob.id)
                        } else if (nextJob.type == com.splitandmerge.mkvslice.domain.model.JobType.SET_DEFAULT_TRACKS) {
                            runDefaultTracksJob(nextJob.id)
                        } else if (nextJob.type == com.splitandmerge.mkvslice.domain.model.JobType.SMOOTH) {
                            smoothEncoder.run(nextJob.id)
                        }
                    } catch (e: Exception) {
                        Timber.e(e, "Job failed")
                        error = e
                    }
                }
                currentJobCoroutine = running
                val notifying = serviceScope.launch { keepNotificationCurrent(nextJob.id) }

                running.join()
                notifying.cancelAndJoin()
                if (timeLimitReached) break
                // Whoever cancels a job writes its end
                if (!running.isCancelled) {
                    jobDao.getById(nextJob.id)?.failedIfNotEnded(error, System.currentTimeMillis())
                        ?.let { jobDao.upsert(it) }
                }
                currentJobId = null
                currentJobType = null
                currentJobCoroutine = null
            }
        }
    }

    /** Shows how far a job is. A change of default tracks tells the name of each file by itself. */
    private suspend fun keepNotificationCurrent(jobId: String) {
        jobDao.observeById(jobId).filterNotNull()
            .filter { it.status == JobStatus.RUNNING && it.type != JobType.SET_DEFAULT_TRACKS }
            .distinctUntilChanged { old, new -> old.progressPct == new.progressPct && old.totalParts == new.totalParts }
            .conflate()
            .collect { job ->
                val finished = if (job.type == JobType.SPLIT) jobDao.getPartsForJob(jobId).count { it.status == PartStatus.DONE } else 0
                updateNotification(jobNotificationText(job, finished), job.progressPct.coerceIn(0, 100))
                // Android drops notifications that come faster
                delay(1_000L)
            }
    }

    private suspend fun runDefaultTracksJob(jobId: String) {
        if (jobDao.getById(jobId)?.status == JobStatus.CANCELLED) return
        val rows = defaultTrackFileResultDao.getResultsForJob(jobId)
        val totalRows = rows.size
        if (totalRows == 0) {
            jobDao.updateProgress(jobId, com.splitandmerge.mkvslice.domain.model.JobStatus.DONE, 100, null, null, 0, System.currentTimeMillis())
            return
        }

        jobDao.updateProgress(jobId, com.splitandmerge.mkvslice.domain.model.JobStatus.RUNNING, 0, null, null, totalRows, System.currentTimeMillis())

        // How it went for the files that this job was to change
        val outcomes = mutableListOf<String>()
        val problems = mutableListOf<String>()
        try {
            rows.forEachIndexed { index, row ->
                if (!kotlin.coroutines.coroutineContext.isActive) {
                    throw CancellationException("Job was cancelled")
                }

                if (row.status != "PENDING") {
                    if (row.status in FILE_IS_RIGHT) outcomes += row.status
                    return@forEachIndexed
                }

                val progressPct = percentOfFiles(index, totalRows, 0)
                jobDao.updateProgress(jobId, com.splitandmerge.mkvslice.domain.model.JobStatus.RUNNING, progressPct, null, null, totalRows, System.currentTimeMillis())
                val fileText = "File ${index + 1} of $totalRows: ${row.displayName}"
                updateNotification(fileText, progressPct)
                var shownPct = progressPct
                var shownAt = SystemClock.elapsedRealtime()

                val spec = deserializeEditSpec(row.appliedSpecJson)

                jobProgressTracker.setFileProgress(row.uri, 0)
                val result = defaultTracksEngine.processFile(row.uri, spec, jobId, index) { pct ->
                    jobProgressTracker.setFileProgress(row.uri, pct)
                    val now = SystemClock.elapsedRealtime()
                    val total = percentOfFiles(index, totalRows, pct)
                    // Android drops notifications that come faster
                    if (total > shownPct && now - shownAt >= 1_000L) {
                        shownPct = total
                        shownAt = now
                        updateNotification(fileText, total)
                    }
                }
                jobProgressTracker.setFileProgress(row.uri, 100)

                val updatedRow = row.copy(
                    status = result.status,
                    reason = result.reason,
                    writeStrategy = result.writeStrategy
                )
                defaultTrackFileResultDao.insert(updatedRow)
                outcomes += result.status
                if (result.status !in FILE_IS_RIGHT) problems += whyNotChanged(result.status, result.reason)
            }

            val finished = defaultTracksJobStatus(outcomes)
            if (finished == JobStatus.FAILED) {
                jobDao.getById(jobId)?.let { jobDao.upsert(it.copy(errorMessage = whyJobFailed(problems))) }
            }
            jobDao.updateProgress(jobId, finished, 100, null, null, totalRows, System.currentTimeMillis())
            jobProgressTracker.clearFileProgress()
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                val remainingRows = defaultTrackFileResultDao.getResultsForJob(jobId)
                val updatedRows = remainingRows.map { r ->
                    if (r.status == "PENDING") {
                        r.copy(status = "SKIPPED", reason = "canceled")
                    } else {
                        r
                    }
                }
                defaultTrackFileResultDao.insertAll(updatedRows)
                jobDao.updateProgress(jobId, com.splitandmerge.mkvslice.domain.model.JobStatus.CANCELLED, 100, null, null, totalRows, System.currentTimeMillis())
                jobProgressTracker.clearFileProgress()
            }
        } catch (e: Exception) {
            Timber.e(e, "Error running default tracks job")
            jobDao.updateProgress(jobId, com.splitandmerge.mkvslice.domain.model.JobStatus.FAILED, 100, null, null, totalRows, System.currentTimeMillis())
            jobProgressTracker.clearFileProgress()
        }
    }

    private fun deserializeEditSpec(jsonString: String): EditSpec {
        val json = Json.parseToJsonElement(jsonString).jsonObject
        val audio = json["defaultAudioTrackNumber"]?.jsonPrimitive?.long ?: 0L
        val sub = json["defaultSubtitleTrackNumber"]?.jsonPrimitive?.longOrNull
        val forced = json["forcedSubtitle"]?.jsonPrimitive?.boolean ?: false
        return EditSpec(audio, sub, forced)
    }

    private fun stopProcessing(startId: Int) {
        isProcessing = false
        currentJobId = null
        currentJobCoroutine = null
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        // Keeps the service up when another start request is already on its way
        stopSelf(startId)
    }

    /** The waiting jobs go first, or the next of them would start as soon as the running one stops. */
    private suspend fun cancelJobs(jobIds: Set<String>) {
        jobIds.forEach { if (it != currentJobId) cancelWaitingJob(it) }
        currentJobId?.let { if (it in jobIds) cancelRunningJob(it) }
    }

    /** Takes a job that has not started yet out of the queue. */
    private suspend fun cancelWaitingJob(jobId: String) {
        val job = jobDao.getById(jobId) ?: return
        if (job.status != JobStatus.QUEUED) return
        Timber.i("Cancelling waiting job $jobId")
        jobDao.updateProgress(jobId, JobStatus.CANCELLED, 0, null, null, job.totalParts, System.currentTimeMillis())
    }

    /**
     * Android 15 and later call this after 6 hours of background work in a day. The service has a
     * few seconds to stop, or Android closes the app with an error.
     */
    override fun onTimeout(startId: Int, fgsType: Int) {
        Timber.w("Background time limit reached, stopping job $currentJobId")
        timeLimitReached = true
        serviceScope.launch {
            val jobId = currentJobId
            // Copying a large file can take longer to let go than Android waits
            if (jobId != null) withTimeoutOrNull(TIME_LIMIT_STOP_MS) { cancelRunningJob(jobId) }
            if (jobId != null) {
                val job = jobDao.getById(jobId)
                if (job != null && job.status != JobStatus.DONE) {
                    jobDao.upsert(job.stoppedByTimeLimit(System.currentTimeMillis()))
                }
            }
            withContext(Dispatchers.Main) {
                isProcessing = false
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    /**
     * Cancels the running job coroutine and waits for its [finally] block to complete
     * before allowing the queue loop to advance (A3). Also kills FFmpeg.
     */
    private suspend fun cancelRunningJob(jobId: String) {
        val running = currentJobCoroutine
        // The queue may have moved on since the request came in, and what follows would stop the next
        // job. A second tap on Cancel, or one that comes just as the job ends, has nothing left to do.
        if (jobId != currentJobId) return
        val job = jobDao.getById(jobId)
        if (job?.canBeCancelled() != true) return
        Timber.i("Cancelling job $jobId")
        jobProgressTracker.setPhaseHint(jobId, null)
        // Write CANCELLED status first so Merger's catch block doesn't overwrite it with FAILED.
        jobDao.updateProgress(
            jobId, JobStatus.CANCELLED, job.progressPct, null, null, job.totalParts, System.currentTimeMillis()
        )
        running?.cancel()
        // This stops every FFmpeg run, so it has to come before the queue moves on to the next job.
        ffmpegEngine.cancel("all")
        // Waits until finally{} in Merger.runMerge() completes (A3).
        running?.join()
        // A last progress update may have landed on top of the status written above
        val after = jobDao.getById(jobId)
        if (after?.status == JobStatus.RUNNING || after?.status == JobStatus.FAILED) {
            jobDao.upsert(after.copy(status = JobStatus.CANCELLED, errorMessage = null))
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock == null) {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MkvSlice::EngineWakeLock").apply {
                acquire(24 * 60 * 60 * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) it.release()
        }
        wakeLock = null
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Background Jobs",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows progress of splitting, merging and re-encoding"
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(text: String, progress: Int): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val cancelIntent = Intent(this, JobService::class.java).apply {
            action = ACTION_CANCEL
            putExtra(EXTRA_JOB_ID, currentJobId)
        }
        val cancelPendingIntent = PendingIntent.getService(
            this, 1, cancelIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = jobNotificationTitle(currentJobType, progress)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setOngoing(true)
            .setProgress(100, progress, progress == 0)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelPendingIntent)
            .build()
    }

    private fun updateNotification(text: String, progress: Int) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(text, progress))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        releaseWakeLock()
    }

    companion object {
        const val CHANNEL_ID = "job_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_CANCEL = "com.splitandmerge.mkvslice.CANCEL_JOB"
        const val EXTRA_JOB_ID = "extra_job_id"

        /** Several jobs to cancel at once, in place of [EXTRA_JOB_ID]. */
        const val EXTRA_JOB_IDS = "extra_job_ids"

        /** How long a job may take to let go when Android ends the background work. */
        private const val TIME_LIMIT_STOP_MS = 3_000L
    }
}
