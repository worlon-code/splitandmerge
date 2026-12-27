package com.splitandmerge.mkvslice.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import com.splitandmerge.mkvslice.domain.storage.savedFile
import timber.log.Timber

/** Opens a saved video in a player app. */
fun playVideo(context: Context, address: String) = sendToApp(context, address, "No app on this device can play this video") { uri, type ->
    Intent(Intent.ACTION_VIEW).setDataAndType(uri, type)
}

/** Offers a saved video to the apps that can receive it. */
fun shareVideo(context: Context, address: String) = sendToApp(context, address, "No app on this device can take this file") { uri, type ->
    Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
}

/** Shows a folder in the phone's own files app. With [isFile], [address] is a file in that folder. */
fun openFolder(context: Context, address: String, isFile: Boolean = false) {
    val problem = try {
        val uri = folderDocument(context, Uri.parse(address), isFile)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR)
        )
        null
    } catch (e: ActivityNotFoundException) {
        "No app on this device can open folders"
    } catch (e: Exception) {
        Timber.w(e, "Couldn't open the folder")
        "This folder couldn't be opened"
    }
    if (problem != null) Toast.makeText(context, problem, Toast.LENGTH_LONG).show()
}

/**
 * The folder itself, as a files app knows it. This app only has a permission for the folder that the person picked,
 * so it can't pass one on: Android refuses to open anything if a permission is added here.
 */
private fun folderDocument(context: Context, uri: Uri, isFile: Boolean): Uri {
    val id = if (DocumentsContract.isDocumentUri(context, uri)) DocumentsContract.getDocumentId(uri) else DocumentsContract.getTreeDocumentId(uri)
    return DocumentsContract.buildDocumentUri(uri.authority, if (isFile) folderOfFile(id) else id)
}

/** "primary:Movies/Film.mkv" is in "primary:Movies", and "primary:Film.mkv" in "primary:". */
internal fun folderOfFile(id: String): String = if ('/' in id) id.substringBeforeLast('/') else id.substringBefore(':') + ":"

private fun sendToApp(context: Context, address: String, noApp: String, build: (Uri, String) -> Intent) {
    val problem = try {
        val file = savedFile(context, address)
        if (file == null) {
            "The file isn't there any more. It may have been moved, renamed or deleted."
        } else {
            val intent = build(file.uri, videoTypeFor(file.name.orEmpty()))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            // The right to read goes along with the clip, also through the list of apps
            intent.clipData = ClipData.newRawUri(null, file.uri)
            // Playing uses the person's usual player. Sharing always shows the list.
            context.startActivity(if (intent.action == Intent.ACTION_SEND) Intent.createChooser(intent, null) else intent)
            null
        }
    } catch (e: ActivityNotFoundException) {
        noApp
    } catch (e: Exception) {
        Timber.w(e, "Couldn't pass the video to another app")
        "This file couldn't be opened"
    }
    if (problem != null) Toast.makeText(context, problem, Toast.LENGTH_LONG).show()
}

/** Players choose by this type. A storage app may give a general one for MKV, so go by the name. */
internal fun videoTypeFor(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "mkv" -> "video/x-matroska"
    "mp4", "m4v" -> "video/mp4"
    "webm" -> "video/webm"
    "mov" -> "video/quicktime"
    "avi" -> "video/x-msvideo"
    "ts", "m2ts", "mts" -> "video/mp2t"
    else -> "video/*"
}
