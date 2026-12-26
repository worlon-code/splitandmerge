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
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidation
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidator
import com.splitandmerge.mkvslice.domain.storage.SafeName
import com.splitandmerge.mkvslice.domain.tracks.TrackChoice
import com.splitandmerge.mkvslice.domain.tracks.TrackOption
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.domain.transport.TransportSplitter
import com.splitandmerge.mkvslice.service.JobService
import com.splitandmerge.mkvslice.ui.components.SLIDER_PARTS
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
    /** The audio and subtitle tracks. Empty until the video has been read. */
    val tracks: List<TrackOption> = emptyList(),
    val leftOut: Set<Int> = emptySet(),
    val hasVideo: Boolean = true
) {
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
        val sizeBytesStr = savedStateHandle.get<String>("sizeBytes") ?: "0"
        val durationSecStr = savedStateHandle.get<String>("durationSec") ?: "0.0"

        val sizeBytes = sizeBytesStr.toLongOrNull() ?: 0L
        val durationSec = durationSecStr.toDoubleOrNull() ?: 0.0

        val baseName = titleCleaner.cleanTitle(filename)

        _state.value = SplitConfigState(
            uri = uri,
            filename = filename,
            baseName = baseName,
            outputFolder = "",
            fileSizeBytes = sizeBytes,
            fileDurationSec = durationSec
        )
        recalculatePredictions()
        loadTracks(uri)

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

    private fun loadTracks(uri: String) {
        if (uri.isEmpty()) return
        viewModelScope.launch {
            try {
                val streams = ffprobeEngine.probe(uri).streams
                _state.value = _state.value.copy(
                    tracks = TrackChoice.options(streams),
                    hasVideo = streams.any { it.codecType == "video" && !it.isCover }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Then there is nothing to choose, and the split keeps every track
                Timber.w(e, "Could not list the tracks")
            }
        }
    }

    fun keepTrack(index: Int, keep: Boolean) {
        val leftOut = _state.value.leftOut
        _state.value = _state.value.copy(leftOut = if (keep) leftOut - index else leftOut + index)
    }

    fun updateMode(mode: SplitMode) {
        _state.value = _state.value.copy(mode = mode)
        recalculatePredictions()
    }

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
                        val capBytesBd = java.math.BigDecimal(capBytes)
                        val countBd = fileSizeBytesBd.divide(capBytesBd, 0, java.math.RoundingMode.CEILING)
                        predCount = countBd.toInt().coerceAtLeast(1)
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
            when {
                // A field was emptied, so there is nothing to work out yet
                currentMode != SplitMode.EXACT_PARTS && capGb <= 0f -> {
                    predCount = 0
                }
                currentMode == SplitMode.EXACT_PARTS -> {
                    predCount = parts
                    predSize = if (parts > 0) actualSizeGb / parts else 0f
                }
                currentMode == SplitMode.SIZE_CAP_ONLY -> {
                    val count = Math.ceil((actualSizeGb / capGb).toDouble()).toInt().coerceAtLeast(1)
                    predCount = count
                    predSize = actualSizeGb / count
                }
                else -> {
                    val countFromCap = Math.ceil((actualSizeGb / capGb).toDouble()).toInt()
                    val count = Math.max(parts, countFromCap).coerceAtLeast(1)
                    predCount = count
                    predSize = actualSizeGb / count
                }
            }
        }
        _state.value = _state.value.copy(
            predictedPartCount = predCount,
            predictedPartSizeGb = predSize
        )
    }

    fun updateByteSplit(isByteSplit: Boolean) {
        val currentMode = _state.value.mode
        val newMode = if (isByteSplit) {
            if (currentMode == SplitMode.BOTH) SplitMode.SIZE_CAP_ONLY else currentMode
        } else {
            currentMode
        }
        val parts = _state.value.partsCount
        _state.value = _state.value.copy(
            isByteSplit = isByteSplit,
            mode = newMode,
            // Byte-exact parts are typed, and can be any number or none. The slider has its limits.
            partsCount = if (isByteSplit) parts else parts.coerceIn(SLIDER_PARTS)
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
