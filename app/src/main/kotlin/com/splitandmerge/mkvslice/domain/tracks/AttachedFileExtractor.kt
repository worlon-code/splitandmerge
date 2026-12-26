package com.splitandmerge.mkvslice.domain.tracks

import com.splitandmerge.mkvslice.engine.EngineEvent
import com.splitandmerge.mkvslice.engine.FfmpegEngine
import com.splitandmerge.mkvslice.engine.StreamInfo
import kotlinx.coroutines.flow.collect
import timber.log.Timber
import java.io.File

/**
 * Takes the covers, and with [fonts] the other attached files too, out of [source]. The caller
 * deletes them. A file that can't be taken out is left out: the video matters more than its cover.
 */
suspend fun FfmpegEngine.extractAttachedFiles(
    source: String,
    streams: List<StreamInfo>,
    dir: File,
    fonts: Boolean
): List<AttachedFile> {
    val extraction = AttachedFiles.extraction(source, streams, dir, fonts) ?: return emptyList()
    execute(extraction.command).collect { event ->
        if (event is EngineEvent.Completed && event.exitCode != 0) {
            Timber.w("Taking out the attached files ended with exit code ${event.exitCode}")
        }
    }
    val (extracted, missing) = extraction.files.partition { it.file.length() > 0 }
    if (missing.isNotEmpty()) Timber.w("${missing.size} attached files could not be taken out")
    return extracted
}
