# Smooth seeking on the video chip alone

Status: approved by the owner on 28 Dec 2026 ("should be fast for the AV1 codec", also in the background). On
`feature/smooth-video-chip`. Not merged.

## Problem

Smooth seeking slows down when another app is open: Android then takes two of the eight cores away, and the
processor copies every picture (and unpacks AV1). On a Galaxy S21 FE, behind Settings, measured with a test app:

| Clip | Now | Video chip alone |
|---|---|---|
| 30 s of 1080p AV1 | 13.3 s | 6.4 s |
| 60 s of 1080p H.264 | 24.4 s | 14.9 s |
| 18 s of 4K H.264 | 15.2 s | 8.5 s |

## Proposed change

The phone's decoder hands each picture straight to its encoder (`MediaCodec` with an input surface). FFmpeg still
copies the other tracks and joins the file. The chip is asked for a high speed (`KEY_OPERATING_RATE`). What the chip
can't take, or fails at, goes the way it goes now.

## Files touched

| Path | Intent |
|---|---|
| `domain/smooth/ChipEncoder.kt` | New: says which videos it takes, and encodes them |
| `domain/smooth/TsWriter.kt` | New: writes the encoder's pictures to a file that FFmpeg joins |
| `domain/smooth/SmoothEncoder.kt` | Tries the chip first, then the way of today |
| `domain/smooth/Av1Decoder.kt`, `DecoderTrial.kt`, `SmoothCommand.kt`, `SmoothDetails.kt` | The chip's name for every format, and the line in Details |

## Small window behind another app

Added on 28 Dec 2026, after the owner said yes to testing it on the S21 FE. There it kept the full speed: 3 min 40 s
for 30 minutes of 1080p AV1 against 7 min 17 s without it.

| Path | Intent |
|---|---|
| `ui/smooth/SmoothWindow.kt` | New: what the window shows, and when it is wanted |
| `MainActivity.kt`, `AndroidManifest.xml` | Goes into the window when the user leaves during a smooth seeking job, and back to the same page. The activity is no longer made anew when the screen turns, which the window needs |
| `ui/help/HelpScreen.kt`, `ui/smooth/SmoothScreen.kt` | Tell about it |

It is Android's own window, so it can be moved, closed, or forbidden in Android's settings for the app. The job goes
on without it, slower.

## Tests

Unit tests for the file writer, for what the chip takes and for Details. On the emulator, with Android's own
decoders: every picture is there, sound and picture start where they did, and a failing chip ends in the way of
today. On the S21 FE: the times in front and behind another app, and a 30 minute video.

## What this costs and cannot do

- The chip's file was up to 20% larger than FFmpeg's at the same setting (14.0 against 11.7 MB). Asking the encoder for a steady bit rate
  fixed it (22.3 MB where the usual way gives about 23, with the same picture quality).
- 10 bit, HDR and rotated videos stay on the way of today, or are refused as before.

## Migration notes

None.

## Rollback plan

Revert the commit.

## Open questions

None.
