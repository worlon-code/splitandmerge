package com.splitandmerge.mkvslice.engine.impl

import com.splitandmerge.mkvslice.engine.Keyframe
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyframeReaderTest {

    private val output = """
        [matroska,webm @ 0xb400007219e000] some, Kind of, Kept message
        0.000000,1250,K__
        0.042000,9000,___
        4.000000,69059,K__
        2.000000,34839,K__,
        6.000000,N/A,K__
        N/A,70000,K__
    """.trimIndent().toByteArray()

    private val expected =
        listOf(0.0 to 1250L, 2.0 to 34839L, 4.0 to 69059L, 6.0 to null).map { Keyframe(it.first, it.second, isNeededBefore = false) }

    @Test
    fun `keyframes come with their place in the file, in order of time`() {
        val reader = KeyframeReader()
        reader.accept(output, output.size)
        assertEquals(expected, reader.keyframes())
    }

    @Test
    fun `it does not matter where the output is cut into pieces`() {
        for (size in 1..output.size) {
            val reader = KeyframeReader()
            val piece = ByteArray(output.size)
            for (start in output.indices step size) {
                val end = minOf(start + size, output.size)
                output.copyInto(piece, 0, start, end)
                reader.accept(piece, end - start)
            }
            assertEquals("pieces of $size bytes", expected, reader.keyframes())
        }
    }

    @Test
    fun `a keyframe is needed before it is shown when an earlier picture is stored after it`() {
        fun isNeeded(vararg after: String): Boolean {
            val lines = (listOf("1.900000,10,___", "2.000000,20,K__") + after + listOf("4.000000,90,K__", "3.900000,99,___"))
                .joinToString("\n", postfix = "\n").toByteArray()
            return KeyframeReader().apply { accept(lines, lines.size) }.keyframes().first().isNeededBefore
        }
        assertEquals(false, isNeeded("2.166667,30,___", "2.041667,40,___"))
        assertEquals(true, isNeeded("1.958333,30,___", "2.041667,40,___"))
        assertEquals(true, isNeeded("2.166667,30,___", "1.958333,40,___"))
        assertEquals("a file without times", true, isNeeded("N/A,30,___"))
    }

    @Test
    fun `no output gives no keyframes`() {
        assertEquals(emptyList<Keyframe>(), KeyframeReader().keyframes())
    }
}
