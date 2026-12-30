package com.splitandmerge.mkvslice.domain.smooth

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import androidx.documentfile.provider.DocumentFile
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.domain.merger.MergePathResolver
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.progress.JobPhaseHint
import com.splitandmerge.mkvslice.domain.progress.JobProgressTracker
import com.splitandmerge.mkvslice.domain.splitter.PartCheck
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidation
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidator
import com.splitandmerge.mkvslice.domain.storage.freeFileName
import com.splitandmerge.mkvslice.domain.tracks.AttachedFile
import com.splitandmerge.mkvslice.domain.tracks.extractAttachedFiles
import com.splitandmerge.mkvslice.engine.EngineError
import com.splitandmerge.mkvslice.engine.EngineEvent
import com.splitandmerge.mkvslice.engine.FfmpegEngine
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.impl.FfmpegInput
import com.splitandmerge.mkvslice.util.format.formatFileSize
import com.splitandmerge.mkvslice.util.log.jobErrorMessage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.OutputStream
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * Makes a new copy of a video in which a player can jump anywhere at once. It is the only job that
 * re-encodes, and only the picture. The original is never touched.
 */
class SmoothEncoder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val jobDao: JobDao,
    private val ffprobeEngine: FfprobeEngine,
    private val ffmpegEngine: FfmpegEngine,
    private val jobProgressTracker: JobProgressTracker,
    private val outputFolderValidator: OutputFolderValidator,
    private val settingsRepository: SettingsRepository,
    private val decoderTrial: DecoderTrial,
    internal val chipEncoder: ChipEncoder
) {

    suspend fun run(jobId: String) = withContext(Dispatchers.IO) {
        val job = jobDao.getById(jobId) ?: return@withContext
        if (job.status == JobStatus.CANCELLED) return@withContext

        val picture = File(context.cacheDir, "smooth_picture.ts")
        val result = File(context.cacheDir, "smooth_result.mkv")
        var covers = emptyList<AttachedFile>()
        val began = System.nanoTime()
        val heatAtStart = heat()
        try {
            jobProgressTracker.setPhaseHint(jobId, JobPhaseHint.Analyzing)
            jobDao.updateProgress(jobId, JobStatus.RUNNING, 0, null, null, null, System.currentTimeMillis())

            val probe = ffprobeEngine.probeForEncoding(job.sourceUri)
            val encoders = PhoneEncoder.all()
            logSource(probe)
            SmoothCheck.problem(probe, encoders)?.let { throw SmoothException("This video can't be re-encoded here. $it") }
            val ways = EncoderChoice.ways(probe, SmoothSize.of(job.smoothSize), encoders)
            checkSpace(job, EncoderChoice.resultBytes(probe, ways))
            checkOtherTracks(job, probe, result)
            val oldKeyframes = ffprobeEngine.keyframes(job.sourceUri).map { it.time }

            val video = SmoothCommand.mainVideo(probe.streams)
            var used = ways.first()
            var choice = DecoderChoice(DecoderChoice.CHIP_ALONE)
            // Only called with the picture in place
            val finish: suspend () -> Unit = {
                jobProgressTracker.setPhaseHint(jobId, JobPhaseHint.Finalizing)
                covers.forEach { it.file.delete() }
                covers = ffmpegEngine.extractAttachedFiles(
                    source = FfmpegInput.pathOf(context, job.sourceUri),
                    streams = probe.streams,
                    dir = context.cacheDir,
                    fonts = false // FFmpeg copies fonts by itself
                )
                join(job, probe, picture, covers, result)
                picture.delete()
                checkResult(result, probe, oldKeyframes)
            }

            val chipDidIt = chipEncoder.canTake(probe) && onTheChipAlone(job, probe, used, picture, finish) {
                jobDao.setDetails(jobId, SmoothDetails.of(video, choice, used))
            }
            if (!chipDidIt) {
                choice = decoderTrial.choose(
                    probe, ways.first(), FfmpegInput.pathOf(context, job.sourceUri), picture
                ) { jobProgressTracker.setPhaseHint(jobId, JobPhaseHint.Checking) }

                jobProgressTracker.setPhaseHint(jobId, null)
                val keep: suspend (SmoothWay) -> Unit = { way ->
                    used = way
                    jobDao.setDetails(jobId, SmoothDetails.of(video, choice, way))
                }
                try {
                    encodePicture(job, probe, ways, choice.decoder, picture, keep)
                } catch (e: SmoothException) {
                    if (choice.decoder != Av1Decoder.CHIP) throw e
                    Timber.w("The chip could not read this video, so dav1d does")
                    decoderTrial.chipFailed(probe, ways.first())
                    choice = DecoderChoice(Av1Decoder.DAV1D, DecoderChoice.Reason.CHIP_FAILED)
                    encodePicture(job, probe, ways, Av1Decoder.DAV1D, picture, keep)
                }
                finish()
            }

            // Saving can move the file, so its size is read first
            val resultBytes = result.length()
            val saved = save(job, result)
            val taken = (System.nanoTime() - began) / 1e9
            Timber.i(
                "Done in %.0f s, %.2f times real time, %d MB, heat %s at the start and %s at the end",
                taken, probe.format.durationSeconds / taken, resultBytes / 1_000_000,
                heatAtStart, heat()
            )
            jobDao.setDetails(jobId, SmoothDetails.of(video, choice, used, taken))
            // The file is complete, so the job is finished even if it is being cancelled
            withContext(NonCancellable) {
                jobDao.setOutputUri(jobId, saved.toString())
                jobDao.updateProgress(jobId, JobStatus.DONE, 100, 0.0, 0, null, System.currentTimeMillis())
            }
        } catch (e: Exception) {
            Timber.e(e, "Smooth seeking job failed")
            val currentJob = jobDao.getById(jobId)
            if (currentJob?.status != JobStatus.CANCELLED) {
                jobDao.updateProgress(jobId, JobStatus.FAILED, 0, null, null, null, System.currentTimeMillis())
                jobDao.upsert(
                    (currentJob ?: job).copy(
                        status = JobStatus.FAILED, updatedAt = System.currentTimeMillis(),
                        progressPct = 0,
                        errorMessage = jobErrorMessage(e, "Re-encoding failed")
                    )
                )
            }
        } finally {
            picture.delete()
            result.delete()
            covers.forEach { it.file.delete() }
            jobProgressTracker.setPhaseHint(jobId, null)
        }
    }

    /**
     * Tries the fastest way, up to a new video that passed its check. False when it did not work, and then
     * nothing of it is left. FFmpeg gets its turn after that.
     */
    private suspend fun onTheChipAlone(
        job: JobEntity, probe: ProbeResult, way: SmoothWay, picture: File, finish: suspend () -> Unit, onStart: suspend () -> Unit
    ): Boolean {
        jobProgressTracker.setPhaseHint(job.id, null)
        onStart()
        Timber.i("Encoding the picture with %s at %d bits per second, on the chip alone", way.codec, way.bitsPerSecond)
        val started = System.nanoTime()
        try {
            chipEncoder.encode(job.sourceUri, probe, way, picture) { seconds, speed ->
                showProgress(job.id, seconds, probe.format.durationSeconds, speed)
            }
            val taken = (System.nanoTime() - started) / 1e9
            val old = SmoothCommand.mainVideo(probe.streams)
            val new = SmoothCommand.mainVideo(ffprobeEngine.probe(picture.path).streams)
            check(new.width == old.width && new.height == old.height) { "the picture became ${new.width} x ${new.height}" }
            finish()
            rememberSpeed(probe, taken)
            return true
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            if (e is EngineError.InsufficientStorage) throw e
            Timber.w(e, "The chip alone could not do it, so FFmpeg does")
            picture.delete()
            return false
        }
    }

    /**
     * Tries the [ways] in order. The next one only gets its turn when the last one failed at the start: an
     * encoder that refuses a video does so at once, and a failure hours later has another cause.
     */
    private suspend fun encodePicture(
        job: JobEntity, probe: ProbeResult, ways: List<SmoothWay>, decoder: String?, picture: File,
        onAttempt: suspend (SmoothWay) -> Unit
    ) {
        var problem = ""
        for (way in ways) {
            Timber.i(
                "Encoding the picture with %s at %d bits per second, reading it with %s",
                way.codec, way.bitsPerSecond, decoder ?: "FFmpeg"
            )
            onAttempt(way)
            val started = System.nanoTime()
            var reached = 0.0
            val command = SmoothCommand.encodePicture(
                source = FfmpegInput.pathOf(context, job.sourceUri),
                output = picture.absolutePath,
                streams = probe.streams,
                codec = way.codec,
                videoBitsPerSecond = way.bitsPerSecond,
                decoder = decoder
            )
            val end = try {
                runUnlessStuck(command, probe) { seconds, speed ->
                    reached = seconds
                    showProgress(job.id, seconds, probe.format.durationSeconds, speed)
                }
            } catch (e: TimeoutCancellationException) {
                // This job itself can have been cancelled too
                currentCoroutineContext().ensureActive()
                Timber.w("%s stopped after %.1f seconds of video", way.codec, reached)
                null
            }
            if (end?.exitCode == 0) {
                rememberSpeed(probe, (System.nanoTime() - started) / 1e9)
                return
            }
            problem = when {
                end == null -> "The phone's encoder stopped answering."
                // Not one picture came out, so the encoder never had its turn
                end.couldNotDecode && reached == 0.0 -> "The picture of this video can't be read on this phone."
                else -> "The phone's encoder can't handle this video."
            }
            Timber.w("That attempt failed after %.1f s of video, exit code %s: %s", reached, end?.exitCode, problem)
            if (reached > EARLY_SECONDS) break
        }
        throw SmoothException("$problem Your original video is unchanged.")
    }

    /** How FFmpeg ended. Throws [TimeoutCancellationException] when nothing moves for a while. */
    @OptIn(FlowPreview::class)
    private suspend fun runUnlessStuck(
        command: List<String>, probe: ProbeResult, onProgress: suspend (seconds: Double, speed: Double) -> Unit
    ): EngineEvent.Completed {
        var end = EngineEvent.Completed(-1)
        var last = -1.0
        val length = probe.format.durationSeconds
        ffmpegEngine.execute(command)
            // FFmpeg keeps telling the time when its encoder has stopped. It is then the same time every time
            .filter { it !is EngineEvent.Progress || it.timeSeconds > last }
            .timeout(STUCK_SECONDS.seconds)
            .collect { event ->
                when (event) {
                    is EngineEvent.Progress -> {
                        last = event.timeSeconds
                        val late = if (last > length + 1) probe.format.startTime else 0.0
                        onProgress((last - late).coerceIn(0.0, length), event.speed)
                    }
                    is EngineEvent.Completed -> end = event
                    else -> {}
                }
            }
        return end
    }

    private suspend fun showProgress(jobId: String, seconds: Double, length: Double, speed: Double) {
        jobDao.updateProgress(
            id = jobId,
            status = JobStatus.RUNNING,
            // The rest is for putting the tracks together
            pct = (seconds / length * PICTURE_PERCENT).toInt().coerceIn(0, PICTURE_PERCENT),
            speed = speed.takeIf { it > 0 },
            eta = if (speed > 0) ((length - seconds) / speed).toInt() else null,
            parts = null,
            now = System.currentTimeMillis()
        )
    }

    private fun logSource(probe: ProbeResult) {
        val video = probe.streams.firstOrNull { it.codecType == "video" && !it.isCover } ?: return
        Timber.i(
            "Source: %s %s, %sx%s, %s fps, %.0f s, %d MB",
            video.codecName, video.pixelFormat, video.width, video.height, video.frameRate,
            probe.format.durationSeconds, probe.format.sizeBytes / 1_000_000
        )
    }

    /** How hot Android says the phone is, from 0 to 6, where it says. */
    private fun heat(): String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        context.getSystemService(PowerManager::class.java)?.currentThermalStatus?.toString() ?: "unknown"
    } else {
        "unknown"
    }

    /** The next video gets a time that fits this phone. */
    private suspend fun rememberSpeed(probe: ProbeResult, seconds: Double) {
        // Getting started takes a second or so, which says nothing about a film
        if (probe.format.durationSeconds < 20 || seconds <= 1) return
        settingsRepository.setSmoothPixelsPerSecond((SmoothTime.pixels(probe) / seconds).toLong())
    }

    private suspend fun checkOtherTracks(job: JobEntity, probe: ProbeResult, output: File) {
        if (probe.streams.none { it.codecType == "audio" || it.codecType == "subtitle" || it.codecType == "attachment" }) return
        val command = SmoothCommand.tryTheOtherTracks(FfmpegInput.pathOf(context, job.sourceUri), output.absolutePath, probe.streams)
        val exitCode = exitCodeOf(command)
        output.delete()
        if (exitCode != 0) throw SmoothException("MKV files can't hold one of this video's sound or subtitle tracks, so it was left as it is.")
    }

    private suspend fun join(job: JobEntity, probe: ProbeResult, picture: File, covers: List<AttachedFile>, result: File) {
        val command = SmoothCommand.join(
            picture = picture.absolutePath,
            source = FfmpegInput.pathOf(context, job.sourceUri),
            output = result.absolutePath,
            streams = probe.streams,
            covers = covers
        )
        val exitCode = exitCodeOf(command)
        if (exitCode != 0) {
            throw SmoothException("The new picture and the other tracks could not be put together (exit code $exitCode). Your original video is unchanged.")
        }
    }

    private suspend fun exitCodeOf(command: List<String>): Int {
        var exitCode = -1
        ffmpegEngine.execute(command).collect { if (it is EngineEvent.Completed) exitCode = it.exitCode }
        return exitCode
    }

    /** The user may delete the original after this, so the new file is looked at before it is called good. */
    private suspend fun checkResult(result: File, before: ProbeResult, oldKeyframes: List<Double>) {
        val problem = if (!PartCheck.hasContent(result)) "it came out empty" else {
            SmoothResult.problem(before, oldKeyframes, ffprobeEngine.probe(result.path), ffprobeEngine.keyframes(result.path).map { it.time })
        }
        if (problem != null) throw SmoothException("The new video was not kept, because $problem. Your original video is unchanged.")
    }

    /** The picture and the result are on the phone at the same time, and so are the result and its copy. */
    private fun checkSpace(job: JobEntity, resultBytes: Long) {
        val needed = (resultBytes * 2.1).toLong()
        val free = context.cacheDir.usableSpace
        if (free < needed) throw EngineError.InsufficientStorage(needed, free)

        if (MergePathResolver.resolveUriToPath(context, job.outputDirUri) == null) {
            // A memory card or another app's storage. A folder that doesn't tell is given a try
            val folder = outputFolderValidator.validate(job.outputDirUri, resultBytes, assumePermissionPersisted = false)
            if (folder is OutputFolderValidation.InsufficientSpace) {
                throw IllegalStateException(
                    "Insufficient storage: the new video needs ${formatFileSize(folder.needed)} in the output folder, " +
                        "and only ${formatFileSize(folder.have)} is free there."
                )
            }
        }
    }

    /** Puts the [result] in the user's folder, next to whatever is there already. */
    private suspend fun save(job: JobEntity, result: File): Uri {
        val folderUri = Uri.parse(job.outputDirUri)
        val isFile = folderUri.scheme == "file"
        val folder = (if (isFile) DocumentFile.fromFile(File(folderUri.path!!)) else DocumentFile.fromTreeUri(context, folderUri))
            ?: throw IllegalStateException("Cannot access output directory")
        val name = freeFileName(folder, "${job.outputBaseName}.mkv")
        if (isFile) {
            val file = File(folderUri.path!!, name)
            if (!result.renameTo(file)) {
                try {
                    file.outputStream().use { copy(result, it) }
                } catch (e: Exception) {
                    file.delete()
                    throw e
                }
            }
            return Uri.fromFile(file)
        }
        val file = folder.createFile("video/x-matroska", name) ?: throw IllegalStateException("Could not create the new video in the output folder")
        try {
            val out = context.contentResolver.openOutputStream(file.uri) ?: throw IllegalStateException("Could not write the new video")
            out.use { copy(result, it) }
        } catch (e: Exception) {
            file.delete()
            throw e
        }
        return file.uri
    }

    /** Several gigabytes take minutes, and Cancel has to work meanwhile. */
    private suspend fun copy(from: File, to: OutputStream) {
        val buffer = ByteArray(1 shl 20)
        from.inputStream().use { input ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                to.write(buffer, 0, count)
            }
        }
    }

    companion object {
        /** How much of the bar the picture gets. */
        internal const val PICTURE_PERCENT = 95

        private const val STUCK_SECONDS = 120
        private const val EARLY_SECONDS = 10.0
    }
}

/** Its message is for the user. */
class SmoothException(message: String) : Exception(message)
