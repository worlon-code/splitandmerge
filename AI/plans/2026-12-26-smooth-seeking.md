# Smooth seeking: re-encode one video or a batch

Status: APPROVED by the owner on 2026-12-26. First step 1 ("Build the trial"), and after the trial had worked
on two phones the section itself: "let's use the actual app so reencode that new feature are not getting tested
right we need them to get tested also". Steps 2 to 4 are built on the branch `feature/smooth-seeking`.

## Problem

A player can only jump to a keyframe, which is a complete picture. Many videos have one every 10 to 20
seconds, so seeking lands in the wrong place or waits. The only cure is to encode the picture again
with a keyframe every second. The owner asked for this on 2026-12-26, for one video or a batch, in any
format.

## This needs an exception to a rule

`AGENTS.md` says "NEVER re-encode video or audio". This plan asks for one exception: **this feature,
and only its video track, may be re-encoded.** Audio, subtitles, chapters and fonts are still copied.
Split, merge, default tracks and rename keep the rule.

The owner confirmed this scope on 2026-12-26: re-encoding is a separate new section of the app, and
the features that exist today don't re-encode.

The rule against GPL parts, such as x264, stays for everything.

## What was looked at

| Way | Reads | Writes | Keeps all tracks | Verdict |
|---|---|---|---|---|
| **FFmpeg with the phone's own encoder** (`h264_mediacodec`, `hevc_mediacodec`) | Everything FFmpeg reads: MKV, MP4, AVI, MOV, TS, WebM, WMV and more | MKV, like the rest of the app | Yes | **Chosen.** The library is already in the app and holds these encoders. No GPL part and no new library. |
| Android's Media3 Transformer | What Android's player library reads, a shorter list | MP4, or WebM with extra code. No MKV. | Its guide doesn't mention subtitles | A new library, and a second set of rules for what is kept. |
| FFmpeg with x264 | Everything | MKV | Yes | Not allowed: GPL. It would also run on the processor alone, so it is slow and hot on a phone. |

Checked on a computer on 2026-12-26: the planned command was run on MKV, MP4, AVI, WMV, WebM and TS
samples, with a computer encoder in place of the phone's. Every audio and subtitle track and every
picture was kept, and the longest gap between keyframes went from 12 to 20 seconds down to 1 second.
**Not checked yet:** the phone's encoder itself, its speed, and the size and quality it gives. That
needs a real phone, and is the first step below.

## Proposed change

1. **A section of its own.** "Smooth seeking" gets its own entry in the library and its own screens. No
   other feature leads into it or uses it. Pick one video, several, or a folder.
2. **Look first.** The app reads each video's keyframes and marks it *Needs it*, *Already smooth* (one
   at least every 2 seconds) or *Can't be done here*, with the reason. Only the first kind is ticked, so nothing is
   encoded for no gain.
3. **Choose once for the whole batch.** Quality: *Same size*, *Better* (larger) or *Smaller*, and the
   output folder. The keyframe distance is 1 second, the shortest that the phone's encoder takes here.
4. **Run as a queue.** Each video is its own job in the queue the app already has: one at a time, each
   with its own progress, Cancel and Retry. A video that fails doesn't stop the others.
5. **The original is never touched.** The result is a new file, `Name (smooth).mkv`, checked for
   length and tracks before the job says Done.

## Limits, and how the app deals with them

- **Time.** Encoding is far slower than copying. The first phone test measures it, and the app then
  shows an estimate before you start.
- **6 hours a day.** Android 15 limits background work. The job says so when it was stopped by this, and Retry starts it again.
- **Quality.** Each encode loses a little. *Better* keeps the loss small.
- **HDR and 10-bit video.** FFmpeg's link to the phone's encoder takes 8-bit pictures only, so these
  would lose their colours. The first version marks them *Can't be done here*.
- **Dolby Vision, 3D and interlaced video.** Same: not in the first version.
- **Phones differ.** The app asks the phone which encoders it has and the largest picture they take.
- **Heat and battery.** One video at a time, and a message if the battery is low and not charging.
- **Space.** The app checks for room for the whole batch before it starts.

## Files touched (paths + intent)

- New `domain/smooth/`: `SeekCheck.kt` (is it needed), `SmoothCommand.kt` (the FFmpeg command),
  `EncoderChoice.kt` (what the phone has), `SmoothEncoder.kt` (runs one job)
- New `ui/smooth/`: pick and list, options, results
- `JobEntity.kt`, `JobDao.kt`, one migration (version 8 to 9): a new kind of job and its options
- `JobService.kt`: run the new job. It stays in the service the app has, of the type `dataSync`. The type
  `mediaProcessing` has the same limit of 6 hours and would have needed a service and a permission of its own
