package com.splitandmerge.mkvslice.ui.splitconfig

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.domain.cleanup.TitleCleaner
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.domain.splitter.PartEstimate
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidation
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidator
import com.splitandmerge.mkvslice.domain.storage.SafeName
import com.splitandmerge.mkvslice.domain.tracks.TrackChoice
import com.splitandmerge.mkvslice.domain.tracks.TrackOption
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.domain.transport.TransportSplitter
import com.splitandmerge.mkvslice.service.JobService
import com.splitandmerge.mkvslice.ui.components.SPLIT_PARTS
import com.splitandmerge.mkvslice.ui.filedetails.videoLine
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

enum class SizeUnit { MB, GB }

data class SplitConfigState(
    val uri: String = "",
    val filename: String = "",
    val mode: SplitMode = SplitMode.BOTH,
    val partsCount: Int = 3,
    val sizeCapGb: Float = 9.0f,
    val byteSizeCapInput: String = "9",
    val byteSplitSizeUnit: SizeUnit = SizeUnit.GB,
    val baseName: String = "",
    val outputFolder: String = "",
    val fileSizeBytes: Long = 0L,
    val fileDurationSec: Double = 0.0,
    val predictedPartCount: Int = 3,
    val predictedPartSizeGb: Float = 0f,
    val isByteSplit: Boolean = false,
    /** Splitting by number also keeps each part under the size limit. Never so for a byte-exact split. */
    val alsoUnderCap: Boolean = true,
    /** The video is still being read, so nothing can start yet. */
    val isReading: Boolean = true,
    /** Why the video can't be read. Nothing can start then. */
    val readError: String? = null,
    /** Size, length, picture and tracks of the video in one line. */
    val videoLine: String = "",
    /** The audio and subtitle tracks. Empty until the video has been read. */
    val tracks: List<TrackOption> = emptyList(),
    val leftOut: Set<Int> = emptySet(),
    val hasVideo: Boolean = true
) {
    val isByNumber: Boolean get() = mode != SplitMode.SIZE_CAP_ONLY

    /** The size limit is kept, but the video can only be cut at a keyframe. The number is then a guess. */
    val isPartCountAGuess: Boolean get() = !isByteSplit && mode != SplitMode.EXACT_PARTS

    /** An audio file whose tracks are all left out. */
    val nothingLeft: Boolean
        get() = !isByteSplit && !hasVideo && tracks.isNotEmpty() && tracks.all { it.index in leftOut }
}

