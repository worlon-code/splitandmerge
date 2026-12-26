package com.splitandmerge.mkvslice.domain.defaulttracks

import com.splitandmerge.mkvslice.domain.defaulttracks.model.ParsedMkv
import com.splitandmerge.mkvslice.domain.defaulttracks.model.RegionEdit
import com.splitandmerge.mkvslice.platform.io.FileDescriptorWrapper
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.CRC32

/**
 * FFmpeg starts the list of tracks with a checksum of the rest of it. A changed flag makes that
 * checksum wrong, and a player or a repair tool may then take the list for damaged.
 */
internal object TracksChecksum {

    /** The checksum element: one byte of ID, one of size, four of checksum. */
    private const val ELEMENT_SIZE = 6
    const val VALUE_SIZE = 4
    private const val TRACKS_ID_SIZE = 4

    /** The edit that makes the checksum fit after [edits], or null when the file has none. */
    fun edit(fd: FileDescriptorWrapper, parsed: ParsedMkv, edits: List<RegionEdit>): RegionEdit? {
        val checksumOffset = parsed.tracksChecksumOffset ?: return null
        val start = parsed.tracksOffset!!
        val end = maxOf(start + parsed.tracksSize!!, edits.maxOf { it.originalOffset + it.originalBytes.size })
        val changed = apply(edits, read(fd, start, end), start)
        return RegionEdit(checksumOffset, ByteArray(VALUE_SIZE), of(changed), "checksum")
    }

    /** True when the file has no checksum, or the right one. */
    fun isRight(fd: FileDescriptorWrapper, parsed: ParsedMkv): Boolean {
        val checksumOffset = parsed.tracksChecksumOffset ?: return true
        val start = parsed.tracksOffset!!
        val tracks = read(fd, start, start + parsed.tracksSize!!)
        val at = (checksumOffset - start).toInt()
        return tracks.copyOfRange(at, at + VALUE_SIZE).contentEquals(of(tracks))
    }

    /** The bytes that start at [start], with [edits] put in. */
    private fun apply(edits: List<RegionEdit>, original: ByteArray, start: Long): ByteArray {
        val out = ByteArrayOutputStream()
        var done = 0
        for (edit in edits.sortedBy { it.originalOffset }) {
            val at = (edit.originalOffset - start).toInt()
            out.write(original, done, at - done)
            out.write(edit.replacementBytes)
            done = at + edit.originalBytes.size
        }
        out.write(original, done, original.size - done)
        return out.toByteArray()
    }

    /** The checksum of the Tracks element that [bytes] start with, lowest byte first. */
    private fun of(bytes: ByteArray): ByteArray {
        val first = bytes[TRACKS_ID_SIZE].toInt() and 0xFF
        val width = Integer.numberOfLeadingZeros(first) - 23
        var size = (first and (0xFF shr width)).toLong()
        for (i in 1 until width) size = (size shl 8) or (bytes[TRACKS_ID_SIZE + i].toLong() and 0xFF)
        val content = TRACKS_ID_SIZE + width
        val crc = CRC32().apply { update(bytes, content + ELEMENT_SIZE, size.toInt() - ELEMENT_SIZE) }.value
        return ByteArray(VALUE_SIZE) { (crc ushr (8 * it)).toByte() }
    }

    private fun read(fd: FileDescriptorWrapper, start: Long, end: Long): ByteArray {
        val bytes = ByteArray((end - start).toInt())
        fd.seek(start, 0)
        var done = 0
        while (done < bytes.size) {
            val count = fd.read(bytes, done, bytes.size - done)
            if (count <= 0) throw IOException("The list of tracks can't be read")
            done += count
        }
        return bytes
    }
}