- `LibraryScreen.kt`, `LibraryScreenTablet.kt`, `AppNav.kt`, `Routes.kt`: the way in
- `AGENTS.md`: the exception, in the owner's words

## Order of work

1. A test build with only the command, tried on a Samsung lab phone: speed, size, quality, seeking.
   If the phone's encoder is not good enough, stop here and report.
   *Built on 2026-12-26:* debug builds have a second icon, "Smooth trial". **Run the trial** makes its
   own test videos on the phone (1080p for 60 seconds, then 4K), re-encodes them in several ways and
   shows the speed, size, quality, tracks and jump times. **Try my video** does it with any video.
   **Make a test video** puts a video of about 1 GB in the folder Download/Splitter test, to split and
   merge on a phone that has no videos. The results are also in `Android/data/com.splitandmerge.mkvslice/files/smooth-trial.txt`.
   *First result, 2026-12-26:* on GitHub's Android 11 emulator, FFmpeg hung when it encoded straight
   into an MKV file with Android's encoder. In two steps it worked: the picture alone into a transport
   stream, then together with the copied tracks. A 10-second test video kept every picture, sound and
   subtitle packet, its longest gap between keyframes went from 10 seconds to 1.03 seconds, and the
   picture's likeness (SSIM) was 0.96. The trial now always works this way. An emulator's encoder runs
   on a computer, so its speed says nothing about a phone.
   *Second result, 2026-12-26:* on GitHub's Android 14 emulator, a 20-second 640x360 video was
   re-encoded in six ways and five of them worked. In those five, the longest gap between keyframes went
   from 20 seconds to 1.04 seconds, every packet of the copied tracks was kept, and the likeness was
   0.96 to 0.97. A jump took 76 to 120 ms instead of 415 ms (the middle one of ten). The sixth way, which
   also reads the video with the phone's decoder, could not start on the emulator. That one is for the
   real phone to answer. ([Run](https://github.com/worlon-code/splitandmerge/actions/runs/51878412118))
   *Third result, 2026-12-26:* on a Samsung Galaxy S25+ (Android 15) in Samsung's test lab:

   | Video | Longest gap | Jump (the middle one of ten) |
   |---|---|---|
   | 1080p, 30 a second | 20.02 to 1.02 s | 595 to about 30 ms |
   | 4K, 24 a second | 20.04 to 20.04 s | 1410 to 1074 ms |

   The 4K video's header said 30000 pictures a second. The app asked for a keyframe after so many
   pictures, while FFmpeg told the encoder 24, so the keyframes stayed far apart
   ([#107](https://github.com/worlon-code/splitandmerge/issues/107)). The command now counts with the rate that
   FFmpeg tells the encoder, and tells it none when that one can't be true. Device tests do both on an
   emulator. A phone still has to show it in 4K.
   *Fourth result, 2026-12-26:* on a Galaxy S21 FE (Android 16, Samsung's Exynos encoders):

   | Video | Longest gap | Jump (the middle one of ten) | Speed |
   |---|---|---|---|
   | 1080p, 30 a second | 20.02 to 1.02 s | 1646 to between 105 and 126 ms | 1.5 to 1.7 times real time |
   | 4K, 24 a second | 20.02 to 1.04 s | 1599 to 216 ms | 0.57 times real time |

   Every sound and subtitle packet was kept, and the phone stayed at heat level 0 or 1 of 6. A 2-hour
   film would take a little over an hour in 1080p and about 3.5 hours in 4K, so the section has to go
   on in the background and show the time that is left. The phone's own decoder worked here, but was
   not faster. This phone wrote the right frame rate into its 4K test video, so the wrong one of #107
   still has to be tried on a phone: with a 4K video whose header says 30000, in **Try my video**.
2. The job, one video. 3. The batch. 4. The checks for unsupported videos. 5. Docs and help text.

## Tests added/updated

Unit tests for the keyframe check, the command, the encoder choice and the batch. A device test that
encodes a short sample and compares tracks, length and keyframes. A migration test.

## Migration notes

Adds columns only. Existing jobs stay.

## Rollback plan

The feature is its own packages and one button. Reverting its commits removes it.

## Later, and not part of this

Wider support for other formats across the app (T-139). A video with too few keyframes to split (K-004)
can be made smooth here first and then split, but Split itself never re-encodes.

## Sources

- FFmpeg's encoder code: https://ffmpeg.org/doxygen/8.0/mediacodecenc_8c_source.html
- Media3 Transformer formats: https://developer.android.com/media/media3/transformer/supported-formats
- Android 15 background limits: https://developer.android.com/about/versions/15/changes/foreground-service-types
