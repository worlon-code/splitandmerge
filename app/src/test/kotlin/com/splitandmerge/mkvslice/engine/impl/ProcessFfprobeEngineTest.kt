package com.splitandmerge.mkvslice.engine.impl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Unit tests for [parseFfprobeJson] — the pure JSON parser behind ProcessFfprobeEngine.probe().
 *
 * Covers the production crash where ffmpeg-kit interleaved libav log lines into the captured
 * ffprobe output (e.g. "[eac3 @ 0x...]" on E-AC3 files, "[matroska,webm @ 0x...]" on the 59 GB
 * file), which made kotlinx.serialization throw "Unexpected JSON token ... got [".
 *
 * No mocking and no Android Context are needed: parsing is a pure function.
 */
class ProcessFfprobeEngineTest {

    private val cleanJson = """
        {
          "format": {
            "filename": "sample.mkv",
            "nb_streams": 2,
            "format_name": "matroska,webm",
            "duration": "120.500000",
            "size": "123456789",
            "bit_rate": "1500000"
          },
          "streams": [
            {
              "index": 0,
              "codec_type": "video",
              "codec_name": "h264",
              "width": 1920,
              "height": 1080
            },
            {
              "index": 1,
              "codec_type": "audio",
              "codec_name": "eac3",
              "channels": 6,
              "tags": { "language": "tel" },
              "disposition": { "default": 1 }
            }
          ]
        }
    """.trimIndent()

    @Test
    fun cleanJson_parsesAllFields() {
        val result = parseFfprobeJson(cleanJson)

        assertEquals("sample.mkv", result.format.filename)
        assertEquals(2, result.format.nbStreams)
        assertEquals("matroska,webm", result.format.formatName)
        assertEquals(120.5, result.format.durationSeconds, 0.001)
        assertEquals(123456789L, result.format.sizeBytes)
        assertEquals(1500000L, result.format.bitRate)

        assertEquals(2, result.streams.size)
        assertEquals("video", result.streams[0].codecType)
        assertEquals("h264", result.streams[0].codecName)
        assertEquals(1920, result.streams[0].width)
        assertEquals(1080, result.streams[0].height)
        assertEquals("audio", result.streams[1].codecType)
        assertEquals("eac3", result.streams[1].codecName)
        assertEquals(6, result.streams[1].channels)
        assertEquals("tel", result.streams[1].language)
        assertEquals(1, result.streams[1].disposition["default"])
    }

    @Test
    fun frameRate_isReadAsANumber_andUnknownOnesAreLeftOut() {
        fun rate(average: String, stored: String) = parseFfprobeJson(
            cleanJson.replace("\"width\": 1920,", "\"width\": 1920, \"avg_frame_rate\": \"$average\", \"r_frame_rate\": \"$stored\", \"pix_fmt\": \"yuv420p10le\",")
        ).streams[0]

        assertEquals(23.976, rate("24000/1001", "24/1").frameRate!!, 0.001)
        assertEquals(25.0, rate("0/0", "25/1").frameRate!!, 0.0)
        // A header that is wrong, as a phone's encoder wrote it
        assertEquals(24.0, rate("30000/1", "24/1").measuredFrameRate!!, 0.0)
        assertEquals(null, rate("0/0", "0/0").frameRate)
        assertEquals("yuv420p10le", rate("25/1", "25/1").pixelFormat)
    }

    /**
     * The real crash shape: "{" then a newline then an E-AC3 DECODER log line, then the rest
     * of the JSON. indexOf('{')+substring alone would NOT fix this (the '{' is at offset 0);
     * the log line must be stripped.
     */
    @Test
    fun eac3DecoderLogPollution_isStrippedAndParsed() {
        val polluted = cleanJson.replaceFirst(
            "{",
            "{\n[eac3 @ 0xb400007193dd5800] incomplete frame"
        )

        val result = parseFfprobeJson(polluted)

        assertEquals("sample.mkv", result.format.filename)
        assertEquals(2, result.streams.size)
        assertEquals("eac3", result.streams[1].codecName)
    }

    /** The 59 GB file case: a matroska/webm DEMUXER log line interleaved after "{". */
    @Test
    fun matroskaDemuxerLogPollution_isStrippedAndParsed() {
        val polluted = cleanJson.replaceFirst(
            "{",
            "{\n[matroska,webm @ 0xb400007219e000] Could not find codec parameters"
        )

        val result = parseFfprobeJson(polluted)

        assertEquals("sample.mkv", result.format.filename)
        assertEquals(2, result.streams.size)
    }

