package com.splitandmerge.mkvslice.domain.storage

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File

/** The file or folder at an address saved with a job, or null when it isn't there any more. */
fun savedFile(context: Context, address: String?): DocumentFile? {
    if (address.isNullOrBlank()) return null
    val uri = Uri.parse(address)
    val file = if (uri.scheme == "file") {
        uri.path?.let { DocumentFile.fromFile(File(it)) }
    } else {
        DocumentFile.fromSingleUri(context, uri)
    }
    return file?.takeIf { it.exists() }
}
