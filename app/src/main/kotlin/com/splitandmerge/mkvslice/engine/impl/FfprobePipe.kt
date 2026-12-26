package com.splitandmerge.mkvslice.engine.impl

import android.content.Context
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileDescriptor
import java.util.UUID

/**
 * Hands over what ffprobe writes, piece by piece, while it is still working.
 *
 * FFmpegKit turns everything that ffprobe prints into log entries, several for each line, and keeps
 * them in memory. A video of a few hours has hundreds of thousands of lines, which is more than an app
 * may use, so Android ended the app. A named pipe needs neither memory nor free space.
 */
internal object FfprobePipe {

    private const val OWNER_ONLY = 384 // 0600
    private const val BUFFER_BYTES = 64 * 1024
    private const val WAIT_MS = 20L

    /** Runs [write] with the pipe's path, which ffprobe takes as `-o`, and gives each piece to [onBytes]. */
    suspend fun <T> read(
        context: Context,
        onBytes: (bytes: ByteArray, count: Int) -> Unit,
        write: suspend (path: String) -> T
    ): T = coroutineScope {
        // In a folder of its own, for the clean-up below
        val dir = File(context.cacheDir, "ffprobe-${UUID.randomUUID()}").apply { mkdirs() }
        val pipe = File(dir, "out.pipe")
        Os.mkfifo(pipe.path, OWNER_ONLY)
        try {
            // Without O_NONBLOCK this would wait until ffprobe opens the other end
            val end = Os.open(pipe.path, OsConstants.O_RDONLY or OsConstants.O_NONBLOCK, 0)
            try {
                val writing = async { write(pipe.path) }
                val buffer = ByteArray(BUFFER_BYTES)
                while (true) {
                    ensureActive()
                    // Asked before reading, so that the last piece is not missed
                    val ended = writing.isCompleted
                    val count = readSome(end, buffer)
                    if (count > 0) onBytes(buffer, count) else if (ended) break else delay(WAIT_MS)
                }
                writing.await()
            } finally {
                Os.close(end)
            }
        } finally {
            // A run that is stopped before it opened the pipe would make an ordinary file with that name.
            // Renaming the folder takes the whole path away in one step.
            val gone = File(context.cacheDir, "${dir.name}.old")
            (if (dir.renameTo(gone)) gone else dir).deleteRecursively()
        }
    }

    /** 0 when there is nothing to read now. */
    private fun readSome(end: FileDescriptor, buffer: ByteArray): Int = try {
        Os.read(end, buffer, 0, buffer.size)
    } catch (e: ErrnoException) {
        if (e.errno == OsConstants.EAGAIN || e.errno == OsConstants.EINTR) 0 else throw e
    }
}
