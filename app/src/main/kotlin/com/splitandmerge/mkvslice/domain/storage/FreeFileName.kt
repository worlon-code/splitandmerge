package com.splitandmerge.mkvslice.domain.storage

import androidx.documentfile.provider.DocumentFile

/** Returns [name], or "name (1).ext", "name (2).ext" and so on when it is already taken in [dir]. */
fun freeFileName(dir: DocumentFile, name: String): String {
    fun taken(candidate: String) = dir.findFile(candidate)?.exists() == true
    if (!taken(name)) return name

    val base = name.substringBeforeLast('.', name)
    val extension = if (name.contains('.')) "." + name.substringAfterLast('.') else ""
    var n = 1
    while (taken("$base ($n)$extension")) n++
    return "$base ($n)$extension"
}
