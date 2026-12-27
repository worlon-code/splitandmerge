package com.splitandmerge.mkvslice.domain.smooth

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

class TsWriterTest {

    private val file = ByteArrayOutputStream()
    private val writer = TsWriter(file, SmoothCodec.HEVC)

    private fun packets() = file.toByteArray().toList().chunked(188).map { it.toByteArray() }
    private fun ByteArray.at(i: Int) = this[i].toInt() and 0xFF
    private fun ByteArray.pid() = (at(1) and 0x1F shl 8) or at(2)

    /** What is in the packets of the picture, without the fill. */
    private fun content(packets: List<ByteArray>) = packets.filter { it.pid() == 0x100 }.fold(ByteArray(0)) { all, packet ->
        val start = if (packet.at(3) and 0x20 != 0) 5 + packet.at(4) else 4
        all + packet.copyOfRange(start, 188)
    }

    @Test
    fun aPictureOfAnySizeComesBackWhole() {
        for (size in 1..600) {
            for (isKeyframe in listOf(true, false)) {
                file.reset()
                val picture = ByteArray(size) { it.toByte() }
                writer.write(ByteBuffer.wrap(picture), 0, isKeyframe, null)
                assertEquals(0, file.size() % 188)
                packets().forEach { assertEquals(0x47, it.at(0)) }
                assertArrayEquals("size $size", picture, content(packets()).drop(14).toByteArray())
            }
        }
    }

    @Test
    fun theTimeIsInTheHeader() {
        // The largest number that fits is 33 bits long
        for (time in listOf(0L, 33_333L, 3_600_000_000L, 90_000_000_000L)) {
            file.reset()
            writer.write(ByteBuffer.wrap(ByteArray(10)), time, false, null)
            val header = content(packets())
            val read = (header.at(9).toLong() shr 1 and 7 shl 30) or (header.at(10).toLong() shl 22) or
                (header.at(11).toLong() shr 1 shl 15) or (header.at(12).toLong() shl 7) or (header.at(13).toLong() shr 1)
            assertEquals(time * 9 / 100.0, read.toDouble(), 0.5)
        }
    }

    @Test
    fun aKeyframeComesWithItsHeadersAndTables() {
        writer.write(ByteBuffer.wrap(byteArrayOf(5, 6)), 0, true, byteArrayOf(1, 2, 3))
        writer.write(ByteBuffer.wrap(byteArrayOf(7)), 33_333, false, null)
        val packets = packets()
        assertEquals(listOf(0, 0x1000, 0x100, 0x100), packets.map { it.pid() })
        assertEquals("the kind of picture", 0x24, packets[1].at(17))
        assertEquals("a player can start here", 0x40, packets[2].at(5))
        assertEquals("counted", listOf(0, 1), packets.drop(2).map { it.at(3) and 0x0F })
        assertArrayEquals(byteArrayOf(1, 2, 3, 5, 6), content(packets.take(3)).drop(14).toByteArray())
    }
}
