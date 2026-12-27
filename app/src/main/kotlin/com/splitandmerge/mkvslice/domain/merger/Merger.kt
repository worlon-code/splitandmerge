package com.splitandmerge.mkvslice.domain.merger

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.tracks.AttachedFile
import com.splitandmerge.mkvslice.domain.tracks.SubtitleTracks
import com.splitandmerge.mkvslice.domain.tracks.extractAttachedFiles
import com.splitandmerge.mkvslice.engine.EngineEvent
import com.splitandmerge.mkvslice.engine.FfmpegEngine
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.platform.io.FileSystem
import com.splitandmerge.mkvslice.util.log.jobErrorMessage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import timber.log.Timber
import java.io.File
import java.io.FileInputStream
import javax.inject.Inject
import javax.inject.Singleton

// ── Phase model ───────────────────────────────────────────────────────────────

enum class MergePhase { STAGING, CONCAT, COPYING_TO_OUTPUT }

data class MergeProgress(
    val phase: MergePhase,
    val partIndex: Int?,            // STAGING only; null for CONCAT and COPYING_TO_OUTPUT
    val totalParts: Int,
    val phaseBytesCopied: Long,
    val phaseBytesTotal: Long,
    val overallPct: Int,            // 0..100 across all three phases
    val speedBytesPerSec: Long,
    val etaSeconds: Long,
)

// ─────────────────────────────────────────────────────────────────────────────

private const val TAG = "MERGE"

/** Buffer size for all copy loops (A4). */
private const val COPY_BUFFER_SIZE = 65_536          // 64 KB

/** Log a tick in the SAF copy-out every 128 MB (A8). */
private const val LOG_TICK_BYTES = 128L * 1024 * 1024

/** ensureActive() every 8 MB (A4). */
private const val CANCEL_CHECK_BYTES = 8L * 1024 * 1024

/** Emit progress every 1 second OR every 256 MB, whichever comes first. */
private const val EMIT_INTERVAL_MS = 1_000L
private const val EMIT_INTERVAL_BYTES = 256L * 1024 * 1024

/** Names that this app gives to the parts of a video, also when a second copy got a number. */
private val SPLIT_PART_NAME = Regex(""".*\.part\d{3,}( \(\d+\))?\.mkv""", RegexOption.IGNORE_CASE)

/** Exponential moving average factor for speed. */
private const val EMA_ALPHA = 0.2

