package com.splitandmerge.mkvslice.ui.smooth

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.rename.READABLE_VIDEO_EXTENSIONS
import com.splitandmerge.mkvslice.domain.rename.VideoScanner
import com.splitandmerge.mkvslice.domain.smooth.EncoderChoice
import com.splitandmerge.mkvslice.domain.smooth.PhoneDecoder
import com.splitandmerge.mkvslice.domain.smooth.PhoneEncoder
import com.splitandmerge.mkvslice.domain.smooth.SeekCheck
import com.splitandmerge.mkvslice.domain.smooth.SmoothCheck
import com.splitandmerge.mkvslice.domain.smooth.SmoothSize
import com.splitandmerge.mkvslice.domain.smooth.SmoothTime
import com.splitandmerge.mkvslice.domain.smooth.longestGapOf
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidation
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidator
import com.splitandmerge.mkvslice.domain.storage.SafeName
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.service.JobService
import com.splitandmerge.mkvslice.ui.library.displayNameOf
import com.splitandmerge.mkvslice.ui.library.keepReadAccess
import com.splitandmerge.mkvslice.util.format.formatFileSize
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

enum class SmoothNeed {
    /** It has not been looked at yet. */
    UNKNOWN,
    /** Jumps in it are slow. */
    NEEDED,
    /** Jumps in it are quick already. The user can still choose it. */
    SMOOTH,
    IMPOSSIBLE
}

data class VideoToSmooth(
    val uri: String,
    val filename: String,
    val need: SmoothNeed = SmoothNeed.UNKNOWN,
    val isChosen: Boolean = false,
    /** The longest time between two places that a player can jump to. */
    val gapSeconds: Double = 0.0,
    /** Why it can't be done, for the user. */
    val problem: String = "",
    val sizeBytes: Long = 0L,
    /** How long the phone needs for it. */
    val workSeconds: Long = 0L,
    /** How large the new video gets, for each choice. */
    val resultBytes: Map<SmoothSize, Long> = emptyMap()
)

data class SmoothState(
    val videos: List<VideoToSmooth> = emptyList(),
    val size: SmoothSize = SmoothSize.SAME,
    val outputFolder: String = "",
    val isScanning: Boolean = false,
    /** What a folder's list leaves out, or that it has no videos. */
    val folderNotice: String? = null,
    /** What the user should know before the start. They can start anyway. */
    val warnings: List<String> = emptyList(),
    val folderProblem: OutputFolderValidation? = null,
    val isStarting: Boolean = false,
    /** The jobs are in the queue, so the screen can close. */
    val isStarted: Boolean = false
) {
    val chosen: List<VideoToSmooth> get() = videos.filter { it.isChosen }

    val isLooking: Boolean get() = isScanning || videos.any { it.need == SmoothNeed.UNKNOWN }

    val canStart: Boolean get() = !isStarting && !isLooking && chosen.isNotEmpty() && outputFolder.isNotEmpty()
}

