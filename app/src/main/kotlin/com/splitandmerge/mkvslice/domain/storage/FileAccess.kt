package com.splitandmerge.mkvslice.domain.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import timber.log.Timber

/**
 * Gives back the lasting access to files that no job needs any more.
 *
 * Android remembers only so many files and folders for an app. When there is one more, it forgets the
 * oldest without a word, and that is often the output folder, which was chosen once at the start.
 */
object FileAccess {

    data class Kept(val address: String, val isFolder: Boolean, val since: Long)

    /** What Android remembers for one app: 128 before Android 11, and 512 since. */
    private val androidLimit = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) 512 else 128

    /** The newest files may belong to a screen that is still open, so they always stay. */
    private const val NEWEST = 32

    /** [needed] are the addresses of files that a job may still read. */
    fun tidy(context: Context, needed: Set<String>) {
        val resolver = context.contentResolver
        val kept = resolver.persistedUriPermissions
        val unused = notNeeded(
            kept.map { Kept(it.uri.toString(), DocumentsContract.isTreeUri(it.uri), it.persistedTime) },
            needed,
            room = androidLimit / 2
        ).toSet()
        kept.filter { it.uri.toString() in unused }.forEach { permission ->
            var flags = 0
            if (permission.isReadPermission) flags = flags or Intent.FLAG_GRANT_READ_URI_PERMISSION
            if (permission.isWritePermission) flags = flags or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            release(context, permission.uri, flags)
        }
        if (unused.isNotEmpty()) Timber.tag("STARTUP").i("Gave back the access to %d files", unused.size)
    }

    private fun release(context: Context, uri: Uri, flags: Int) = try {
        context.contentResolver.releasePersistableUriPermission(uri, flags)
    } catch (e: SecurityException) {
        Timber.tag("STARTUP").w("A file's access was gone already")
    }

    /** The oldest files that no job needs, until no more than [room] are left. Folders always stay. */
    internal fun notNeeded(kept: List<Kept>, needed: Set<String>, room: Int, newest: Int = NEWEST): List<String> {
        val tooMany = kept.size - room
        if (tooMany <= 0) return emptyList()
        return kept.sortedBy { it.since }.dropLast(newest)
            .filter { !it.isFolder && it.address !in needed }
            .take(tooMany)
            .map { it.address }
    }
}