    /** Multiple interleaved log lines (a leading demuxer line + an interior decoder line). */
    @Test
    fun multipleLogLines_areStripped() {
        val polluted = "[matroska,webm @ 0x1a2b] Estimating duration from bitrate\n" +
            cleanJson.replaceFirst("{", "{\n[eac3 @ 0x3c4d] channel element error")

        val result = parseFfprobeJson(polluted)

        assertEquals("sample.mkv", result.format.filename)
        assertEquals(2, result.streams.size)
    }

    /** Output with no JSON object at all (e.g. only log lines) fails clearly, not with a parser crash. */
    @Test
    fun noJsonObject_throwsIllegalArgument() {
        assertThrows(IllegalArgumentException::class.java) {
            parseFfprobeJson("[eac3 @ 0x1] no json present on this run")
        }
    }

    @Test
    fun whatAnEncoderHasToKnowIsRead() {
        fun video(more: String) = parseFfprobeJson(cleanJson.replace("\"width\": 1920,", "\"width\": 1920, $more,")).streams[0]

        val plain = parseFfprobeJson(cleanJson).streams[0]
        assertEquals(listOf(null, null, null, null), listOf(plain.bitRate, plain.colorTransfer, plain.fieldOrder, plain.displayAspect))
        assertEquals(0, plain.rotation)
        assertEquals(listOf(false, false), listOf(plain.isDolbyVision, plain.isStereo3d))

        assertEquals(5_000_000L, video("\"bit_rate\": \"5000000\"").bitRate)
        assertEquals(4_000_000L, video("\"tags\": { \"BPS\": \"4000000\" }").bitRate)
        assertEquals("smpte2084", video("\"color_transfer\": \"smpte2084\"").colorTransfer)
        assertEquals("tt", video("\"field_order\": \"tt\"").fieldOrder)
        assertEquals("16:9", video("\"sample_aspect_ratio\": \"64:45\", \"display_aspect_ratio\": \"16:9\"").displayAspect)
        // The pixels are square, so the size tells the shape
        assertEquals(null, video("\"sample_aspect_ratio\": \"1:1\", \"display_aspect_ratio\": \"16:9\"").displayAspect)
        assertEquals(true, video("\"tags\": { \"stereo_mode\": \"left_right\" }").isStereo3d)
        assertEquals(false, video("\"tags\": { \"stereo_mode\": \"mono\" }").isStereo3d)
    }

    @Test
    fun theNotesOnAPictureAreReadFromTheDescription() {
        fun video(vararg notes: String) = withPictureNotes(
            parseFfprobeJson(cleanJson),
            """
            Input #0, mov,mp4,m4a,3gp,3g2,mj2, from 'film.mp4':
              Stream #0:0[0x1](und): Video: h264 (avc1 / 0x31637661), yuv420p(progressive), 1920x1080, 24 fps (default)
                Metadata:
                  handler_name    : displaymatrix: rotation of 45.00 degrees
                Side data:
            """.trimIndent() + notes.joinToString("") { "\n      $it" } + "\n" + """
              Stream #0:1[0x2](und): Audio: aac, 44100 Hz, mono, fltp (default)
                Side data:
                  displaymatrix: rotation of 180.00 degrees
            """.trimIndent()
        ).streams[0]

        assertEquals(-90, video("displaymatrix: rotation of -90.00 degrees").rotation)
        assertEquals(0, video().rotation)
        val dolby = video("DOVI configuration record: version: 1.0, profile: 8, level: 1", "Content Light Level Metadata, MaxCLL=1000")
        assertEquals(listOf(true, false), listOf(dolby.isDolbyVision, dolby.isStereo3d))
        assertEquals(true, video("stereo3d: side by side").isStereo3d)
        assertEquals(false, video("stereo3d: 2D").isStereo3d)
        // As FFmpeg 8.1 words them
        assertEquals(90, video("Display Matrix: rotation of 90.00 degrees").rotation)
        assertEquals(true, video("Stereo 3D: side by side, view: packed, primary eye: none").isStereo3d)
        assertEquals(false, video("Stereo 3D: 2D, view: packed, primary eye: none").isStereo3d)
    }
}
