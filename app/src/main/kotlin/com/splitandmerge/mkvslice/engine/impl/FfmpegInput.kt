package com.splitandmerge.mkvslice.engine.impl

import android.content.Context
import android.net.Uri
import com.antonkarpenko.ffmpegkit.FFmpegKitConfig
import com.splitandmerge.mkvslice.engine.EngineError
import com.splitandmerge.mkvslice.util.log.UriRedactor
import timber.log.Timber
import java.io.FileNotFoundException

object FfmpegInput {

    /**
     * A path that FFmpeg can open. For a file behind a content address it works only once.
     *
     * The file is opened here first. When FFmpegKit can't open one, it goes on with the number of its
     * own "saf:" address as if that were an open file, so FFmpeg would read whatever the app has open
     * under that number. Such a job can wait forever.
     */
    fun pathOf(
        context: Context,
        uri: String,
        safPath: (Context, Uri) -> String = FFmpegKitConfig::getSafParameterForRead
    ): String {
        if (!uri.startsWith("content://")) return uri
        val address = Uri.parse(uri)
        val opened = try {
            context.contentResolver.openFileDescriptor(address, "r")
        } catch (e: Exception) {
            Timber.tag("ENGINE").w("Can't open %s: %s", UriRedactor.redact(uri), e.javaClass.simpleName)
            throw EngineError.InputUnreadable(uri, reasonFor(e))
        } ?: throw EngineError.InputUnreadable(uri, "not found")
        opened.close()
        return safPath(context, address)
    }

    private fun reasonFor(e: Exception) = when (e) {
        is FileNotFoundException, is IllegalArgumentException -> "not found"
        is SecurityException -> "no permission"
        else -> e.javaClass.simpleName
    }
}
