package com.splitandmerge.mkvslice.domain.splitter

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.splitandmerge.mkvslice.BuildConfig
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.domain.merger.MergePathResolver
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.Manifest
import com.splitandmerge.mkvslice.domain.model.ManifestAudio
import com.splitandmerge.mkvslice.domain.model.ManifestPart
import com.splitandmerge.mkvslice.domain.model.ManifestSource
import com.splitandmerge.mkvslice.domain.model.ManifestSub
import com.splitandmerge.mkvslice.domain.model.ManifestVideo
import com.splitandmerge.mkvslice.domain.model.PartStatus
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidation
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidator
import com.splitandmerge.mkvslice.domain.storage.PartName
import com.splitandmerge.mkvslice.domain.storage.freeFileName
import com.splitandmerge.mkvslice.domain.tracks.AttachedFile
import com.splitandmerge.mkvslice.domain.tracks.extractAttachedFiles
import com.splitandmerge.mkvslice.domain.tracks.SubtitleTracks
import com.splitandmerge.mkvslice.domain.tracks.TrackChoice
import com.splitandmerge.mkvslice.engine.EngineError
import com.splitandmerge.mkvslice.engine.EngineEvent
import com.splitandmerge.mkvslice.engine.FfmpegEngine
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.engine.StreamInfo
import com.splitandmerge.mkvslice.engine.impl.FfmpegInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import com.splitandmerge.mkvslice.domain.progress.JobPhaseHint
import com.splitandmerge.mkvslice.domain.progress.JobProgressTracker
import com.splitandmerge.mkvslice.util.format.formatFileSize
import com.splitandmerge.mkvslice.util.log.jobErrorMessage
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import java.io.File
import java.util.UUID
import javax.inject.Inject

