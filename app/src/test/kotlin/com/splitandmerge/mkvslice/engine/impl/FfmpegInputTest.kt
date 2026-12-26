package com.splitandmerge.mkvslice.engine.impl

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.splitandmerge.mkvslice.engine.EngineError
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.FileNotFoundException

class FfmpegInputTest {

    private val resolver = mockk<ContentResolver>()
    private val context = mockk<Context> { every { contentResolver } returns resolver }
    private var addresses = 0

    @Before
    fun setUp() {
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } returns mockk()
    }

    @After
    fun tearDown() = unmockkAll()

    @Test
    fun `a file that opens gets an address for FFmpeg, and is closed again`() {
        val opened = mockk<ParcelFileDescriptor>(relaxed = true)
        every { resolver.openFileDescriptor(any(), "r") } returns opened

        assertEquals("saf:7.mkv", pathOf("content://a/video"))
        verify(exactly = 1) { opened.close() }
    }

    @Test
    fun `a file that is gone never gets to FFmpeg`() {
        every { resolver.openFileDescriptor(any(), "r") } throws FileNotFoundException("gone")
        assertEquals("not found", refusal().reason)

        every { resolver.openFileDescriptor(any(), "r") } throws SecurityException("no")
        assertEquals("no permission", refusal().reason)

        every { resolver.openFileDescriptor(any(), "r") } returns null
        assertEquals("not found", refusal().reason)

        assertEquals(0, addresses)
    }

    @Test
    fun `an ordinary path stays as it is`() {
        assertEquals("/storage/a.mkv", pathOf("/storage/a.mkv"))
        verify(exactly = 0) { resolver.openFileDescriptor(any(), any()) }
    }

    private fun pathOf(uri: String) = FfmpegInput.pathOf(context, uri) { _, _ -> addresses++; "saf:7.mkv" }

    private fun refusal() = assertThrows(EngineError.InputUnreadable::class.java) {
        pathOf("content://a/video")
    }
}
