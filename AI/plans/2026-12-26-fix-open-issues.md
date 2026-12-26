# Fix the open issues from the 2026-12-26 app check

Status: APPROVED (2026-12-26, all four groups, including converting built-in MP4 subtitle text). DONE on
branch `fix/app-check-verified`, not released.

## Problem

The full check on 2026-12-26 found issues that touch more than one file, so AGENTS.md asks for the
owner's approval first. The numbers (O1 to O30) are those in `AI/APP_CHECK_2026-12-26.md`.

## Proposed change

Four groups, each its own set of commits, so that you can approve all or only some.

- **A. Results you can trust.** Keep chapters and fonts in a merge (O1). Split MP4 files with built-in
  subtitles (O2). Correct lengths when a subtitle crosses a cut (O3). Save a job and its files in one
  step (O8). Byte-exact merge keeps your name and the right file type (O6). Free space check, clean-up,
  and never replace a part that is already there (O10, O12). Show Failed when every file failed (O14).
- **B. Buttons and screens.** Play, Share and "Merge these parts back" work (O5). Tablet library, titles and
  messages match the phone (O7, O20). Say when a scan stops early (O18). Parts sort by number, with no duplicates (O11). Folder names in
  place of raw addresses (O15). Small sizes, scrolling, typing sizes, one app name, a clear Reset, plain words when a file can't be read (O21 to O26, O30).
- **C. Long jobs.** Handle Android 15's 6 hour limit (O4). Cancel while keyframes are read (O16). Retry
  reuses the job (O17). Cancelled renames stay cancelled (O13).
- **D. Tests and housekeeping.** A test-only build for the x86_64 emulator, so that splits and merges run
  on GitHub for every change. The release build stays arm64 only. Real checks in the tests that always
  skip (O28), corrected docs (O29), and no file addresses in logs (O27).

Left out, because they need your decision: O9 (default tracks on files this app made) and O19 (a
project setting that only you can change).

## Files touched (paths + intent)

- A: `Merger.kt`, `MergeListWriter.kt`, `Splitter.kt`, `TransportMerger.kt`, `JobDao.kt`, `JobService.kt`,
  `DefaultTracksViewModel.kt`, `MergeConfigViewModel.kt`, `LibraryViewModel.kt`
- B: `MergeResultScreen.kt` and its view model, `SplitResultScreen.kt`, `AppNav.kt`,
  `LibraryScreenTablet.kt`, `SplitConfigScreen*.kt`, `RenameVideosScreenTablet.kt`,
  `MergeOrderViewModel.kt`, `SettingsScreen.kt`, `VideoScanner.kt`, `CleanupPatternsViewModel.kt`, one new helper for folder names
- C: `JobService.kt`, `ProcessFfprobeEngine.kt`, `LibraryViewModel.kt`, `RenameVideosViewModel.kt`
- D: `app/build.gradle.kts` (test build only), `app/src/androidTest/`, `AI/KNOWN_ISSUES.md`, `tasks.md`

## Tests added/updated

A unit test for each fix. Group D adds a split and merge round trip that runs on the emulator, with
every track, chapter and length compared.

## Migration notes

Group B saves each part's address with the job, which needs one new column in the database
(version 6 to 7) and a migration test. Existing jobs stay.

## Rollback plan

Each group can be reverted by itself. The database change only adds a column.

## Questions, answered by the owner on 2026-12-26

1. All four groups, or only some? All four ("Fix them all").
2. MP4 subtitles (O2) need their text converted to a type that MKV holds. Yes. Video and audio stay copied.