class Splitter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val jobDao: JobDao,
    private val ffprobeEngine: FfprobeEngine,
    private val ffmpegEngine: FfmpegEngine,
    private val cutPlanner: CutPlanner,
    private val manifestWriter: ManifestWriter,
    private val jobProgressTracker: JobProgressTracker,
    private val transportSplitter: com.splitandmerge.mkvslice.domain.transport.TransportSplitter,
    private val outputFolderValidator: OutputFolderValidator
) {

    suspend fun runSplit(jobId: String) = withContext(Dispatchers.IO) {
        val job = jobDao.getById(jobId) ?: return@withContext
        if (job.status == JobStatus.CANCELLED) return@withContext

        if (job.splitFormat == "BYTE") {
            transportSplitter.runSplit(jobId)
            return@withContext
        }

        var covers = emptyList<AttachedFile>()
        var createdFolder: DocumentFile? = null
        try {
            jobProgressTracker.setPhaseHint(jobId, JobPhaseHint.Analyzing)
            jobDao.updateProgress(jobId, JobStatus.RUNNING, 0, null, null, null, System.currentTimeMillis())

            // 1. Probe input
            val uri = Uri.parse(job.sourceUri)
            val probeResult = ffprobeEngine.probe(job.sourceUri)
            val leftOut = TrackChoice.leftOut(job.leftOutTracks, probeResult.streams)
            SubtitleTracks.requireSupported(probeResult.streams.filter { it.index !in leftOut })
            val keyframes = ffprobeEngine.keyframes(job.sourceUri)

            // 2. Decide cut points
            val mode = requireNotNull(job.mode) { "Split mode must be set for split jobs" }
            val plan = cutPlanner.plan(
                mode = mode,
                requestedParts = job.requestedParts,
                targetCapBytes = job.targetCapBytes ?: (9L * 1024 * 1024 * 1024),
                durationSeconds = probeResult.format.durationSeconds,
                totalSizeBytes = probeResult.format.sizeBytes,
                keyframes = keyframes
            )

            // Update DB with actual totalParts determined by the planner
            val actualTotalParts = plan.cuts.size + 1
            jobDao.updateProgress(jobId, JobStatus.RUNNING, 0, null, null, actualTotalParts, System.currentTimeMillis())

            val outDirUri = Uri.parse(job.outputDirUri)
            val outDir = if (outDirUri.scheme == "file") {
                DocumentFile.fromFile(File(outDirUri.path!!))
            } else {
                DocumentFile.fromTreeUri(context, outDirUri)
            } ?: throw IllegalStateException("Cannot access output directory")

            // The folder and the finished parts of an earlier run, if this job was interrupted
            val savedParts = if (job.outputUri == null) emptyList() else jobDao.getPartsForJob(jobId)
            val earlierFolder = if (savedParts.isEmpty()) null else findFolder(outDir, job.outputUri)
            val keep = if (earlierFolder == null) emptyMap() else keptParts(
                earlierFolder, savedParts, plan.cuts, probeResult.format.durationSeconds
            )
            jobDao.deleteParts(savedParts.filter { keep[it.index]?.id != it.id }.map { it.id })

            // Better to stop here than hours later, with a full phone and half of the parts
            checkSpace(
                outputDirUri = job.outputDirUri,
                totalBytes = (probeResult.format.sizeBytes - keep.values.sumOf { it.sizeBytes ?: 0L }).coerceAtLeast(0L),
                largestPartBytes = largestPartBytes(probeResult.format.sizeBytes, plan.partBytes)
            )

            // 3. Create or resume parts
            val manifestParts = mutableListOf<ManifestPart>()

            if (earlierFolder != null && keep.isNotEmpty()) {
                Timber.i("Resuming job $jobId: ${keep.size} of $actualTotalParts parts are finished")
                createdFolder = earlierFolder
                removeUnfinishedFiles(earlierFolder, savedParts)
            } else {
                createdFolder = outDir.createDirectory(job.outputBaseName)
                // Without a folder of its own a job can't tell its files from the user's, so it can't resume
                jobDao.setOutputUri(jobId, createdFolder?.uri?.toString())
            }
            val subfolder = createdFolder ?: outDir

            jobProgressTracker.setPhaseHint(jobId, null)

            covers = ffmpegEngine.extractAttachedFiles(
                source = FfmpegInput.pathOf(context, job.sourceUri),
                streams = probeResult.streams,
                dir = context.cacheDir,
                fonts = false // FFmpeg copies fonts by itself
            )

            // Ensure part entities exist
            var lastCut = 0.0
            // The places to cut are those of the first video track. A second one can be stored differently.
            val hasOneVideo = probeResult.streams.count { it.codecType == "video" && !it.isCover } == 1
            val keyframeAt = keyframes.associateBy { it.time }
            for ((i, cut) in plan.cuts.withIndex()) {
                val index = i + 1
                val partStart = lastCut
                val partEnd = cut
                processPart(
                    finished = keep[index],
                    jobId = jobId,
                    index = index,
                    startSec = partStart,
                    endSec = partEnd,
                    sourceUri = job.sourceUri,
                    outDir = subfolder,
                    baseName = subfolder.name ?: job.outputBaseName,
                    manifestParts = manifestParts,
                    capBytes = job.targetCapBytes,
                    totalDurationSec = probeResult.format.durationSeconds,
                    totalSizeBytes = probeResult.format.sizeBytes,
                    totalParts = actualTotalParts,
                    streams = probeResult.streams,
                    covers = covers,
                    leftOut = leftOut,
                    keepsNextKeyframe = !hasOneVideo || keyframeAt[cut]?.isNeededBefore != false
                )
                lastCut = cut
            }
            // Final part
            val index = plan.cuts.size + 1
            processPart(
                finished = keep[index],
                jobId = jobId,
                index = index,
                startSec = lastCut,
                endSec = probeResult.format.durationSeconds,
                sourceUri = job.sourceUri,
                outDir = subfolder,
                baseName = subfolder.name ?: job.outputBaseName,
                manifestParts = manifestParts,
                capBytes = job.targetCapBytes,
                totalDurationSec = probeResult.format.durationSeconds,
                totalSizeBytes = probeResult.format.sizeBytes,
                totalParts = actualTotalParts,
                streams = probeResult.streams,
                covers = covers,
                leftOut = leftOut
            )

            // 4. Emit JSON manifest
            val ffmpegVer = ffmpegEngine.version()
            val videoStream = probeResult.streams.firstOrNull { it.codecType == "video" }
            val manifest = Manifest(
                schema = 1,
                source = ManifestSource(
                    name = probeResult.format.filename,
                    size = probeResult.format.sizeBytes,
                    durationSeconds = probeResult.format.durationSeconds,
                    sha256First64MB = "", // Not implemented in v1
                    video = ManifestVideo(
                        codec = videoStream?.codecName ?: "unknown",
                        width = videoStream?.width ?: 0,
                        height = videoStream?.height ?: 0,
                        hdr = "SDR" // Extracted later if needed
                    ),
                    audio = probeResult.streams.filter { it.codecType == "audio" }
                        .map { ManifestAudio(it.codecName, it.language) },
                    subs = probeResult.streams.filter { it.codecType == "subtitle" }
                        .map { ManifestSub(it.codecName, it.language) }
                ),
                parts = manifestParts,
                ffmpegVersion = ffmpegVer,
                appVersion = BuildConfig.VERSION_NAME
            )

            manifestWriter.writeManifest(subfolder, subfolder.name ?: job.outputBaseName, manifest)

            jobDao.updateProgress(jobId, JobStatus.DONE, 100, 0.0, 0, actualTotalParts, System.currentTimeMillis())

        } catch (e: Exception) {
            Timber.e(e, "Split job failed")
            // Finished parts stay. A folder without any is only in the way.
            createdFolder?.let { if (it.listFiles().isEmpty()) it.delete() }
            // Check if cancelled vs actual error
            val currentJob = jobDao.getById(jobId)
            if (currentJob?.status != JobStatus.CANCELLED) {
                jobDao.updateProgress(jobId, JobStatus.FAILED, 0, null, null, null, System.currentTimeMillis())
                // Without a message the job screen can only say that something went wrong
                jobDao.upsert(
                    (currentJob ?: job).copy(
                        status = JobStatus.FAILED, updatedAt = System.currentTimeMillis(),
                        progressPct = 0,
                        errorMessage = jobErrorMessage(e, "Split failed")
                    )
                )
            }
        } finally {
            covers.forEach { it.file.delete() }
            jobProgressTracker.setPhaseHint(jobId, null)
        }
    }

    /** Makes one part. If it is [finished] already, it only gets its line in the list of parts. */
    private suspend fun processPart(
        finished: PartEntity?,
        jobId: String,
        index: Int,
        startSec: Double,
        endSec: Double,
        sourceUri: String,
        outDir: DocumentFile,
        baseName: String,
        manifestParts: MutableList<ManifestPart>,
        capBytes: Long?,
        totalDurationSec: Double,
        totalSizeBytes: Long,
        totalParts: Int,
        streams: List<StreamInfo>,
        covers: List<AttachedFile>,
        leftOut: Set<Int>,
        keepsNextKeyframe: Boolean = false
    ) {
        if (finished != null) {
            manifestParts.add(ManifestPart(index, finished.name, startSec, endSec, finished.sizeBytes ?: 0L))
            return
        }

        // A file that is already there may be the user's own, so write next to it
        val partName = freeFileName(outDir, PartName.of(baseName, index))

        // Find or create PartEntity
        val partId = UUID.randomUUID().toString()
        jobDao.upsertPart(PartEntity(
            id = partId,
            jobId = jobId,
            index = index,
            name = partName,
            startSec = startSec,
            endSec = endSec,
            status = PartStatus.RUNNING
        ))

        // FFmpeg writes to a real file, which is then copied to the folder that the user picked
        val tempFile = File(context.cacheDir, "$partName.tmp")
        val writtenUri: String
        val writtenName: String
        val finalSize: Long
        try {
            if (tempFile.exists()) tempFile.delete()
            val cmd = SplitCommand.build(
                source = FfmpegInput.pathOf(context, sourceUri),
                output = tempFile.absolutePath,
                startSec = startSec,
                endSec = endSec,
                isLastPart = index == totalParts,
                streams = streams,
                covers = covers,
                leftOut = leftOut,
                keepsNextKeyframe = keepsNextKeyframe
            )

            ffmpegEngine.execute(cmd).collect { event ->
                when (event) {
                    is EngineEvent.Progress -> {
                        // Update part progress
                        val currentTime = startSec + event.timeSeconds
                        val pct = ((currentTime / totalDurationSec) * 100).toInt().coerceIn(0, 99)

                        // ETA = (remaining duration in seconds) / speed
                        val remainingDurationSec = (totalDurationSec - currentTime).coerceAtLeast(0.0)
                        val speed = if (event.speed > 0) event.speed else 1.0
                        val etaSeconds = (remainingDurationSec / speed).toInt()

                        jobDao.updateProgress(
                            id = jobId,
                            status = JobStatus.RUNNING,
                            pct = pct,
                            speed = megabytesPerSecond(event.speed, totalSizeBytes, totalDurationSec),
                            eta = etaSeconds,
                            parts = totalParts,
                            now = System.currentTimeMillis()
                        )
                    }
                    is EngineEvent.Completed -> {
                        if (event.exitCode != 0) {
                            Timber.e("FFmpeg part $index error, exit code: ${event.exitCode}")
                            throw IllegalStateException("FFmpeg part $index failed with exit code ${event.exitCode}")
                        }
                    }
                    else -> {}
                }
            }

            // FFmpeg can call a part finished that has nothing in it
            if (!PartCheck.hasContent(tempFile)) {
                Timber.e("Part $index has no content: ${tempFile.length()} bytes")
                throw IllegalStateException("Part $index came out empty, so the split was stopped. Your original video is unchanged.")
            }

            // Only happens when the video has no place to cut within the limit
            if (capBytes != null && tempFile.length() > capBytes) {
                Timber.w("Part $index is larger than the limit: ${tempFile.length()} > $capBytes")
            }

            // Move temp file to final output directory
            val outDirUri = outDir.uri
            if (outDirUri.scheme == "file") {
                // Direct file operations — avoids DocumentFile.createFile() which mangles filenames
                val destFile = File(outDirUri.path!!, partName)
                if (!tempFile.renameTo(destFile)) {
                    // renameTo can fail across filesystems; fall back to copy
                    try {
                        tempFile.inputStream().use { inp -> destFile.outputStream().use { out -> inp.copyTo(out) } }
                    } catch (e: Exception) {
                        destFile.delete()
                        throw e
                    }
                }
                writtenUri = Uri.fromFile(destFile).toString()
                writtenName = partName
                finalSize = destFile.length()
            } else {
                // SAF (content://) path — use DocumentFile + ContentResolver
                val destDocFile = outDir.createFile("video/x-matroska", partName)
                    ?: throw IllegalStateException("Could not create output file for part $index")
                try {
                    val outStream = context.contentResolver.openOutputStream(destDocFile.uri)
                        ?: throw IllegalStateException("Could not write output file for part $index")
                    outStream.use { out -> tempFile.inputStream().use { it.copyTo(out) } }
                } catch (e: Exception) {
                    destDocFile.delete()
                    throw e
                }
                writtenUri = destDocFile.uri.toString()
                writtenName = destDocFile.name?.ifBlank { null } ?: partName
                // Some storage apps don't tell the size of a new file at once
                finalSize = destDocFile.length().takeIf { it > 0 } ?: tempFile.length()
            }
        } finally {
            tempFile.delete()
        }

        manifestParts.add(ManifestPart(index, writtenName, startSec, endSec, finalSize))

        // The file is complete, so it counts as finished even if the job is being cancelled
        withContext(NonCancellable) {
            jobDao.upsertPart(PartEntity(
                id = partId,
                jobId = jobId,
                index = index,
                name = writtenName,
                sourceUri = writtenUri,
                startSec = startSec,
                endSec = endSec,
                sizeBytes = finalSize,
                status = PartStatus.DONE
            ))
        }
    }

    private fun findFolder(outDir: DocumentFile, folderUri: String?): DocumentFile? =
        outDir.listFiles().firstOrNull { it.isDirectory && it.uri.toString() == folderUri }

    private fun keptParts(
        folder: DocumentFile, saved: List<PartEntity>, cuts: List<Double>, durationSec: Double
    ): Map<Int, PartEntity> {
        val sizes = folder.listFiles().associate { it.name to it.length() }
        return FinishedParts.toKeep(saved, cuts, durationSec) { sizes[it.name] }
    }

    /** A part that was being written when the phone switched off leaves a broken file behind. */
    private fun removeUnfinishedFiles(folder: DocumentFile, saved: List<PartEntity>) {
        saved.filter { it.status != PartStatus.DONE }.forEach { folder.findFile(it.name)?.delete() }
    }

    /** Each part is first written to the phone's own storage, then copied to the output folder. */
    private fun checkSpace(outputDirUri: String, totalBytes: Long, largestPartBytes: Long) {
        val onPhone = MergePathResolver.resolveUriToPath(context, outputDirUri) != null
        val needed = largestPartBytes + if (onPhone) totalBytes else 0L
        val free = context.cacheDir.usableSpace
        if (free < needed) throw EngineError.InsufficientStorage(needed, free)

        if (!onPhone) {
            // A memory card or another app's storage. A folder that doesn't tell is given a try.
            val result = outputFolderValidator.validate(outputDirUri, totalBytes, assumePermissionPersisted = false)
            if (result is OutputFolderValidation.InsufficientSpace) {
                throw IllegalStateException(
                    "Insufficient storage: the parts need ${formatFileSize(result.needed)} in the output folder, " +
                        "and only ${formatFileSize(result.have)} is free there."
                )
            }
        }
    }

    companion object {
        /** About how big the largest part gets, with some room to spare. */
        internal fun largestPartBytes(totalBytes: Long, partBytes: List<Long>): Long =
            ((partBytes.maxOrNull() ?: totalBytes) * 1.1).toLong().coerceIn(0L, totalBytes)

        /** FFmpeg says how many seconds of video it handles per second. */
        internal fun megabytesPerSecond(speed: Double, totalBytes: Long, durationSec: Double): Double? =
            if (speed <= 0 || durationSec <= 0) null else speed * totalBytes / durationSec / (1024 * 1024)
    }
}
