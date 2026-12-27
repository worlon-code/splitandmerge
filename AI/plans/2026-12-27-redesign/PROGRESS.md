# Redesign progress

Branch `redesign/build`. Plan: `BUILD_PLAN.md`. Every feature: `AI/FEATURE_CHECKLIST.md` (280 rows).
This file is updated after every step. "Tested" means a test ran and passed, with its run number.

## Steps

| # | Step | State | Tested |
|---|---|---|---|
| 1 | New Home and Jobs joined with 0.0.18, checklist filled for "before" | Done | See the first run below |
| 2 | Colours and shared parts for both looks; Home, Jobs, job details | Next | |
| 3 | Split: setup, tracks, exact copy, review, several videos, video details | To do | |
| 4 | Progress (own design in each look), notification, results | To do | |
| 5 | Merge, then Smooth seeking | To do | |
| 6 | Default tracks, then Rename | To do | |
| 7 | Settings with the look picker, updates, rules, logs, licences, Help | To do | |
| 8 | Second look everywhere, light and dark, phone and tablet; full test; "after" filled | To do | |

## Decisions

- 2026-12-27, owner: layout from design A, design B as a second look to choose in Settings, no feature lost.
- 2026-12-27, owner: plan approved with all five suggestions (short review sheet, straight to Split, three extras now,
  four extras later, unused screens deleted).
- 2026-12-27, owner: the progress display has its own design in each look. Teal has a ring, Amber has a row of numbered
  part blocks that fill up.

## Test runs

| Run | What | Result |
|---|---|---|
| 52118458492 | Version 0.0.18, everything (the "before" column) | 555 unit, 88 device and 13 Android 15 checks passed. Walkthrough 108 passed, 1 failed (Android's notification question covered the first page of a tablet) |

## Bugs found on the way

None yet.

## Not tested on a real device

Everything on this branch. Emulators can't show real speed, heat, battery limits of phone makers or video chips.
