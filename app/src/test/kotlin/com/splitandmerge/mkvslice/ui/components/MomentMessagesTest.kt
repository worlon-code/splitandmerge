package com.splitandmerge.mkvslice.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import com.splitandmerge.mkvslice.domain.storage.savedFile
import com.splitandmerge.mkvslice.ui.defaulttracks.keepAccess
import com.splitandmerge.mkvslice.ui.defaulttracks.openPicker
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** What the app says for a moment when something can't be done. */
class MomentMessagesTest {

    private val context = mockk<Context>(relaxed = true)
    private val said = mutableListOf<CharSequence>()

    @Before
    fun setUp() {
        mockkStatic(Toast::class, Uri::class, ClipData::class, DocumentsContract::class, Intent::class)
        mockkStatic("com.splitandmerge.mkvslice.domain.storage.SavedFileKt")
        mockkConstructor(Intent::class)
        every { Toast.makeText(any(), capture(said), any()) } returns mockk(relaxed = true)
        every { Uri.parse(any()) } returns mockk(relaxed = true)
        every { ClipData.newRawUri(any(), any()) } returns mockk(relaxed = true)
        every { Intent.createChooser(any(), any()) } returns mockk(relaxed = true)
        every { anyConstructed<Intent>().setDataAndType(any(), any()) } answers { self as Intent }
        every { anyConstructed<Intent>().setType(any()) } answers { self as Intent }
        every { anyConstructed<Intent>().putExtra(any(), any<Uri>()) } answers { self as Intent }
        every { anyConstructed<Intent>().addFlags(any()) } answers { self as Intent }
        every { anyConstructed<Intent>().clipData = any() } returns Unit
        every { anyConstructed<Intent>().action } returns Intent.ACTION_VIEW
        every { savedFile(any(), any()) } returns mockk(relaxed = true) { every { name } returns "a.mkv" }
    }

    @After
    fun tearDown() = unmockkAll()

    private fun noAppIsThere() = every { context.startActivity(any()) } throws ActivityNotFoundException()

    @Test
    fun `playing and sharing say when no app can do it`() {
        playVideo(context, "content://a")
        shareVideo(context, "content://a")
        assertEquals("nothing is said when it works", emptyList<CharSequence>(), said)

        noAppIsThere()
        playVideo(context, "content://a")
        shareVideo(context, "content://a")
        assertEquals(listOf<CharSequence>("No app on this device can play this video", "No app on this device can take this file"), said)
    }

    @Test
    fun `playing says when the video is gone or can't be opened`() {
        every { context.startActivity(any()) } throws SecurityException()
        playVideo(context, "content://a")
        every { savedFile(any(), any()) } returns null
        playVideo(context, "content://a")
        assertEquals(
            listOf<CharSequence>("This file couldn't be opened", "The file isn't there any more. It may have been moved, renamed or deleted."), said
        )
    }

    @Test
    fun `opening a folder says when it can't be done`() {
        every { DocumentsContract.isDocumentUri(any(), any()) } returns false
        every { DocumentsContract.getTreeDocumentId(any()) } returns "primary:Movies"
        every { DocumentsContract.buildDocumentUri(any(), any()) } returns mockk(relaxed = true)
        noAppIsThere()
        openFolder(context, "content://tree")
        every { context.startActivity(any()) } throws SecurityException()
        openFolder(context, "content://tree")
        assertEquals(listOf<CharSequence>("No app on this device can open folders", "This folder couldn't be opened"), said)
    }

    @Test
    fun `a place that the app may not change is not taken`() {
        assertTrue(keepAccess(context, mockk()))
        assertEquals(emptyList<CharSequence>(), said)

        every { context.contentResolver.takePersistableUriPermission(any(), any()) } throws SecurityException()
        assertFalse(keepAccess(context, mockk()))
        openPicker(context) { throw ActivityNotFoundException() }
        assertEquals(listOf<CharSequence>("The app may not change files there. Pick another place.", "This phone has no app to pick files with."), said)
    }
}
