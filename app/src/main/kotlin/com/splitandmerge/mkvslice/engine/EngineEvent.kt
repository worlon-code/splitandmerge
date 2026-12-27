package com.splitandmerge.mkvslice.engine

sealed class EngineEvent {
    data class Started(val token: String) : EngineEvent()
    data class Progress(val timeSeconds: Double, val speed: Double) : EngineEvent()

    /** [couldNotDecode] tells that FFmpeg could not read a picture or a sound, be it one or all of them. */
    data class Completed(val exitCode: Int, val couldNotDecode: Boolean = false) : EngineEvent()
}
