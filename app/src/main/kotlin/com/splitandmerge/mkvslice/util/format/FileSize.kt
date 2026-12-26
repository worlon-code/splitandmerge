package com.splitandmerge.mkvslice.util.format

import java.util.Locale

/** "2.10 GB", "45.3 MB", "12 KB" or "300 bytes", so that a small file never reads "0.00 GB". */
fun formatFileSize(bytes: Long): String {
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes bytes"
    }
}

/** For estimates, which are kept in GB. */
fun formatSizeGb(gb: Float): String = formatFileSize((gb.toDouble() * 1024 * 1024 * 1024).toLong())