/** Finds out which videos are slow to jump in, and has them re-encoded one after the other. */
@HiltViewModel
class SmoothViewModel @Inject constructor(
    private val jobDao: JobDao,
    private val settingsRepository: SettingsRepository,
    private val outputFolderValidator: OutputFolderValidator,
    private val ffprobeEngine: FfprobeEngine,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(SmoothState())
    val state: StateFlow<SmoothState> = _state.asStateFlow()

    /** One video is looked at at a time. */
    private val looking = Mutex()

    init {
        viewModelScope.launch {
            val folder = settingsRepository.settingsFlow.first().defaultOutputFolderUri
            _state.update { if (it.outputFolder.isEmpty()) it.copy(outputFolder = folder) else it }
        }
    }

    fun addVideos(uris: List<Uri>) {
        uris.forEach { keepReadAccess(context, it) }
        add(uris.map { VideoToSmooth(uri = it.toString(), filename = displayNameOf(context, it)) })
    }

    /** Adds all videos in the [folder] and the folders in it. */
    fun addFolder(folder: Uri) {
        keepReadAccess(context, folder)
        _state.update { it.copy(isScanning = true, folderNotice = null) }
        viewModelScope.launch {
            val found = withContext(Dispatchers.IO) {
                VideoScanner.scanFolder(context, folder, includeSubfolders = true, extensions = READABLE_VIDEO_EXTENSIONS) {}
            }
            val notice = found.notice ?: "There are no videos in this folder.".takeIf { found.files.isEmpty() }
            _state.update { it.copy(isScanning = false, folderNotice = notice) }
            add(found.files.map { VideoToSmooth(uri = it.uri, filename = it.displayName) }.sortedBy { it.filename.lowercase() })
        }
    }

    private fun add(videos: List<VideoToSmooth>) {
        val known = _state.value.videos.map { it.uri }.toSet()
        val new = videos.distinctBy { it.uri }.filter { it.uri !in known }
        _state.update { it.copy(videos = it.videos + new) }
        viewModelScope.launch {
            looking.withLock {
                new.forEach { video ->
                    if (_state.value.videos.any { it.uri == video.uri }) {
                        val seen = look(video)
                        updateVideo(video.uri) { seen }
                    }
                }
            }
        }
    }

    private suspend fun look(video: VideoToSmooth): VideoToSmooth = withContext(Dispatchers.IO) {
        try {
            val encoders = PhoneEncoder.all()
            val probe = ffprobeEngine.probeForEncoding(video.uri)
            val decoder = probe.streams.firstOrNull { it.codecType == "video" && !it.isCover }?.let { PhoneDecoder.of(it) }
            val problem = SmoothCheck.problem(probe, encoders, decoder)
            if (problem != null) return@withContext video.copy(need = SmoothNeed.IMPOSSIBLE, problem = problem)
            val gap = longestGapOf(ffprobeEngine, video.uri, probe)
            val isNeeded = gap > SeekCheck.SMOOTH_SECONDS
            val speed = settingsRepository.settingsFlow.first().smoothPixelsPerSecond
            video.copy(
                need = if (isNeeded) SmoothNeed.NEEDED else SmoothNeed.SMOOTH,
                isChosen = isNeeded,
                gapSeconds = gap,
                sizeBytes = probe.format.sizeBytes,
                workSeconds = SmoothTime.seconds(probe, speed),
                resultBytes = SmoothSize.entries.associateWith {
                    EncoderChoice.resultBytes(probe, EncoderChoice.ways(probe, it, encoders))
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "A picked video can't be read")
            video.copy(need = SmoothNeed.IMPOSSIBLE, problem = "This file can't be read.")
        }
    }

    private fun updateVideo(uri: String, change: (VideoToSmooth) -> VideoToSmooth) = _state.update { state ->
        state.copy(videos = state.videos.map { if (it.uri == uri) change(it) else it })
    }

    fun choose(uri: String, isChosen: Boolean) = updateVideo(uri) {
        if (it.need == SmoothNeed.NEEDED || it.need == SmoothNeed.SMOOTH) it.copy(isChosen = isChosen) else it
    }

    fun remove(uri: String) = _state.update { state -> state.copy(videos = state.videos.filter { it.uri != uri }) }

    fun updateSize(size: SmoothSize) = _state.update { it.copy(size = size) }

    fun updateOutputFolder(folder: String) {
        // Space is checked at the start, when it is known which videos are chosen
        val result = outputFolderValidator.validate(folder, requiredBytes = 0L, assumePermissionPersisted = false)
        if (result !is OutputFolderValidation.Ok) {
            _state.update { it.copy(folderProblem = result) }
            return
        }
        try {
            context.contentResolver.takePersistableUriPermission(
                Uri.parse(folder), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            Timber.w("This folder's access can't be kept for later")
        }
        _state.update { it.copy(outputFolder = folder, folderProblem = null) }
        viewModelScope.launch { settingsRepository.setDefaultOutputFolderUri(folder) }
    }

    fun dismissProblem() = _state.update { it.copy(folderProblem = null, warnings = emptyList()) }

    /** Puts the chosen videos in the queue. With [anyway], also when there is something to warn about. */
    fun start(anyway: Boolean = false) {
        val current = _state.value
        if (!current.canStart) return
        val sizes = current.chosen.map { it.resultBytes[current.size] ?: 0L }
        val warnings = mutableListOf<String>()
        when (val folder = outputFolderValidator.validate(current.outputFolder, sizes.sum(), assumePermissionPersisted = false)) {
            is OutputFolderValidation.Ok -> {}
            is OutputFolderValidation.InsufficientSpace -> warnings +=
                "The new videos need up to ${formatFileSize(folder.needed)}, and ${formatFileSize(folder.have)} is free in " +
                    "the output folder. Videos that don't fit will fail, and the others still finish."
            else -> {
                _state.update { it.copy(folderProblem = folder, warnings = emptyList()) }
                return
            }
        }
        val free = context.cacheDir.usableSpace
        // The new picture and the new video are both on the phone for a moment
        val working = (sizes.max() * 2.1).toLong()
        if (warnings.isEmpty() && free < working) {
            warnings += "The phone needs ${formatFileSize(working)} of its own storage to work on the largest video, and " +
                "${formatFileSize(free)} is free. Videos that don't fit will fail."
        }
        batteryWarning()?.let { warnings += it }
        if (warnings.isNotEmpty() && !anyway) {
            _state.update { it.copy(warnings = warnings) }
        } else {
            addToQueue(current)
        }
    }

    private fun batteryWarning(): String? {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val percent = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) * 100 / battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val isCharging = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        if (isCharging || percent >= LOW_BATTERY_PERCENT) return null
        return "The battery is at $percent % and the phone isn't charging. Re-encoding uses a lot of power."
    }

    private fun addToQueue(current: SmoothState) {
        _state.update { it.copy(isStarting = true, warnings = emptyList(), folderProblem = null) }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            // The whole list is stored and started, also when this screen closes first
            withContext(NonCancellable) {
                current.chosen.forEachIndexed { i, video ->
                    jobDao.upsert(
                        JobEntity(
                            id = UUID.randomUUID().toString(),
                            type = JobType.SMOOTH,
                            status = JobStatus.QUEUED,
                            sourceUri = video.uri,
                            outputBaseName = SafeName.of(video.filename.substringBeforeLast('.'), "Video") + " (smooth)",
                            outputDirUri = current.outputFolder,
                            outputContainer = ".mkv",
                            smoothSize = current.size.name,
                            progressPct = 0,
                            // The queue goes by this time, so the videos keep the order of the list
                            createdAt = now + i,
                            updatedAt = now + i
                        )
                    )
                }
                context.startForegroundService(Intent(context, JobService::class.java))
            }
            _state.update { it.copy(isStarted = true) }
        }
    }

    private companion object {
        const val LOW_BATTERY_PERCENT = 20
    }
}
