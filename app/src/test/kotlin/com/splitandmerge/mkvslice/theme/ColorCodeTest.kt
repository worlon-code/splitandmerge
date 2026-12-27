package com.splitandmerge.mkvslice.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorCodeTest {

    @Test
    fun `a code is read with and without its sign, in capitals or not`() {
        val blue = 0xFF1A5FD0.toInt()
        listOf("#1A5FD0", "1a5fd0", " #1a5FD0 ").forEach { assertEquals(it, blue, colorFromCode(it)) }
    }

    @Test
    fun `anything else is no colour`() {
        listOf("", "#", "#12", "#1A5FD", "#1A5FD00", "blue", "#GG0000").forEach { assertNull(it, colorFromCode(it)) }
    }

    @Test
    fun `every ready colour comes back from its code`() {
        AppColor.entries.forEach { assertEquals(it.label, it.seed, colorFromCode(codeOfColor(it.seed))) }
        assertEquals("#000000", codeOfColor(0xFF000000.toInt()))
    }
}
