# Show how a Smooth seeking job is done, and log it in detail

Status: approved and built on `feature/av1-reader-trial`.

## Problem

A Smooth seeking job does not say which reader and encoder it uses, or why. The log has FFmpeg's arguments and
output and one line about the trial, but no summary of a job.

## Proposed change

### On the screen

A small "Details" card for Smooth seeking jobs, on the progress screen while the job runs, and in the job's
details afterwards:

| Row | Example |
|---|---|
| Video | AV1, 1920x1080, 30 fps |
| Read with | dav1d (software) |
| Why | Faster in a trial: 2.7 s, chip 3.6 s |
| Written with | HEVC, the phone's encoder, 4.2 Mbit/s |
| Time taken | 3 min 55 s (after the job) |

"Why" is one of: faster in a trial, remembered from an earlier trial, short video, no AV1 chip, the chip failed.
For a video that is not AV1, "Read with" says "FFmpeg's own choice" and there is no "Why".

### In the log

The log that the app already keeps and can share gets these lines for each job:

- the video's format, size, frame rate, length and size on disk
- the AV1 chip decoder's name, or that there is none
- the trial's two times and the choice, or why there was no trial
- the encoder, bit rate and reader of each attempt, and why an attempt failed
- at the end: the time taken, the speed against real time, the result's size, and the heat level at the start
  and end (Android 10 and later)

No file paths are added.

## Files touched

| Path | Intent |
|---|---|
| `domain/smooth/DecoderTrial.kt` | Returns the reason and times with the choice |
| `domain/smooth/SmoothEncoder.kt` | Builds the details, writes the log lines |
| `data/db/entity/JobEntity.kt`, the database, a migration to version 10 | One new column, `jobDetails`, so that they stay after the job |
| `ui/progress/JobProgressViewModel.kt`, `JobProgressScreen.kt` | The card while the job runs |
| `ui/components/JobDetailSheet.kt` | The same card afterwards. The new Home branch has its own detail pane, which gets the card when the two are joined |
| Unit and migration tests, `AI/` docs | |

## Tests

Unit tests for each "Why" and for the text of the card, a migration test from version 9, lint, all unit tests,
`SmoothEncoderTest`, and a look at both places on the S21 FE.

## Migration notes

Database version 9 to 10 adds one empty column. Older jobs show no card.

## Rollback plan

Revert the commit before a release. After a release, the column has to stay.

## Open questions

None.
