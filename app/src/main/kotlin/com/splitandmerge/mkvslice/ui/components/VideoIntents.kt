package com.splitandmerge.mkvslice.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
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
