package com.splitandmerge.mkvslice.ui.mergeorder

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.util.format.naturalOrder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.viewModelScope
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.domain.merger.PartModeDetector
import com.splitandmerge.mkvslice.domain.merger.PreFlightEvaluator
import com.splitandmerge.mkvslice.domain.merger.PartMode
import com.splitandmerge.mkvslice.domain.merger.PreFlightResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class MergePart(
    val id: String,
    val index: Int,
    val name: String,
    val uriString: String,
    val sizeBytes: Long,
    val durationSec: Double,
    /** What is wrong with this part, when the check can tell which one it is. */
    val errorDetails: String? = null,
    /** Null for exact-byte parts, which tell nothing about their tracks. */
    val audioTracks: Int? = null,
    val subtitleTracks: Int? = null
)

data class MergeOrderState(
    val parts: List<MergePart> = emptyList(),
    val isCompatible: Boolean = true,
    val compatibilityError: String? = null,
    val isLoading: Boolean = false,
    val verifying: Boolean = false,         // files are being added
    val checking: Boolean = false,          // the list is shown, and whether its parts fit is being looked up
    val error: String? = null,
    val notice: String? = null,              // something to know that stops nothing
    val isByteMerge: Boolean = false,
    val byteMergeStatusText: String? = null
)

