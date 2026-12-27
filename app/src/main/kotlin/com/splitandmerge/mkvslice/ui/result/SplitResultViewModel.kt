package com.splitandmerge.mkvslice.ui.result

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splitandmerge.mkvslice.data.db.JobDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class OutputFile(
    val name: String,
    val sizeBytes: Long,
    val uri: String,
    /** Where the part is in the whole video. Both are 0 for exact byte parts, which can't be played. */
    val startSeconds: Double = 0.0,
    val endSeconds: Double = 0.0
) {
    val seconds get() = endSeconds - startSeconds
}

data class SplitResultUiState(
    val isLoading: Boolean = true,
    val baseName: String = "",
    val partCount: Int = 0,
    val outputs: List<OutputFile> = emptyList(),
    /** The folder with the parts, or an empty text for a split from before it was saved. */
    val folder: String = "",
    val error: String? = null
)

@HiltViewModel
class SplitResultViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val jobDao: JobDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplitResultUiState())
    val uiState: StateFlow<SplitResultUiState> = _uiState.asStateFlow()

    private val jobId: String = checkNotNull(savedStateHandle.get<String>("jobId"))

    init {
        loadResult()
    }

    private fun loadResult() {
        viewModelScope.launch {
            try {
                val job = jobDao.getById(jobId)
                if (job == null) {
                    _uiState.value = SplitResultUiState(
                        isLoading = false,
                        error = "Job not found (id=$jobId)"
                    )
                    return@launch
                }

                val parts = jobDao.getPartsForJob(jobId)

                val outputs = parts.map { part ->
                    OutputFile(
                        name = part.name,
                        sizeBytes = part.sizeBytes ?: 0L,
                        uri = part.sourceUri ?: "",
                        startSeconds = part.startSec,
                        endSeconds = part.endSec
                    )
                }

                _uiState.value = SplitResultUiState(
                    isLoading = false,
                    baseName = job.outputBaseName,
                    partCount = parts.size,
                    outputs = outputs,
                    folder = job.outputUri ?: "",
                    error = null
                )
            } catch (e: Exception) {
                Timber.e(e, "Failed to load split result for job $jobId")
                _uiState.value = SplitResultUiState(
                    isLoading = false,
                    error = e.message ?: "Unknown error occurred"
                )
            }
        }
    }
}
