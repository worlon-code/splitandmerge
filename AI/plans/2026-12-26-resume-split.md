# Resume an interrupted split

Status: APPROVED by the owner on 2026-12-26 ("Picking one by one till I comes back"). Done, not released.

## Problem

A split that was cancelled, failed or stopped by the phone starts again at part 1 (T-101, K-001), in a
second folder. With a large video that can throw away hours of work.
[Issue #45](https://github.com/worlon-code/splitandmerge/issues/45)

## Proposed change

1. A split saves the address of its parts folder on the job. The column is there already
   (`jobs.outputUri`), so the database layout doesn't change.
2. Tapping a stopped split shows "3 of 5 parts are finished" with **Resume** and **Start over**. Start
   over is what Retry did.
3. Resume works out the cuts again. It keeps a part only if it is marked as finished, starts and ends at
   the planned times, and its file is still there with the saved size. The rest is made again, in the
   same folder.
4. If one finished part doesn't fit the new cuts, the video has changed. Nothing is kept, and the split
   starts in a new folder, so parts of two plans never mix.
5. The broken file of a part that was being written when the phone switched off is removed first.
6. The free space check counts only what is still to be made.

Nothing restarts by itself: it takes a tap. Byte-exact splits delete their parts when they fail and
need a checksum over the whole file, so they start over as before. So do merges and jobs from older
versions, which have no saved folder.

## Files touched (paths + intent)

- `domain/splitter/FinishedParts.kt` (new): which parts to keep. No Android code, so it is easy to test.
- `domain/splitter/Splitter.kt`: uses the folder and parts of the earlier run.
- `data/db/JobDao.kt`, `data/db/entity/JobEntity.kt`: put a job back in the queue with its parts.
- `ui/library/*`, `ui/components/JobDetailSheet.kt`: the button and the number of finished parts.

## Tests added/updated

- `FinishedPartsTest`: finished, unfinished, missing and changed parts, and a replaced video.
- `LibraryViewModelTest`, `JobEntityTest`, `FinishedPartsTextTest`.
- On the emulator: `JobDaoTest`, `LibraryScreenTest` (the button), and a real split in
  `SplitMergeRoundTripTest` whose last part breaks off. Only that part is made again.
- On the emulator: the app was killed in the middle of a split. Resume made only the missing parts.
- Still to do on a real phone: the same with a large split, and switching the phone off.

## Migration notes

None. Jobs from older versions show Retry only.

## Rollback plan

Revert the commit. Saved folder addresses are then ignored.
