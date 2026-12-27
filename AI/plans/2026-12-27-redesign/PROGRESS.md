# Redesign progress

Branch `redesign/build`. Plan: `BUILD_PLAN.md`. Every feature: `AI/FEATURE_CHECKLIST.md` (280 rows).
This file is updated after every step. "Tested" means a test ran and passed, with its run number.

## Steps

| # | Step | State | Tested |
|---|---|---|---|
| 1 | New Home and Jobs joined with 0.0.18, checklist filled for "before" | Done | 52118458492 |
| 2 | Colours and shared parts for both looks; Home, Jobs, job details | Done | 52138742681 |
| 3 | Split: setup, tracks, exact copy, review, several videos, video details | Done | 52138742681 |
| 4 | Progress (own design in each look), notification, results | Done | 52138742681, 52141953659 |
| 5 | Merge, then Smooth seeking | Done | 52141953659, 52144188805 |
| 6 | Default tracks, then Rename | Done | 52141953659, 52144188805 |
| 7 | Settings, updates, rules, logs, licences, Help | Done | 52144188805 |
| 8 | Second design everywhere, light and dark, phone and tablet | Done | 52144188805 |
| 9 | Colour as a choice of its own in both designs: eight ready ones and your own | @@C | @@CR |
| 10 | A short tour on the first start | @@C | @@CR |
| 11 | Guides and walkthrough for both designs | @@W | @@WR |
| 12 | Everything tested again, "after" filled in the checklist | @@W | @@WR |

## Decisions

- 2026-12-27, owner: layout from design A, design B as a second look to choose in Settings, no feature lost.
- 2026-12-27, owner: plan approved with all five suggestions (short review sheet, straight to Split, three extras now,
  four extras later, unused screens deleted).
- 2026-12-27, owner: the progress display has its own design in each look. Teal has a ring, Amber has a row of numbered
  part blocks that fill up.

- 2026-12-27, owner: light and dark in both designs, and colours to choose in both, blue above all. Colour is now separate from
  the design. The designs were called Teal and Amber until then; they are now **Classic** and **Blocks**.
- 2026-12-27, owner: update the walkthrough for both designs. That is the Help guides and `app_walkthrough.py`.
- 2026-12-27, owner: a short tour on the first start, if it helps. It has three pages and Skip, and only new installations see it.
- 2026-12-27, owner: test pictures may be saved on the branch `test-pictures`. They show made-up names only.

## Test runs

| Run | What | Result |
|---|---|---|
| 52118458492 | Version 0.0.18, everything (the "before" column) | 555 unit, 88 device and 13 Android 15 checks passed. Walkthrough 108 passed, 1 failed (Android's notification question covered the first page of a tablet) |
| 52138742681 | Steps 2 to 4 on an emulator, with pictures | 121 passed, 0 failed |
| 52141953659 | Steps 2 to 6, unit tests | 599 passed, 0 failed |
| 52144188805 | Steps 2 to 8 on an emulator, with pictures | 168 passed, 1 failed (a mistake in the test itself, fixed) |
| 52146078009 | First run of the test that presses every button | 61 passed, 2 failed, both mistakes in the test; the run then stopped |
| 52147415576 | Colour choice and tour, unit tests | 614 passed, 0 failed |

## Bugs found on the way

- The progress page read two values before they existed, so opening it would have crashed. New code of this branch, fixed.
- 0.0.18: adding a cleanup rule with a pattern that is not valid closed the form and lost the text. The form now stays open
  and says what is wrong.
- 0.0.18: the steps shown on the tablet's cleanup page looked at capitals, the real rules don't. Both are the same now.

## Not tested on a real device

Everything on this branch. Emulators can't show real speed, heat, battery limits of phone makers or video chips.
