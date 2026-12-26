package com.splitandmerge.mkvslice.domain.splitter

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PartCheckTest {
    @get:Rule val folder = TemporaryFolder()

    private fun hasContent(vararg bytes: Int) = PartCheck.hasContent(
        folder.newFile().apply { writeBytes(ByteArray(1000) + bytes.map { it.toByte() } + ByteArray(20)) }
    )

    @Test fun `a part with sound or pictures is good`() = assertTrue(hasContent(0x1F, 0x43, 0xB6, 0x75))

    @Test fun `the mark is found after a false start`() = assertTrue(hasContent(0x1F, 0x43, 0x1F, 0x43, 0xB6, 0x75))

    @Test fun `a part with only a header is empty`() = assertFalse(hasContent(0x1F, 0x43, 0xB6, 0x74))

    @Test fun `a file of no bytes is empty`() = assertFalse(PartCheck.hasContent(folder.newFile()))
}
