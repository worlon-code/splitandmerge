package com.splitandmerge.mkvslice.engine.impl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RepeatedLinesTest {

    @Test
    fun theSameComplaintForEveryPictureIsCutShort() {
        val lines = RepeatedLines(most = 3)
        val noted = (1..5_000).count { lines.isWorthNoting("[av1 @ 0xb40000$it] Get current frame error") }
        assertEquals(3, noted)
        assertTrue(lines.isWorthNoting("Output file is empty, nothing was encoded"))
        assertEquals(listOf("4997 more like: [av# @ #] Get current frame error"), lines.leftOut())
    }

    @Test
    fun progressAndSmallPiecesAreAllKept() {
        val lines = RepeatedLines(most = 3)
        assertTrue((1..100).all { lines.isWorthNoting("frame=  $it fps=30 q=-1.0 size=1024kB time=00:00:0$it.00 speed=1x") })
        assertTrue((1..100).all { lines.isWorthNoting("    Metadata:") })
        assertEquals(emptyList<String>(), lines.leftOut())
    }
}