@HiltViewModel
class SplitConfigViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val jobDao: JobDao,
    private val titleCleaner: TitleCleaner,
    private val settingsRepository: SettingsRepository,
    private val outputFolderValidator: OutputFolderValidator,
    private val ffprobeEngine: FfprobeEngine,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _validationResult = MutableStateFlow<OutputFolderValidation?>(null)
    val validationResult: StateFlow<OutputFolderValidation?> = _validationResult.asStateFlow()

    private val _state = MutableStateFlow(SplitConfigState())
    val state: StateFlow<SplitConfigState> = _state.asStateFlow()

    init {
        val uri = savedStateHandle.get<String>("uri") ?: ""
        val filename = savedStateHandle.get<String>("filename") ?: "unknown.mkv"
        val baseName = titleCleaner.cleanTitle(filename)

        _state.value = SplitConfigState(
            uri = uri,
            filename = filename,
            baseName = baseName,
            outputFolder = ""
        )
        recalculatePredictions()
        readVideo()

        viewModelScope.launch {
            var firstEmission = true
            settingsRepository.settingsFlow.collect { settings ->
                if (firstEmission) {
                    firstEmission = false
                    _state.value = _state.value.copy(
                        outputFolder = settings.defaultOutputFolderUri,
                        sizeCapGb    = settings.defaultCapGb.toFloat()
                    )
                    // Reads the state, so the new cap has to be in it first
                    recalculatePredictions()
                } else {
                    _state.value = _state.value.copy(outputFolder = settings.defaultOutputFolderUri)
                }
            }
        }
    }

    /** Reads the size, the length and the tracks. Also called again when that didn't work. */
    fun readVideo() {
        val uri = _state.value.uri
        if (uri.isEmpty()) return
        _state.value = _state.value.copy(isReading = true, readError = null)
        viewModelScope.launch {
            try {
                val video = ffprobeEngine.probe(uri)
                _state.value = _state.value.copy(
                    isReading = false,
                    fileSizeBytes = video.format.sizeBytes,
                    fileDurationSec = video.format.durationSeconds,
                    videoLine = videoLine(video),
                    tracks = TrackChoice.options(video.streams),
                    hasVideo = video.streams.any { it.codecType == "video" && !it.isCover }
                )
                recalculatePredictions()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "The picked video can't be read")
                _state.value = _state.value.copy(isReading = false, readError = e.message ?: "Unknown error")
            }
        }
    }

    fun keepTrack(index: Int, keep: Boolean) {
        val leftOut = _state.value.leftOut
        _state.value = _state.value.copy(leftOut = if (keep) leftOut - index else leftOut + index)
    }

    fun updateMode(mode: SplitMode) {
        val current = _state.value
        _state.value = current.copy(
            mode = mode,
            alsoUnderCap = if (current.isByteSplit || mode == SplitMode.SIZE_CAP_ONLY) current.alsoUnderCap else mode == SplitMode.BOTH
        )
        recalculatePredictions()
    }

    /** Chooses between a number of parts and a largest size. */
    fun splitByNumber(byNumber: Boolean) = updateMode(if (byNumber) modeByNumber(_state.value) else SplitMode.SIZE_CAP_ONLY)

    fun keepUnderCap(on: Boolean) = updateMode(if (on) SplitMode.BOTH else SplitMode.EXACT_PARTS)

    private fun modeByNumber(state: SplitConfigState) =
        if (state.alsoUnderCap && !state.isByteSplit) SplitMode.BOTH else SplitMode.EXACT_PARTS

    fun updatePartsCount(parts: Int) {
        _state.value = _state.value.copy(partsCount = parts)
        recalculatePredictions()
    }

    fun updateSizeCap(sizeGb: Float) {
        _state.value = _state.value.copy(sizeCapGb = sizeGb)
        recalculatePredictions()
    }

    fun updateBaseName(name: String) {
        _state.value = _state.value.copy(baseName = name)
    }

    fun updateOutputFolder(folder: String) {
        val needed = _state.value.fileSizeBytes
        val result = outputFolderValidator.validate(folder, needed, assumePermissionPersisted = false)
        _validationResult.value = result
        if (result is OutputFolderValidation.Ok) {
            try {
                val uri = Uri.parse(folder)
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (e: Exception) {
            }
            _state.value = _state.value.copy(outputFolder = folder)
            viewModelScope.launch {
                settingsRepository.setDefaultOutputFolderUri(folder)
            }
            _validationResult.value = null
        }
    }

    /** The saved folder can be gone or full by now. False shows the reason, before a job is made. */
    fun isFolderReady(): Boolean {
        val current = _state.value
        val result = outputFolderValidator.validate(
            current.outputFolder, current.fileSizeBytes, assumePermissionPersisted = false
        )
        _validationResult.value = result.takeIf { it !is OutputFolderValidation.Ok }
        return result is OutputFolderValidation.Ok
    }

    fun dismissValidation() {
        _validationResult.value = null
    }

    fun onPickFolderAgain() {
        _validationResult.value = null
    }

    private fun recalculatePredictions() {
        val currentState = _state.value
        val currentMode = currentState.mode
        val parts = currentState.partsCount
        val capGb = currentState.sizeCapGb
        val isByte = currentState.isByteSplit
        val fileSizeBytes = currentState.fileSizeBytes
        val fileSizeBytesBd = java.math.BigDecimal(fileSizeBytes)

        var predCount = 3
        var predSize = 0f

        if (isByte) {
            when (currentMode) {
                SplitMode.EXACT_PARTS -> {
                    predCount = parts
                    if (parts > 0) {
                        val partsBd = java.math.BigDecimal(parts)
                        val sizeBytesBd = fileSizeBytesBd.divide(partsBd, 9, java.math.RoundingMode.HALF_UP)
                        val sizeGbBd = sizeBytesBd.divide(java.math.BigDecimal(1024L * 1024L * 1024L), 9, java.math.RoundingMode.HALF_UP)
                        predSize = sizeGbBd.toFloat()
                    }
                }
                else -> {
                    val capBytes = parseTargetCapBytes(currentState.byteSizeCapInput, currentState.byteSplitSizeUnit)
                    if (capBytes != null && capBytes > 0L) {
                        predCount = TransportSplitter.partCount(fileSizeBytes, capBytes, currentState.filename)
                            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                        val sizeBytesBd = fileSizeBytesBd.divide(java.math.BigDecimal(predCount), 9, java.math.RoundingMode.HALF_UP)
                        val sizeGbBd = sizeBytesBd.divide(java.math.BigDecimal(1024L * 1024L * 1024L), 9, java.math.RoundingMode.HALF_UP)
                        predSize = sizeGbBd.toFloat()
                    } else {
                        predCount = 0
                        predSize = 0f
                    }
                }
            }
        } else {
            val totalSizeGb = fileSizeBytes.toFloat() / (1024f * 1024f * 1024f)
            val actualSizeGb = if (totalSizeGb > 0f) totalSizeGb else 0.1f
            predCount = if (currentState.isByNumber && parts <= 0) 0 else PartEstimate.count(currentMode, parts, capGb, fileSizeBytes)
            predSize = if (predCount > 0) actualSizeGb / predCount else 0f
        }
        _state.value = _state.value.copy(
            predictedPartCount = predCount,
            predictedPartSizeGb = predSize
        )
    }

    fun updateByteSplit(isByteSplit: Boolean) {
        val next = _state.value.copy(isByteSplit = isByteSplit)
        _state.value = next.copy(
            mode = if (next.isByNumber) modeByNumber(next) else next.mode,
            // A byte-exact split can have any number of parts
            partsCount = if (isByteSplit) next.partsCount else next.partsCount.coerceIn(SPLIT_PARTS)
        )
        recalculatePredictions()
    }

    fun updateByteSizeCapInput(input: String) {
        _state.value = _state.value.copy(byteSizeCapInput = input)
        recalculatePredictions()
    }

    fun updateByteSplitSizeUnit(unit: SizeUnit) {
        val current = _state.value
        if (unit == current.byteSplitSizeUnit) return
        // Snap to a 9 GB cap expressed in the selected unit: switching to GB lands on the
        // app's default 9 GB cap (shown as "9"); switching to MB shows the same cap ("9216").
        val snapped = when (unit) {
            SizeUnit.GB -> "9"
            SizeUnit.MB -> "9216"
        }
        _state.value = current.copy(
            byteSplitSizeUnit = unit,
            byteSizeCapInput = snapped
        )
        recalculatePredictions()
    }

    private fun parseTargetCapBytes(input: String, unit: SizeUnit): Long? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed == ".") return null

        if (trimmed.contains("+") || trimmed.contains("-")) return null
        if (trimmed.contains("e", ignoreCase = true)) return null

        val commaCount = trimmed.count { it == ',' }
        val normalized = if (commaCount == 1) {
            trimmed.replace(',', '.')
        } else if (commaCount > 1) {
            return null
        } else {
            trimmed
        }

        val dotCount = normalized.count { it == '.' }
        if (dotCount > 1) return null

        return try {
            val bd = java.math.BigDecimal(normalized)
            val factor = if (unit == SizeUnit.GB) {
                1024L * 1024L * 1024L
            } else {
                1024L * 1024L
            }
            val resultBd = (bd * java.math.BigDecimal(factor))
                .setScale(0, java.math.RoundingMode.FLOOR)
            val bytes = resultBd.longValueExact()
            if (bytes <= 0L) null else bytes
        } catch (e: Exception) {
            null
        }
    }

    fun isByteSizeCapValid(): Boolean {
        val state = _state.value
        if (!state.isByteSplit || state.mode != SplitMode.SIZE_CAP_ONLY) return true
        return parseTargetCapBytes(state.byteSizeCapInput, state.byteSplitSizeUnit) != null
    }

    fun getByteSizeCapError(): String? {
        val state = _state.value
        if (!state.isByteSplit || state.mode != SplitMode.SIZE_CAP_ONLY) return null
        val input = state.byteSizeCapInput.trim()
        if (input.isEmpty()) return "Size cap cannot be empty"

        if (input.contains("+") || input.contains("-")) return "Signs (+ or -) are not allowed"
        if (input.contains("e", ignoreCase = true)) return "Scientific notation is not allowed"

        val commaCount = input.count { it == ',' }
        val normalized = if (commaCount == 1) {
            input.replace(',', '.')
        } else if (commaCount > 1) {
            return "Please enter a valid decimal number"
        } else {
            input
        }

        val dotCount = normalized.count { it == '.' }
        if (dotCount > 1) return "Please enter a valid decimal number"

        if (normalized == ".") return "Please enter digits"

        val bd = try {
            java.math.BigDecimal(normalized)
        } catch (e: Exception) {
            return "Please enter a valid decimal number"
        }

        val factor = if (state.byteSplitSizeUnit == SizeUnit.GB) {
            1024L * 1024L * 1024L
        } else {
            1024L * 1024L
        }

        return try {
            val resultBd = (bd * java.math.BigDecimal(factor))
                .setScale(0, java.math.RoundingMode.FLOOR)
            val bytes = resultBd.longValueExact()
            if (bytes <= 0L) {
                "Size must be greater than 0"
            } else {
                null
            }
        } catch (e: java.lang.ArithmeticException) {
            "Value is too large (overflows)"
        } catch (e: Exception) {
            "Please enter a valid decimal number"
        }
    }

    fun isConfigValid(): Boolean {
        val currentState = _state.value
        if (currentState.isReading || currentState.readError != null) return false
        // Without a folder or a name the job could only fail later
        if (currentState.outputFolder.isEmpty() || currentState.baseName.isBlank()) return false
        if (currentState.nothingLeft) return false
        if (currentState.isByteSplit) {
            if (currentState.predictedPartCount > TransportSplitter.MAX_PARTS) return false
            if (currentState.mode == SplitMode.SIZE_CAP_ONLY) {
                return isByteSizeCapValid()
            }
            if (currentState.mode == SplitMode.EXACT_PARTS) {
                return currentState.partsCount > 0
            }
        } else {
            if (currentState.mode == SplitMode.EXACT_PARTS) {
                return currentState.partsCount > 0
            }
            if (currentState.mode == SplitMode.SIZE_CAP_ONLY) {
                return currentState.sizeCapGb > 0
            }
            if (currentState.mode == SplitMode.BOTH) {
                return currentState.partsCount > 0 && currentState.sizeCapGb > 0
            }
        }
        return true
    }

    /** What is still missing before the split can start, or null. */
    fun whatIsMissing(): String? {
        val now = _state.value
        val needsSize = !now.isByNumber || now.mode == SplitMode.BOTH
        val hasSize = if (now.isByteSplit) isByteSizeCapValid() else now.sizeCapGb > 0
        return missingText(
            listOfNotNull(
                "enter the number of parts".takeIf { now.isByNumber && now.partsCount <= 0 },
                "enter a size".takeIf { needsSize && !hasSize },
                "make fewer parts".takeIf { now.isByteSplit && now.predictedPartCount > TransportSplitter.MAX_PARTS },
                "enter a name".takeIf { now.baseName.isBlank() },
                "choose a folder".takeIf { now.outputFolder.isEmpty() },
                "keep at least one track".takeIf { now.nothingLeft }
            )
        )
    }

    private var started: Pair<SplitConfigState, String>? = null

    /** The button can still be pressed while the next screen comes in, so the same split starts once. */
    fun startSplitJob(context: Context): String {
        val currentState = _state.value
        started?.let { (options, id) -> if (options == currentState) return id }
        val jobId = UUID.randomUUID().toString()

        if (!isConfigValid()) {
            return jobId
        }
        started = currentState to jobId

        viewModelScope.launch {
            val targetCapBytes = if (currentState.isByteSplit) {
                if (currentState.mode == SplitMode.SIZE_CAP_ONLY) {
                    parseTargetCapBytes(currentState.byteSizeCapInput, currentState.byteSplitSizeUnit)
                } else null
            } else {
                if (currentState.mode == SplitMode.SIZE_CAP_ONLY || currentState.mode == SplitMode.BOTH) {
                    (currentState.sizeCapGb * 1024L * 1024L * 1024L).toLong()
                } else null
            }

            val requestedParts = if (currentState.isByteSplit) {
                if (currentState.mode == SplitMode.EXACT_PARTS) {
                    currentState.partsCount
                } else null
            } else {
                if (currentState.mode == SplitMode.EXACT_PARTS || currentState.mode == SplitMode.BOTH) {
                    currentState.partsCount
                } else null
            }

            val jobEntity = JobEntity(
                id = jobId,
                type = JobType.SPLIT,
                status = JobStatus.QUEUED,
                sourceUri = currentState.uri,
                outputBaseName = SafeName.of(currentState.baseName, "Video"),
                outputDirUri = currentState.outputFolder.ifEmpty { "content://unknown" },
                outputContainer = ".mkv",
                mode = currentState.mode,
                requestedParts = requestedParts,
                targetCapBytes = targetCapBytes,
                progressPct = 0,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                splitFormat = if (currentState.isByteSplit) "BYTE" else "STRUCTURAL",
                // A byte-exact split copies the whole file
                leftOutTracks = if (currentState.isByteSplit) null else TrackChoice.save(currentState.leftOut)
            )
            // This screen closes right away. The job is still stored and started when that comes first
            withContext(NonCancellable) {
                jobDao.upsert(jobEntity)
                context.startForegroundService(Intent(context, JobService::class.java))
            }
        }

        return jobId
    }
}
