package com.splitandmerge.mkvslice.ui.splitmany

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
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.service.JobService
import com.splitandmerge.mkvslice.ui.library.displayNameOf
import com.splitandmerge.mkvslice.ui.nav.Routes
import com.splitandmerge.mkvslice.ui.splitconfig.missingText
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

enum class VideoCheck { READING, READY, UNREADABLE }

data class VideoToSplit(
    val uri: String,
    val filename: String,
    val baseName: String,
    val check: VideoCheck = VideoCheck.READING,
    val sizeBytes: Long = 0L
)

data class SplitManyState(
    val videos: List<VideoToSplit> = emptyList(),
    val mode: SplitMode = SplitMode.BOTH,
    val partsCount: Int = 3,
    val sizeCapGb: Float = 9.0f,
    /** Splitting by number also keeps each part under the size limit. */
    val alsoUnderCap: Boolean = true,
    val outputFolder: String = "",
    /** Set when the folder is too small for all of the parts. The user can start anyway. */
    val notEnoughSpace: OutputFolderValidation.InsufficientSpace? = null,
    val folderProblem: OutputFolderValidation? = null,
    val isStarting: Boolean = false,
    /** The jobs are in the queue, so the screen can close. */
    val isStarted: Boolean = false
) {
    /** The videos that will become jobs. One that can't be read is left out. */
    val ready: List<VideoToSplit> get() = videos.filter { it.check == VideoCheck.READY }

    val isByNumber: Boolean get() = mode != SplitMode.SIZE_CAP_ONLY

    fun partsOf(video: VideoToSplit): Int = PartEstimate.count(mode, partsCount, sizeCapGb, video.sizeBytes)

    val canStart: Boolean
        get() = !isStarting && ready.isNotEmpty() && videos.none { it.check == VideoCheck.READING } &&
            ready.none { it.baseName.isBlank() } && outputFolder.isNotEmpty() &&
            (mode == SplitMode.EXACT_PARTS || sizeCapGb > 0f) && (!isByNumber || partsCount > 0)

    /** What is still missing before the split can start, or null. */
    val missing: String?
        get() = missingText(
            listOfNotNull(
                "enter the number of parts".takeIf { isByNumber && partsCount <= 0 },
                "enter a size".takeIf { mode != SplitMode.EXACT_PARTS && sizeCapGb <= 0f },
                "enter a name for each video".takeIf { ready.any { it.baseName.isBlank() } },
                "choose a folder".takeIf { outputFolder.isEmpty() }
            )
        )
}

/** Splits several videos with the same settings. Each one becomes a job of its own. */
@HiltViewModel
class SplitManyViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val jobDao: JobDao,
    private val titleCleaner: TitleCleaner,
    private val settingsRepository: SettingsRepository,
    private val outputFolderValidator: OutputFolderValidator,
    private val ffprobeEngine: FfprobeEngine,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(SplitManyState())
    val state: StateFlow<SplitManyState> = _state.asStateFlow()

    init {
        val videos = Routes.urisFrom(savedStateHandle.get<String>("uris")).map { uri ->
            val filename = displayNameOf(context, Uri.parse(uri))
            VideoToSplit(uri = uri, filename = filename, baseName = titleCleaner.cleanTitle(filename))
        }
        _state.value = SplitManyState(videos = videos)

        viewModelScope.launch {
            val saved = settingsRepository.settingsFlow.first()
            _state.update {
                it.copy(outputFolder = saved.defaultOutputFolderUri, sizeCapGb = saved.defaultCapGb.toFloat())
            }
        }
        viewModelScope.launch { videos.forEach { check(it.uri) } }
    }

    private suspend fun check(uri: String) {
        val size = try {
            ffprobeEngine.probe(uri).format.sizeBytes
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "A picked video can't be read")
            null
        }
        updateVideo(uri) {
            if (size == null) it.copy(check = VideoCheck.UNREADABLE) else it.copy(check = VideoCheck.READY, sizeBytes = size)
        }
    }

    private fun updateVideo(uri: String, change: (VideoToSplit) -> VideoToSplit) = _state.update { state ->
        state.copy(videos = state.videos.map { if (it.uri == uri) change(it) else it })
    }

    fun rename(uri: String, name: String) = updateVideo(uri) { it.copy(baseName = name) }

    fun remove(uri: String) = _state.update { state -> state.copy(videos = state.videos.filter { it.uri != uri }) }

    fun updateMode(mode: SplitMode) = _state.update {
        it.copy(mode = mode, alsoUnderCap = if (mode == SplitMode.SIZE_CAP_ONLY) it.alsoUnderCap else mode == SplitMode.BOTH)
    }

    /** Chooses between a number of parts and a largest size. */
    fun splitByNumber(byNumber: Boolean) = updateMode(
        if (!byNumber) SplitMode.SIZE_CAP_ONLY else if (_state.value.alsoUnderCap) SplitMode.BOTH else SplitMode.EXACT_PARTS
    )

    fun keepUnderCap(on: Boolean) = updateMode(if (on) SplitMode.BOTH else SplitMode.EXACT_PARTS)

    fun updatePartsCount(parts: Int) = _state.update { it.copy(partsCount = parts) }

    fun updateSizeCap(sizeGb: Float) = _state.update { it.copy(sizeCapGb = sizeGb) }

    fun updateOutputFolder(folder: String) {
        // Space for all of the videos is checked at the start, when it is known which ones stay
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

    fun dismissProblem() = _state.update { it.copy(folderProblem = null, notEnoughSpace = null) }

    /** Puts the videos in the queue. With [anyway], also when the folder is too small for all of them. */
    fun start(anyway: Boolean = false) {
        val current = _state.value
        if (!current.canStart) return
        val needed = if (anyway) 0L else current.ready.sumOf { it.sizeBytes }
        when (val result = outputFolderValidator.validate(current.outputFolder, needed, assumePermissionPersisted = false)) {
            is OutputFolderValidation.Ok -> addToQueue(current)
            is OutputFolderValidation.InsufficientSpace -> _state.update { it.copy(notEnoughSpace = result) }
            else -> _state.update { it.copy(folderProblem = result, notEnoughSpace = null) }
        }
    }

    private fun addToQueue(current: SplitManyState) {
        _state.update { it.copy(isStarting = true, notEnoughSpace = null, folderProblem = null) }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            // The whole list is stored and started, also when this screen closes first
            withContext(NonCancellable) {
                current.ready.forEachIndexed { i, video ->
                    jobDao.upsert(
                        JobEntity(
                            id = UUID.randomUUID().toString(),
                            type = JobType.SPLIT,
                            status = JobStatus.QUEUED,
                            sourceUri = video.uri,
                            outputBaseName = SafeName.of(video.baseName, "Video"),
                            outputDirUri = current.outputFolder,
                            outputContainer = ".mkv",
                            mode = current.mode,
                            requestedParts = current.partsCount.takeIf { current.mode != SplitMode.SIZE_CAP_ONLY },
                            targetCapBytes = (current.sizeCapGb * 1024L * 1024L * 1024L).toLong()
                                .takeIf { current.mode != SplitMode.EXACT_PARTS },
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
}