@Singleton
class Merger @Inject constructor(
    @ApplicationContext private val context: Context,
    private val jobDao: JobDao,
    private val ffmpegEngine: FfmpegEngine,
    private val ffprobeEngine: FfprobeEngine,
    private val mergeValidator: MergeValidator,
    private val settingsRepository: SettingsRepository,
    private val fileSystem: FileSystem,
    private val partModeDetector: PartModeDetector,
    private val transportMerger: TransportMerger
) {

    suspend fun runMerge(jobId: String) {
        val job = jobDao.getById(jobId) ?: throw IllegalArgumentException("Job $jobId not found")
        val parts = jobDao.getPartsForJob(jobId)
        val partUris = parts.mapNotNull { it.sourceUri }.filter { it.isNotBlank() }

        // Upfront Sniff Magic check & routing
        val hasByteParts = partUris.any { partModeDetector.detectMode(it) == PartMode.MKVSLICE }
        if (hasByteParts) {
            transportMerger.runMerge(jobId)
            return
        }

        val stagedFiles = mutableListOf<File>()
        val concatFile = File(fileSystem.cacheDir(), "concat.txt")
        val tempOutputFile = File(fileSystem.cacheDir(), "merge_tmp${job.outputContainer}")
        var newFileRef: DocumentFile? = null
        var newFileWasCreated = false
        var createdFolder: DocumentFile? = null
        var attachedFiles = emptyList<AttachedFile>()
        val metadataFile = File(fileSystem.cacheDir(), "merge_tmp_metadata.txt")

        // Speed tracking state — shared across all phases.
        var lastEmitMs = System.currentTimeMillis()
        var bytesSinceLastEmit = 0L
        var emaSpeedBytesPerSec = 0L

        /** Update EMA speed and return current speed estimate. */
        fun updateSpeed(bytes: Long, elapsedMs: Long): Long {
            val elapsedSec = maxOf(elapsedMs, 1L) / 1000.0
            val instant = (bytes / elapsedSec).toLong()
            emaSpeedBytesPerSec = if (emaSpeedBytesPerSec == 0L) instant
            else ((EMA_ALPHA * instant) + ((1.0 - EMA_ALPHA) * emaSpeedBytesPerSec)).toLong()
            return emaSpeedBytesPerSec
        }

        suspend fun writeProgress(p: MergeProgress) {
            jobDao.updateProgress(
                id = jobId,
                status = JobStatus.RUNNING,
                pct = p.overallPct,
                speed = if (p.speedBytesPerSec > 0) p.speedBytesPerSec.toDouble() / (1024.0 * 1024) else null,
                eta = p.etaSeconds.toInt(),
                parts = p.totalParts,
                now = System.currentTimeMillis()
            )
        }

        try {
            jobDao.updateProgress(jobId, JobStatus.RUNNING, 0, null, null, 1, System.currentTimeMillis())

            val parts = jobDao.getPartsForJob(jobId)
            val partUris = parts.mapNotNull { it.sourceUri }.filter { it.isNotBlank() }
            if (partUris.isEmpty()) throw IllegalArgumentException("Part list is empty")

            val partSizes = partUris.map { uriStr ->
                try { DocumentFile.fromSingleUri(context, Uri.parse(uriStr))?.length() ?: 0L }
                catch (e: Exception) { 0L }
            }
            val totalSizeRequired = partSizes.sum()

            // Resolve inputs and output for fast path check
            val settings = settingsRepository.settingsFlow.first()
            val improveReliability = settings.improveReliability

            val resolvedInputPaths = partUris.map { MergePathResolver.resolveUriToPath(context, it) }
            val allInputsResolved = resolvedInputPaths.all { it != null }
            val allInputsReadable = allInputsResolved && resolvedInputPaths.withIndex().all { (i, p) ->
                if (p == null) return@all false
                val f = File(p)
                if (!fileSystem.canRead(f)) {
                    Timber.tag(TAG).w(
                        "Fast-path input $i not readable — falling back to staging"
                    )
                    return@all false
                }
                try {
                    fileSystem.openInput(f).use { it.read() }
                    true
                } catch (e: Exception) {
                    Timber.tag(TAG).w(
                        e, "Fast-path input $i read probe failed — falling back to staging"
                    )
                    false
                }
            }
            val resolvedOutputDirPath = MergePathResolver.resolveUriToPath(context, job.outputDirUri)
            val outputResolved = resolvedOutputDirPath != null

            val canFastPath = !improveReliability && allInputsResolved && allInputsReadable && outputResolved

            Timber.tag(TAG).i(
                "job=$jobId parts=${partUris.size} totalSizeRequired=$totalSizeRequired " +
                "canFastPath=$canFastPath " +
                "cacheDir.usableSpace=${fileSystem.cacheDir().usableSpace}"
            )

            val outDirUri = Uri.parse(job.outputDirUri)
            val baseOutDir = if (outDirUri.scheme == "file") {
                DocumentFile.fromFile(File(outDirUri.path!!))
            } else {
                DocumentFile.fromTreeUri(context, outDirUri)
            } ?: throw IllegalStateException("Cannot access output directory")

            val outDir = baseOutDir.createDirectory(job.outputBaseName)
                ?: throw IllegalStateException("Cannot create output sub-directory")
            createdFolder = outDir

            val actualOutDirName = outDir.name ?: job.outputBaseName
            if (actualOutDirName != job.outputBaseName) {
                Timber.tag(TAG).i("The folder name was taken, so the new folder has another one")
            }
            val outFileName = "${actualOutDirName}${job.outputContainer}"

            val newFileLocal = outDir.createFile("video/x-matroska", outFileName)
                ?: throw IllegalStateException("Could not create output file in SAF")
            newFileRef = newFileLocal
            newFileWasCreated = true
            val newFile = newFileLocal

            // Reconstruct candidate resolved output file path from tree dir
            val resolvedOutputPath: String? = if (canFastPath) {
                val actualFileName = newFile.name ?: outFileName
                val candidate = File(
                    resolvedOutputDirPath!!,
                    "$actualOutDirName/$actualFileName"
                ).absolutePath
                val parent = File(candidate).parentFile
                if (parent == null || !fileSystem.exists(parent)) {
                    Timber.tag(TAG).w(
                        "Fast-path output folder missing on disk — falling back to staging"
                    )
                    null
                } else {
                    val parentNotNull = File(candidate).parentFile!!
                    val probe = File(parentNotNull, ".v010_write_probe_${System.nanoTime()}")
                    try {
                        if (!fileSystem.createNewFile(probe)) {
                            Timber.tag(TAG).w(
                                "Fast-path output write probe could not create a file — falling back to staging"
                            )
                            null
                        } else {
                            fileSystem.delete(probe)
                            candidate
                        }
                    } catch (e: Exception) {
                        Timber.tag(TAG).w(
                            e, "Fast-path output write probe failed — falling back to staging"
                        )
                        try { fileSystem.delete(probe) } catch (_: Exception) {}
                        null
                    }
                }
            } else null

            val effectiveCanFastPath = canFastPath && resolvedOutputPath != null

            // ── Storage pre-flight ────────────────────────────────────────────
            StoragePreflight.checkSpace(
                context = context,
                partSizes = partSizes,
                inputsStaged = !effectiveCanFastPath,
                outputStaged = !effectiveCanFastPath,
                resolvedOutputPath = resolvedOutputPath
            )

            if (fileSystem.exists(tempOutputFile)) fileSystem.delete(tempOutputFile)

            fun getOverallPct(phase: MergePhase, phasePct: Int): Int {
                return when (phase) {
                    MergePhase.STAGING -> (phasePct * 0.33).toInt().coerceIn(0, 33)
                    MergePhase.CONCAT -> (33 + phasePct * 0.33).toInt().coerceIn(33, 66)
                    MergePhase.COPYING_TO_OUTPUT -> (66 + phasePct * 0.34).toInt().coerceIn(66, 100)
                }
            }

            // ════════════════════════════════════════════════════════════════
            // PHASE 1 — STAGING
            // ════════════════════════════════════════════════════════════════
            val localPaths = if (effectiveCanFastPath) {
                writeProgress(MergeProgress(
                    phase = MergePhase.STAGING,
                    partIndex = null,
                    totalParts = partUris.size,
                    phaseBytesCopied = totalSizeRequired,
                    phaseBytesTotal = totalSizeRequired,
                    overallPct = 33,
                    speedBytesPerSec = 0,
                    etaSeconds = 0
                ))
                resolvedInputPaths.map { it!! }
            } else {
                var stagedBytesTotal = 0L
                lastEmitMs = System.currentTimeMillis()
                bytesSinceLastEmit = 0L
                emaSpeedBytesPerSec = 0L

                partUris.forEachIndexed { index, partUri ->
                    currentCoroutineContext().ensureActive()

                    val docFile = DocumentFile.fromSingleUri(context, Uri.parse(partUri))
                    val partSize = docFile?.length() ?: 0L
                    Timber.tag(TAG).i("staging part $index size=$partSize")

                    val stagedFile = File(fileSystem.cacheDir(), "staged_part_${index}.mkv")
                    if (fileSystem.exists(stagedFile)) fileSystem.delete(stagedFile)
                    stagedFiles.add(stagedFile)

                    val uri = Uri.parse(partUri)
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        java.io.FileInputStream(pfd.fileDescriptor).use { inStream ->
                            fileSystem.openOutput(stagedFile).use { outStream ->
                                val buffer = ByteArray(COPY_BUFFER_SIZE)
                                var bytesRead: Int
                                var cancelCheckBytes = 0L

                                while (inStream.read(buffer).also { bytesRead = it } >= 0) {
                                    outStream.write(buffer, 0, bytesRead)
                                    stagedBytesTotal += bytesRead
                                    bytesSinceLastEmit += bytesRead
                                    cancelCheckBytes += bytesRead

                                    if (cancelCheckBytes >= CANCEL_CHECK_BYTES) {
                                        currentCoroutineContext().ensureActive()
                                        cancelCheckBytes = 0L
                                    }

                                    val now = System.currentTimeMillis()
                                    val elapsedMs = now - lastEmitMs
                                    if (elapsedMs >= EMIT_INTERVAL_MS || bytesSinceLastEmit >= EMIT_INTERVAL_BYTES) {
                                        val speed = updateSpeed(bytesSinceLastEmit, elapsedMs)
                                        val localPct = if (totalSizeRequired > 0)
                                            (100.0 * stagedBytesTotal / totalSizeRequired).toInt().coerceIn(0, 100)
                                        else 0
                                        val overallPct = getOverallPct(MergePhase.STAGING, localPct)
                                        val remaining = if (totalSizeRequired > stagedBytesTotal)
                                            totalSizeRequired - stagedBytesTotal else 0L
                                        val eta = if (speed > 0) remaining / speed else 0L
                                        writeProgress(MergeProgress(
                                            phase = MergePhase.STAGING,
                                            partIndex = index + 1,
                                            totalParts = partUris.size,
                                            phaseBytesCopied = stagedBytesTotal,
                                            phaseBytesTotal = totalSizeRequired,
                                            overallPct = overallPct,
                                            speedBytesPerSec = speed,
                                            etaSeconds = eta
                                        ))
                                        lastEmitMs = now
                                        bytesSinceLastEmit = 0L
                                    }
                                }
                            }
                        }
                    } ?: throw com.splitandmerge.mkvslice.engine.EngineError.InputUnreadable(
                        partUri, "Could not open file descriptor"
                    )

                    Timber.tag(TAG).i(
                        "staged part $index " +
                        "size=${fileSystem.length(stagedFile)} diskFreeAfter=${fileSystem.cacheDir().usableSpace}"
                    )
                }
                stagedFiles.map { it.absolutePath }
            }

            // ── Validate compatibility ────────────────────────────────────────
            mergeValidator.validate(localPaths)

            // ── Work out how the parts fit together ───────────────────────────
            val plan = MergePlan(
                parts = localPaths.map { ffprobeEngine.probe(it) },
                namedLikeOurs = partUris.all { partUri ->
                    val name = DocumentFile.fromSingleUri(context, Uri.parse(partUri))?.name.orEmpty()
                    SPLIT_PART_NAME.matches(name)
                }
            )
            SubtitleTracks.requireSupported(plan.tracks)
            val totalDurationSec = plan.totalSeconds
            val totalDurationMs = (totalDurationSec * 1000).toLong()

            var cumulativeTime = 0.0
            val partEndTimesSeconds = plan.lengths.map { length ->
                cumulativeTime += length
                cumulativeTime
            }

            MergeListWriter.writeSafList(concatFile, localPaths, plan.offsetsToNext)
            metadataFile.writeText(plan.metadataFile())
            attachedFiles = ffmpegEngine.extractAttachedFiles(
                source = localPaths.first(),
                streams = plan.firstPart.streams,
                dir = fileSystem.cacheDir(),
                fonts = true
            )

            // ════════════════════════════════════════════════════════════════
            // PHASE 2 — CONCAT
            // ════════════════════════════════════════════════════════════════
            val finalConcatDest = if (effectiveCanFastPath) resolvedOutputPath!! else tempOutputFile.absolutePath
            val cmd = plan.command(
                listFile = concatFile.absolutePath,
                metadataFile = metadataFile.absolutePath,
                output = finalConcatDest,
                attached = attachedFiles
            )

            // Emit a start-of-concat progress immediately so UI flips.
            val startConcatPct = getOverallPct(MergePhase.CONCAT, 0)
            jobDao.updateProgress(jobId, JobStatus.RUNNING, startConcatPct, null, null, partUris.size, System.currentTimeMillis())

            var deleteIndex = 0
            val cleanupGuardSeconds = 5.0

            ffmpegEngine.execute(cmd).collect { event ->
                when (event) {
                    is EngineEvent.Progress -> {
                        val timeMs = (event.timeSeconds * 1000).toLong()

                        // Sequential cleanup of staged parts (C2) - only if staged
                        if (!effectiveCanFastPath) {
                            while (deleteIndex < stagedFiles.size - 1) { // Never delete the last staged part here
                                val safeBoundary = partEndTimesSeconds[deleteIndex] + cleanupGuardSeconds
                                if (timeMs / 1000.0 < safeBoundary) break
                                fileSystem.delete(stagedFiles[deleteIndex])
                                deleteIndex++
                            }
                        }

                        val localPct = if (totalDurationMs > 0)
                            ((100.0 * timeMs) / totalDurationMs).toInt().coerceIn(0, 100)
                        else 0
                        val overallPct = getOverallPct(MergePhase.CONCAT, localPct)

                        val speedBytesPerSec = if (totalDurationSec > 0 && event.speed > 0)
                            (event.speed * totalSizeRequired / totalDurationSec).toLong()
                        else 0L
                        val remainingMs = if (totalDurationMs > timeMs) totalDurationMs - timeMs else 0L
                        val etaSec = if (event.speed > 0) (remainingMs / 1000.0 / event.speed).toLong() else 0L

                        jobDao.updateProgress(
                            id = jobId,
                            status = JobStatus.RUNNING,
                            pct = overallPct,
                            speed = if (speedBytesPerSec > 0) speedBytesPerSec.toDouble() / (1024.0 * 1024) else null,
                            eta = etaSec.toInt(),
                            parts = partUris.size,
                            now = System.currentTimeMillis()
                        )
                    }
                    is EngineEvent.Completed -> {
                        val finalLength = if (effectiveCanFastPath) fileSystem.length(File(resolvedOutputPath!!)) else fileSystem.length(tempOutputFile)
                        Timber.tag(TAG).i(
                            "FFmpeg exit=${event.exitCode} " +
                            "outputPathLength=$finalLength " +
                            "diskFree=${fileSystem.cacheDir().usableSpace}"
                        )
                        if (event.exitCode != 0) {
                            throw IllegalStateException(
                                "FFmpeg merge failed with exit code ${event.exitCode}"
                            )
                        }
                    }
                    else -> {}
                }
            }

            // ════════════════════════════════════════════════════════════════
            // PHASE 3 — COPYING_TO_OUTPUT
            // ════════════════════════════════════════════════════════════════
            if (!effectiveCanFastPath) {
                // From here on only the merged file is needed. Without this the phone would have to
                // hold the parts, the merged file and its copy at the same time.
                stagedFiles.forEach { file -> if (fileSystem.exists(file)) fileSystem.delete(file) }

                val tmpSize = fileSystem.length(tempOutputFile)
                Timber.tag(TAG).i("SAF copy-out start: size=$tmpSize")

                // Emit phase-3 start immediately.
                val startCopyPct = getOverallPct(MergePhase.COPYING_TO_OUTPUT, 0)
                jobDao.updateProgress(jobId, JobStatus.RUNNING, startCopyPct, null, null, partUris.size, System.currentTimeMillis())

                lastEmitMs = System.currentTimeMillis()
                bytesSinceLastEmit = 0L
                emaSpeedBytesPerSec = 0L

                val target = context.contentResolver.openOutputStream(newFile.uri)
                    ?: throw IllegalStateException("Could not write the merged file")
                target.use { outStream ->
                    fileSystem.openInput(tempOutputFile).use { inStream ->
                        val buffer = ByteArray(COPY_BUFFER_SIZE)
                        var bytesRead: Int
                        var bytesCopied = 0L
                        var cancelCheckBytes = 0L
                        var nextLogThreshold = LOG_TICK_BYTES

                        while (inStream.read(buffer).also { bytesRead = it } >= 0) {
                            outStream.write(buffer, 0, bytesRead)
                            bytesCopied += bytesRead
                            bytesSinceLastEmit += bytesRead
                            cancelCheckBytes += bytesRead

                            if (cancelCheckBytes >= CANCEL_CHECK_BYTES) {
                                currentCoroutineContext().ensureActive()
                                cancelCheckBytes = 0L
                            }

                            if (bytesCopied >= nextLogThreshold) {
                                Timber.tag(TAG).d(
                                    "SAF copy-out tick: bytesCopied=$bytesCopied " +
                                    "diskFree=${fileSystem.cacheDir().usableSpace}"
                                )
                                nextLogThreshold += LOG_TICK_BYTES
                            }

                            val now = System.currentTimeMillis()
                            val elapsedMs = now - lastEmitMs
                            if (elapsedMs >= EMIT_INTERVAL_MS || bytesSinceLastEmit >= EMIT_INTERVAL_BYTES) {
                                val speed = updateSpeed(bytesSinceLastEmit, elapsedMs)
                                val localPct = if (tmpSize > 0)
                                    ((100.0 * bytesCopied) / tmpSize).toInt().coerceIn(0, 100)
                                else 0
                                val overallPct = getOverallPct(MergePhase.COPYING_TO_OUTPUT, localPct)
                                val remaining = if (tmpSize > bytesCopied) tmpSize - bytesCopied else 0L
                                val eta = if (speed > 0) remaining / speed else 0L
                                writeProgress(MergeProgress(
                                    phase = MergePhase.COPYING_TO_OUTPUT,
                                    partIndex = null,
                                    totalParts = partUris.size,
                                    phaseBytesCopied = bytesCopied,
                                    phaseBytesTotal = tmpSize,
                                    overallPct = overallPct,
                                    speedBytesPerSec = speed,
                                    etaSeconds = eta
                                ))
                                lastEmitMs = now
                                bytesSinceLastEmit = 0L
                            }
                        }

                        Timber.tag(TAG).i(
                            "SAF copy-out done: bytesCopied=$bytesCopied " +
                            "diskFreeAfter=${fileSystem.cacheDir().usableSpace}"
                        )
                    }
                }
            } else {
                val finalCopyPct = getOverallPct(MergePhase.COPYING_TO_OUTPUT, 100)
                jobDao.updateProgress(jobId, JobStatus.RUNNING, finalCopyPct, null, null, partUris.size, System.currentTimeMillis())
            }

            jobDao.setOutputUri(jobId, newFile.uri.toString())
            jobDao.updateProgress(jobId, JobStatus.DONE, 100, 0.0, 0, partUris.size, System.currentTimeMillis())

        } catch (e: Exception) {
            Timber.e(e, "Merge Job $jobId failed")
            try {
                if (newFileWasCreated && newFileRef != null) {
                    newFileRef.delete()
                }
                createdFolder?.let { if (it.listFiles().isEmpty()) it.delete() }
            } catch (cleanupEx: Exception) {
                Timber.tag(TAG).w(cleanupEx, "Failed to delete newFile on error")
            }
            val currentJob = jobDao.getById(jobId)
            if (currentJob?.status != JobStatus.CANCELLED) {
                jobDao.updateProgress(
                    jobId, JobStatus.FAILED, 0, null, null, null, System.currentTimeMillis()
                )
                jobDao.upsert(currentJob!!.copy(status = JobStatus.FAILED, updatedAt = System.currentTimeMillis(), errorMessage = jobErrorMessage(e, "Merge failed")))
            }
        } finally {
            stagedFiles.forEach { file -> if (fileSystem.exists(file)) fileSystem.delete(file) }
            attachedFiles.forEach { it.file.delete() }
            metadataFile.delete()
            if (fileSystem.exists(concatFile)) fileSystem.delete(concatFile)
            if (fileSystem.exists(tempOutputFile)) fileSystem.delete(tempOutputFile)
        }
    }
}
