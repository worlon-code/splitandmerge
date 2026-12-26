package com.splitandmerge.mkvslice.domain.tracks

import com.splitandmerge.mkvslice.engine.StreamInfo
import java.io.File

/** A cover picture or a font, taken out of a video so that it can be put into another one. */
data class AttachedFile(val file: File, val mimeType: String, val name: String)

/**
 * Cover pictures and fonts can't go through FFmpeg's normal track copy. A copied cover turns into a
 * video track of its own, and the merge reads its parts in a way that leaves attachments out. So
 * they are taken out into files first, then attached to the new video.
 */
object AttachedFiles {

    /** [command] writes every file in [files]. */
    data class Extraction(val command: List<String>, val files: List<AttachedFile>)

    /**
     * How to take the covers, and with [fonts] the other attached files too, out of [source] into
     * [dir]. Null when there is nothing to take out.
     */
    fun extraction(source: String, streams: List<StreamInfo>, dir: File, fonts: Boolean): Extraction? {
        val attachments = if (fonts) streams.filter { it.codecType == "attachment" } else emptyList()
        val covers = streams.filter { it.isCover }
        if (attachments.isEmpty() && covers.isEmpty()) return null

        val files = mutableListOf<AttachedFile>()
        val command = buildList {
            add("-hide_banner"); add("-y")
            attachments.forEachIndexed { i, stream ->
                val file = File(dir, "attached_font_$i")
                add("-dump_attachment:t:$i"); add(file.absolutePath)
                files += AttachedFile(
                    file = file,
                    mimeType = stream.attachmentMimeType ?: "application/octet-stream",
                    name = stream.attachmentName ?: "attachment_$i"
                )
            }
            add("-i"); add(source)
            covers.forEachIndexed { i, stream ->
                val file = File(dir, "attached_cover_$i")
                add("-map"); add("0:${stream.index}")
                add("-c"); add("copy")
                add("-frames:v"); add("1")
                add("-update"); add("1")
                add("-f"); add("image2")
                add(file.absolutePath)
                val (mimeType, extension) = pictureType(stream.codecName)
                files += AttachedFile(
                    file = file,
                    mimeType = stream.attachmentMimeType ?: mimeType,
                    name = stream.attachmentName ?: if (i == 0) "cover.$extension" else "cover_$i.$extension"
                )
            }
            if (covers.isEmpty()) {
                // FFmpeg wants at least one output. The attachments are written before it starts.
                add("-map"); add("0:v:0?")
                add("-map"); add("0:a:0?")
                add("-c"); add("copy")
                add("-t"); add("0")
                add("-f"); add("null")
                add("-")
            }
        }
        return Extraction(command, files)
    }

    /**
     * Arguments that attach [files] to an output that already carries [existing] attachments. The
     * output's own tracks have to be mapped before them.
     */
    fun attachArguments(files: List<AttachedFile>, existing: Int = 0): List<String> = buildList {
        files.forEach { add("-attach"); add(it.file.absolutePath) }
        files.forEachIndexed { i, attached ->
            add("-metadata:s:t:${existing + i}"); add("mimetype=${attached.mimeType}")
            add("-metadata:s:t:${existing + i}"); add("filename=${attached.name}")
        }
    }

    private fun pictureType(codec: String): Pair<String, String> = when (codec) {
        "png" -> "image/png" to "png"
        "gif" -> "image/gif" to "gif"
        "webp" -> "image/webp" to "webp"
        "bmp" -> "image/bmp" to "bmp"
        "tiff" -> "image/tiff" to "tiff"
        else -> "image/jpeg" to "jpg"
    }
}
