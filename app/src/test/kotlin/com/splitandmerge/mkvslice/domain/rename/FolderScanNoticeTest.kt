package com.splitandmerge.mkvslice.domain.rename

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderScanNoticeTest {

    @Test
    fun saysNothingWhenEverythingWasRead() {
        assertNull(folderScanNotice(isFull = false, isTooDeep = false, unreadableFolders = 0))
    }

    @Test
    fun saysWhatWasLeftOut() {
        assertEquals(
            "The scan stopped at 1000 files. Some files may be missing from this list.",
            folderScanNotice(isFull = true, isTooDeep = false, unreadableFolders = 0)
        )
        assertEquals(
            "Folders deeper than 5 levels were left out. 2 folders couldn't be read. Some files may be missing from this list.",
            folderScanNotice(isFull = false, isTooDeep = true, unreadableFolders = 2)
        )
    }
}
