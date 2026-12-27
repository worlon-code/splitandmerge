package com.splitandmerge.mkvslice.domain.smooth

import java.io.OutputStream
import java.nio.ByteBuffer

/**
 * Writes one picture track into a transport stream, the kind of file that FFmpeg makes in the other way of
 * encoding. Every picture keeps its own time, there is no limit to the size, and nothing has to wait for the end.
 */
class TsWriter(private val out: OutputStream, private val codec: SmoothCodec) {

    private val packet = ByteArray(PACKET)
    private val counters = HashMap<Int, Int>()

    /** Adds a picture. [headers] go before it, which a jump to a keyframe needs. The time is in microseconds. */
    fun write(data: ByteBuffer, timeUs: Long, isKeyframe: Boolean, headers: ByteArray?) {
        if (isKeyframe) {
            table(PAT_PID, byteArrayOf(0x00, 0x01, 0xE0 or (PMT_PID shr 8), PMT_PID and 0xFF), tableId = 0x00)
            val type = if (codec == SmoothCodec.HEVC) 0x24 else 0x1B
            table(
                PMT_PID,
                byteArrayOf(
                    0xE0 or (VIDEO_PID shr 8), VIDEO_PID and 0xFF, 0xF0, 0x00,
                    type, 0xE0 or (VIDEO_PID shr 8), VIDEO_PID and 0xFF, 0xF0, 0x00
                ),
                tableId = 0x02
            )
        }
        val before = pictureHeader(timeUs) + (headers ?: ByteArray(0))
        var sent = 0
        val size = before.size + data.remaining()
        while (sent < size) {
            val isFirst = sent == 0
            var at = start(VIDEO_PID, isFirst)
            // A keyframe says so in its first packet, and the last packet is filled up
            val marks = if (isFirst && isKeyframe) 2 else 0
            val room = PACKET - at - marks
            val count = minOf(room, size - sent)
            val extra = PACKET - at - count
            if (extra > 0) {
                packet[3] = (packet[3].toInt() or 0x20).toByte()
                packet[at++] = (extra - 1).toByte()
                if (extra > 1) {
                    packet[at++] = if (marks > 0) 0x40 else 0x00
                    repeat(extra - 2) { packet[at++] = FILL }
                }
            }
            val fromBefore = minOf(count, before.size - sent).coerceAtLeast(0)
            if (fromBefore > 0) before.copyInto(packet, at, sent, sent + fromBefore)
            if (count > fromBefore) data.get(packet, at + fromBefore, count - fromBefore)
            out.write(packet)
            sent += count
        }
    }

    /** The first four bytes of a packet. Returns where the rest goes. */
    private fun start(pid: Int, isFirst: Boolean): Int {
        val counter = counters[pid] ?: 0
        counters[pid] = (counter + 1) and 0x0F
        packet[0] = 0x47
        packet[1] = ((if (isFirst) 0x40 else 0) or (pid shr 8)).toByte()
        packet[2] = pid.toByte()
        packet[3] = (0x10 or counter).toByte()
        return 4
    }

    private fun table(pid: Int, content: ByteArray, tableId: Int) {
        val length = content.size + 9
        val body = byteArrayOf(tableId, 0xB0 or (length shr 8), length and 0xFF, 0x00, 0x01, 0xC1, 0x00, 0x00) + content
        val check = crc(body)
        var at = start(pid, isFirst = true)
        packet[at++] = 0
        body.copyInto(packet, at)
        at += body.size
        for (shift in 24 downTo 0 step 8) packet[at++] = (check shr shift).toByte()
        packet.fill(FILL, at)
        out.write(packet)
    }

    /** The time counts in 90000ths of a second, and starts again after 26 hours, as in every such file. */
    private fun pictureHeader(timeUs: Long): ByteArray {
        val time = (timeUs * 9 + 50) / 100
        return byteArrayOf(
            0x00, 0x00, 0x01, 0xE0, 0x00, 0x00, 0x80, 0x80, 0x05,
            0x21 or ((time shr 29).toInt() and 0x0E),
            (time shr 22).toInt() and 0xFF,
            0x01 or ((time shr 14).toInt() and 0xFE),
            (time shr 7).toInt() and 0xFF,
            0x01 or ((time shl 1).toInt() and 0xFE)
        )
    }

    private fun byteArrayOf(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private fun crc(bytes: ByteArray): Int {
        var crc = -1
        for (byte in bytes) {
            crc = crc xor (byte.toInt() shl 24)
            repeat(8) { crc = if (crc < 0) (crc shl 1) xor 0x04C11DB7 else crc shl 1 }
        }
        return crc
    }

    private companion object {
        const val PACKET = 188
        const val PAT_PID = 0
        const val PMT_PID = 0x1000
        const val VIDEO_PID = 0x100
        const val FILL: Byte = -1
    }
}
