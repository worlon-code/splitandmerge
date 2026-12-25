package com.splitandmerge.mkvslice.util.format

import org.junit.Assert.assertEquals
import org.junit.Test

class FolderNameTest {

    private val storage = "content://com.android.externalstorage.documents/tree/"

    @Test
    fun showsTheFolderAndNotItsAddress() {
        assertEquals("My Movies", folderNameFromAddress(storage + "primary%3AMovies%2FMy%20Movies"))
        assertEquals("A+B", folderNameFromAddress(storage + "1234-ABCD%3AA+B"))
        assertEquals("Movies", folderNameFromAddress(storage + "primary%3AMovies/document/primary%3AMovies%2FParts"))
    }

    @Test
    fun namesTheTopOfAStorage() {
        assertEquals("Internal storage", folderNameFromAddress(storage + "primary%3A"))
        assertEquals("SD card", folderNameFromAddress(storage + "1234-ABCD%3A"))
        assertEquals("Downloads", folderNameFromAddress("content://com.android.providers.downloads.documents/tree/downloads"))
    }

    @Test
    fun neverShowsANumberOrAnAddressAsAName() {
        assertEquals(UNNAMED_FOLDER, folderNameFromAddress("content://com.android.providers.downloads.documents/tree/msd%3A1234"))
        assertEquals(UNNAMED_FOLDER, folderNameFromAddress("content://cloud.example/tree/x9f2"))
        assertEquals(UNNAMED_FOLDER, folderNameFromAddress("content://something"))
        assertEquals("", folderNameFromAddress(""))
    }
}