@HiltViewModel
class MergeOrderViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ffprobeEngine: FfprobeEngine,
    private val mergeValidator: com.splitandmerge.mkvslice.domain.merger.MergeValidator,
    private val partModeDetector: PartModeDetector,
    private val preFlightEvaluator: PreFlightEvaluator,
    private val savedStateHandle: SavedStateHandle,
    private val jobDao: JobDao
) : ViewModel() {
    private val _state = MutableStateFlow(MergeOrderState())
    val state: StateFlow<MergeOrderState> = _state.asStateFlow()

    private var checkingJob: Job? = null

    init {
        val fromJob = savedStateHandle.get<String>("fromJob")
        if (!fromJob.isNullOrEmpty()) loadPartsOfSplit(fromJob)
    }

    /** Starts the list with the parts that a finished split wrote. */
    private fun loadPartsOfSplit(jobId: String) {
        viewModelScope.launch {
            val written = jobDao.getPartsForJob(jobId).mapNotNull { it.sourceUri }.filter { it.isNotEmpty() }
            if (written.isEmpty()) {
                _state.value = _state.value.copy(
                    notice = "This split was made with an older version of the app. Add its parts yourself with Add parts."
                )
            } else {
                addParts(written)
            }
        }
    }

    fun removePart(partId: String) {
        val updatedList = _state.value.parts.filter { it.id != partId }
        validateList(updatedList)
    }

    fun reorderParts(fromIndex: Int, toIndex: Int) {
        val list = _state.value.parts.toMutableList()
        if (fromIndex in list.indices && toIndex in list.indices) {
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            validateList(list)
        }
    }

    fun sortByName() = validateList(_state.value.parts.sortedWith(compareBy(naturalOrder) { it.name }))

    /** Adds files at the end of the list, by name, and leaves out the ones that are already there. */
    fun addParts(uris: List<String>) {
        _state.value = _state.value.copy(verifying = true, error = null, notice = null)
        viewModelScope.launch {
            try {
                val alreadyListed = _state.value.parts.map { it.uriString }.toSet()
                val newUris = uris.distinct().filter { it !in alreadyListed }
                val repeated = uris.size - newUris.size

                val newParts = newUris.map { uriStr ->
                    val uri = Uri.parse(uriStr)
                    val docFile = DocumentFile.fromSingleUri(context, uri)
                    val name = docFile?.name ?: "Unknown Part"
                    val size = docFile?.length() ?: 0L

                    // Skip ffprobe check for byte-split parts to avoid errors/slowdowns
                    val isByte = partModeDetector.detectMode(uriStr) == PartMode.MKVSLICE
                    val probe = if (isByte) null else ffprobeEngine.probe(uriStr)

                    MergePart(
                        id = java.util.UUID.randomUUID().toString(),
                        index = 0,
                        name = name,
                        uriString = uriStr,
                        sizeBytes = size,
                        durationSec = probe?.format?.durationSeconds ?: 0.0,
                        audioTracks = probe?.streams?.count { it.codecType == "audio" },
                        subtitleTracks = probe?.streams?.count { it.codecType == "subtitle" }
                    )
                }.sortedWith(compareBy(naturalOrder) { it.name }) // the picker hands them over in any order

                if (repeated > 0) {
                    _state.value = _state.value.copy(
                        notice = if (repeated == 1) {
                            "1 file was already in the list, so it wasn't added again."
                        } else {
                            "$repeated files were already in the list, so they weren't added again."
                        }
                    )
                }
                if (newParts.isNotEmpty()) {
                    validateList(_state.value.parts + newParts)
                }
            } catch (e: Exception) {
                timber.log.Timber.tag("MergeOrder").w(e, "addParts failed")
                _state.value = _state.value.copy(
                    error = e.message ?: "Could not verify parts"
                )
            } finally {
                _state.value = _state.value.copy(verifying = false)
            }
        }
    }

    private fun validateList(changedList: List<MergePart>) {
        val list = changedList.mapIndexed { index, part -> part.copy(index = index, errorDetails = null) }
        // The check reads every file, so it is slow. The list changes at once, or the next move would
        // start from the old one, and a check of an older list must not put that list back.
        checkingJob?.cancel()
        if (list.isEmpty()) {
            _state.value = _state.value.copy(
                parts = list,
                isCompatible = true,
                compatibilityError = null,
                isLoading = false,
                checking = false,
                isByteMerge = false,
                byteMergeStatusText = null
            )
            return
        }

        _state.value = _state.value.copy(parts = list, checking = true)
        checkingJob = viewModelScope.launch {
            val partUris = list.map { it.uriString }
            val hasByteParts = partUris.any { partModeDetector.detectMode(it) == PartMode.MKVSLICE }
            
            if (hasByteParts) {
                val preFlight = preFlightEvaluator.evaluate(partUris)
                when (preFlight) {
                    is PreFlightResult.Ok -> {
                        // These parts are joined in the order of their own numbers, so they are shown in it
                        val place = preFlight.sortedUris.withIndex().associate { it.value to it.index }
                        _state.value = _state.value.copy(
                            parts = list.sortedBy { place[it.uriString] ?: 0 }.mapIndexed { index, part -> part.copy(index = index) },
                            isCompatible = true,
                            compatibilityError = null,
                            isLoading = false,
                            checking = false,
                            isByteMerge = true,
                            byteMergeStatusText = "Completeness check passed"
                        )
                    }
                    is PreFlightResult.Block -> {
                        _state.value = _state.value.copy(
                            parts = list,
                            isCompatible = false,
                            compatibilityError = preFlight.reason,
                            isLoading = false,
                            checking = false,
                            isByteMerge = true,
                            byteMergeStatusText = null
                        )
                    }
                }
            } else {
                try {
                    mergeValidator.validate(partUris)
                    _state.value = _state.value.copy(
                        parts = list,
                        isCompatible = true,
                        compatibilityError = null,
                        isLoading = false,
                        checking = false,
                        isByteMerge = false,
                        byteMergeStatusText = null
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val wrong = wrongPartIn(e.message)
                    _state.value = _state.value.copy(
                        parts = list.map { if (it.index + 1 == wrong) it.copy(errorDetails = "Not like part 1") else it },
                        isCompatible = false,
                        compatibilityError = e.message,
                        isLoading = false,
                        checking = false,
                        isByteMerge = false,
                        byteMergeStatusText = null
                    )
                }
            }
        }
    }

    fun getPartsUris(): String {
        return _state.value.parts.joinToString(",") { it.uriString }
    }
}
