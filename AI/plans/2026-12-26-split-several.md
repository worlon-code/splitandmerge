# Split several videos in a queue

Status: APPROVED by the owner on 2026-12-26 ("Picking one by one till I comes back"). Done, not released.

## Problem

The app has a queue, but only one video can be picked at a time, and each one needs three screens.
[Issue #47](https://github.com/worlon-code/splitandmerge/issues/47)

## Proposed change

1. The picker for Split takes several videos. One video goes on as before.
2. Two or more open a new screen, Split Several Videos: mode, number of parts, size limit and output
   folder once for all of them, then the list. Each video has its own name and can be taken off the list.
3. A file that can't be read is marked and skipped.
4. Start adds one normal split job for each video, in the order of the list. The library shows the queue,
   where each job can be opened, cancelled and resumed on its own. One that fails doesn't stop the rest.
5. When the folder is too small for all of them, the app says so and asks. Each job also checks the space
   for its own video before it starts, as before.

Every track is kept, and there is no byte-exact choice here. Both are set per video in the normal split.

## Files touched (paths + intent)

- `ui/splitmany/SplitManyViewModel.kt`, `SplitManyScreen.kt` (new).
- `domain/splitter/PartEstimate.kt` (new): the number of parts, taken out of `SplitConfigViewModel`.
- `ui/library/LibraryShared.kt`, the library screens, `ui/nav/*`: picker and route.

## Tests added/updated

- `SplitManyViewModelTest`, `PartEstimateTest`.
- A step in the walk through the app that picks two videos and checks the parts of both.

## Migration notes

None. The jobs are normal split jobs.

## Rollback plan

Revert the commit.
