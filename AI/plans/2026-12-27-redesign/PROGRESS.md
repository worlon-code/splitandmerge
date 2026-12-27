# Redesign progress

Branch `redesign/build`. Plan: `BUILD_PLAN.md`. Every feature: `AI/FEATURE_CHECKLIST.md` (280 rows).
This file is updated after every step. "Tested" means a test ran and passed, with its run number.

## Steps

| # | Step | State | Tested |
|---|---|---|---|
| 1 | New Home and Jobs joined with 0.0.18, checklist filled for "before" | Done | See the first run below |
| 2 | Colours and shared parts for both looks; Home, Jobs, job details | Built | Yes, 52138742681 |
| 3 | Split: setup, tracks, exact copy, review, several videos, video details | Built | Yes, 52138742681 |
| 4 | Progress (own design in each look), notification, results | Built | Yes, 52138742681 and 52141953659 |
| 5 | Merge, then Smooth seeking | Built | Unit tests in 52141953659, screens in 52142670531 (running) |
| 6 | Default tracks, then Rename | Built | Unit tests in 52141953659, screens in 52142670531 (running) |
| 7 | Settings with the look picker, updates, rules, logs, licences, Help | Written | Not yet |
| 8 | Second look everywhere, light and dark, phone and tablet; full test; "after" filled | To do | |

## Decisions

- 2026-12-27, owner: layout from design A, design B as a second look to choose in Settings, no feature lost.
- 2026-12-27, owner: plan approved with all five suggestions (short review sheet, straight to Split, three extras now,
  four extras later, unused screens deleted).
- 2026-12-27, owner: the progress display has its own design in each look. Teal has a ring, Amber has a row of numbered
  part blocks that fill up.

- 2026-12-27, owner: test pictures may be saved on the branch `test-pictures`. They show made-up names only.

## Test runs

| Run | What | Result |
|---|---|---|
| 52118458492 | Version 0.0.18, everything (the "before" column) | 555 unit, 88 device and 13 Android 15 checks passed. Walkthrough 108 passed, 1 failed (Android's notification question covered the first page of a tablet) |
| 52138742681 | Steps 2 to 4 on an emulator, with pictures | 121 passed, 0 failed |
| 52141953659 | Steps 2 to 6, unit tests | 599 passed, 0 failed |

## Bugs found on the way

- The progress page read two values before they existed, so opening it would have crashed. New code of this branch, fixed.
- 0.0.18: adding a cleanup rule with a pattern that is not valid closed the form and lost the text. The form now stays open
  and says what is wrong.
- 0.0.18: the steps shown on the tablet's cleanup page looked at capitals, the real rules don't. Both are the same now.

## Not tested on a real device

Everything on this branch. Emulators can't show real speed, heat, battery limits of phone makers or video chips.
