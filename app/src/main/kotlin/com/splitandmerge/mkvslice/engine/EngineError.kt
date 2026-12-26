package com.splitandmerge.mkvslice.engine

import com.splitandmerge.mkvslice.util.format.formatFileSize

sealed class EngineError : Exception() {
    data class InsufficientStorage(val needed: Long, val have: Long) : EngineError() {
        override val message: String
            get() = "Insufficient storage: this job needs ${formatFileSize(needed)} of free space on your phone, " +
                "and only ${formatFileSize(have)} is free."
    }
    data class InputUnreadable(val uri: String, val reason: String) : EngineError() {
        override val message: String get() = "A file can't be opened. It may have been moved or deleted. ($reason)"
    }
    /** FFmpeg can't make sense of a file: it is damaged, empty or something else than a video. */
    class NotAVideo : EngineError() {
        override val message: String
            get() = "This file can't be read. It may be damaged, or it isn't a video."
    }
    data class OutputWritePermission(val uri: String) : EngineError()
    data class CodecMismatch(val partIdx: Int, val detail: String) : EngineError()
    data object Cancelled : EngineError()
    data class Other(val exitCode: Int, val stderrTail: String) : EngineError()
}
