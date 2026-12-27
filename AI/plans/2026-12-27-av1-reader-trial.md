# Choose the AV1 reader by a short trial on each phone

Status: approved and built on `feature/av1-reader-trial`. Checked on a Galaxy S21 FE on 27 Dec 2026. Not merged.

## Problem

In Smooth seeking, the app reads an AV1 video with the phone's chip wherever the phone has an AV1 decoder. On a
Galaxy S21 FE that is the slower choice. Another phone's chip may be faster, and no list of phones can be kept.

| 30 min 1080p AV1 to HEVC, Galaxy S21 FE, both started at heat level 0 | Time | Heat at the end |
|---|---|---|
| dav1d | 9 min 37 s | 2 |
| chip (`av1_mediacodec`) | 14 min 50 s | 1 |

Reading speed alone does not tell: the chip read faster than dav1d (15.0 s against 22.9 s for 1 minute of video),
and was slower once it had to encode too.

## Proposed change

The trial runs only for an AV1 video, and only where the phone has a chip decoder for its size. All other phones
use dav1d as now.

1. Take 10 seconds from the middle of the video. Encode them to a temporary file in the app's cache with the same
   encoder and settings as the job: once with dav1d, once with the chip. Time both.
2. Use the chip only if it is at least 10% faster. Otherwise, or if the chip fails or stops answering, use dav1d.
3. Remember the choice for this width, height, frame rate, pixel format and app version. A later video of the same
   kind starts without a trial. An app update tries again, because a new FFmpeg can change the answer.
4. A video shorter than 2 minutes gets no trial and uses dav1d.
5. If the chip was chosen and then fails in the job, the job starts again with dav1d.

While the trial runs, the job says "Checking the fastest way on this phone". Cancel works during it.

The work goes on its own branch from `main`, so that it can be released without the new Home screen.

## Files touched

| Path | Intent |
|---|---|
| `domain/smooth/Av1Decoder.kt` | Says whether a chip decoder is there, and picks from the two times |
| `domain/smooth/DecoderTrial.kt` | New: runs the two 10-second encodes |
| `domain/smooth/SmoothCommand.kt` | Can encode a part of the video (start and length) |
| `domain/smooth/SmoothEncoder.kt` | Runs the trial, and falls back to dav1d |
| `data/settings/SettingsRepository.kt` | Remembers the choice |
| The job phase hint and its screen text | The line shown during the trial |
| Unit tests | The 10% rule, the fallbacks, the remembered choice, the command for a part |
| `AI/ENGINE.md`, `AI/KNOWN_ISSUES.md`, `AI/CHANGELOG.md` | The new behaviour |

## Tests

The new unit tests, lint, all unit tests, `SmoothEncoderTest` on the emulator, and on the S21 FE a real job: it
should choose dav1d, and a second job should start without a trial.

## What this costs and cannot do

- About 10 seconds before the first job of a kind (estimated from the 1-minute times, not measured).
- A 10-second trial does not see heat. On the S21 FE the short and long tests picked the same winner, with a 13%
  gap and a 54% gap.
- A phone whose chip wins has not been found, so that side is covered by unit tests only.

## Migration notes

One new stored setting. It is empty at first.

## Rollback plan

Revert the commit. The stored setting is then not read.

## Open questions

None.
