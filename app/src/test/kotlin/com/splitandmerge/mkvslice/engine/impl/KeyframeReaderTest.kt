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
        listOf(Keyframe(0.0, 1250L), Keyframe(2.0, 34839L), Keyframe(4.0, 69059L), Keyframe(6.0, null))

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
    fun `no output gives no keyframes`() {
        assertEquals(emptyList<Keyframe>(), KeyframeReader().keyframes())
    }
}
