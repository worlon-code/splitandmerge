package com.splitandmerge.mkvslice.ui.components

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.documentfile.provider.DocumentFile
import com.splitandmerge.mkvslice.util.format.UNNAMED_FOLDER
import com.splitandmerge.mkvslice.util.format.folderNameFromAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The folder's name for the screen, or an empty text when no folder is set. */
@Composable
fun rememberFolderName(address: String): String {
    val context = LocalContext.current
    val name by produceState(folderNameFromAddress(address), address) {
        value = folderNameFromAddress(address)
        if (value == UNNAMED_FOLDER) {
            withContext(Dispatchers.IO) { askForFolderName(context, address) }?.let { value = it }
        }
    }
    return name
}

private fun askForFolderName(context: Context, address: String): String? = try {
    DocumentFile.fromTreeUri(context, Uri.parse(address))?.name?.ifBlank { null }
} catch (e: Exception) {
    null
}
