# Choose the audio and subtitle tracks of a split

Status: APPROVED by the owner on 2026-12-26 ("Picking one by one till I comes back"). Done, not released.

## Problem

A split always copies every track. Films often carry languages and subtitles that nobody needs, and they
take space in every part (T-105). [Issue #46](https://github.com/worlon-code/splitandmerge/issues/46)

## Proposed change

1. Split Configuration gets "Audio and Subtitles" with "All tracks are kept" and **Choose**. That opens a
   list with a tick for each track: its language, title and format. Everything is ticked at first.
2. The confirmation screen says "1 of 2" when something is left out.
3. The job saves the tracks to leave out. FFmpeg gets one `-map -0:N` for each, and nothing else in the
   command changes. Without a choice the command is the same as before.
4. The picture, cover, fonts and chapters are always kept. An audio file needs at least one track.
5. A subtitle format that MKV can't hold no longer stops the split if that track is left out.

A byte-exact split copies the whole file, so it has no choice. The original video is never changed. Merges
join parts as they are, so they keep every track.

## Files touched (paths + intent)

- `domain/tracks/TrackChoice.kt` (new): names of the tracks, and the choice as saved with a job.
- `domain/splitter/SplitCommand.kt`, `Splitter.kt`: leave the tracks out.
- `data/db/*`: `jobs.leftOutTracks`, database version 8.
- `ui/splitconfig/TrackPicker.kt` (new), the config screens and the confirmation screen.

## Tests added/updated

- `TrackChoiceTest`, `KeptTracksTextTest`, and new cases in `SplitCommandTest` and `SplitConfigViewModelTest`.
- On the emulator: `Migration_7_8Test`, a real split and merge without two tracks in
  `SplitMergeRoundTripTest`, and a step in the walk through the app.

## Migration notes

One column that may be empty: `ALTER TABLE jobs ADD COLUMN leftOutTracks TEXT`. Older jobs keep every track.

## Rollback plan

Revert the commit before a release. After one, an older app version can't open the newer database, so a
new release has to keep the column.
