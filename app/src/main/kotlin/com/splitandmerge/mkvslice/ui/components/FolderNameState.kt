package com.splitandmerge.mkvslice.ui.components

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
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

/** The free bytes in the folder's storage, or null when Android doesn't tell. */
@Composable
fun rememberFreeSpace(address: String): Long? {
    val free by produceState<Long?>(null, address) {
        value = if (address.isEmpty()) null else withContext(Dispatchers.IO) { freeSpaceOf(address) }
    }
    return free
}

private fun freeSpaceOf(address: String): Long? = try {
    // Such as "primary:Movies", or "1A2B-3C4D:Movies" on a card
    val volume = DocumentsContract.getTreeDocumentId(Uri.parse(address)).substringBefore(':', "")
    val path = when {
        volume == "primary" -> Environment.getExternalStorageDirectory().path
        CARD_NAME.matches(volume) -> "/storage/$volume"
        else -> null
    }
    path?.let { StatFs(it).availableBytes }?.takeIf { it > 0 }
} catch (e: Exception) {
    null
}

private val CARD_NAME = Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}")
