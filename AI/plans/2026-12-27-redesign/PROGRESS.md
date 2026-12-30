# Redesign progress

Branch `redesign/build`. Plan: `BUILD_PLAN.md`. Every feature: `AI/FEATURE_CHECKLIST.md` (292 rows).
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
| 9 | Colour as a choice of its own in both designs: eight ready ones and your own | Done | 52150165554 |
| 10 | A short tour on the first start | Done | 52150165554 |
| 11 | Guides and walkthrough for both designs | Done | 52150165554 |
| 12 | Select several jobs, then cancel or delete them together | Done | 52164426445, 52165019520, 52164445720 |
| 13 | Everything tested again, "after" filled in the checklist | Done | 52150165554 and the runs after it |
| 14 | The percent in the notification, for every kind of job | Done | 52171031137, 52171967424 |
| 15 | A test for each of the 28 small features that had none | Done | 52172529391, 52177689012, 52180710974, 52171967424 |
| 16 | A full test on a real phone (`scripts/ci/phone_test.py`, workflow `only=phone`) | Written, not run on a phone yet | Emulators only: 91 of 93 checks passed on Android 14 and on 16; the two others are cleared up, see the runs below |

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
- 2026-12-28, owner: select several jobs, then cancel or delete them together, in both designs. My choices: it asks once
  first, a delete only takes jobs off the list, and a job that runs or waits has to be cancelled before it can be deleted.
- 2026-12-28, owner: the notification shows the percent of a job. It stands in the title, as in "Splitting · 42%".
- 2026-12-28, owner: tests for the 28 small features, and a full test on their own phone. The test app has an id of its own, so
  the released app stays as it is.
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
| 52147434239 | Colour choice and tour on an emulator, with pictures | 209 passed, 2 failed: a red or orange card looked like an error (fixed), and a mistake in a test |
| 52150165554 | Everything, commit 47de53f | 614 unit and 211 device tests passed, release build passed, Android 15 walkthrough 20 passed, 0 failed. Android 14 walkthrough 141 passed, 3 failed: Open folder, Start on a tablet (both real, see below) and a wrong word in the script |
| 52158013362 | Those three parts again, commit 9f7badd | 34 passed, 2 failed. The Blocks part passed; the log now says why a tap did nothing |
| 52160767651 | Splitting and tablet problems, commit c6b5f57 | 14 passed, 1 failed. Open folder passed; the taskbar was over the Start button |
| 52162212338 | Device tests, commit 5d1dcb9 | 211 passed, 0 failed |
| 52162230336 | Failed jobs, renaming and tablet problems, commit 5d1dcb9 | 17 passed, 1 failed. Start on a tablet passed; the one that failed was a mistake in the script |
| 52164406162 | Selecting several jobs, unit tests, commit 63d7135 | 617 passed, 1 failed, a mistake in the new test |
| 52165019520 | Unit tests again, commit b22ea72 | 618 passed, 0 failed |
| 52164426445 | Device tests, commit 63d7135 | 215 passed, 0 failed |
| 52164445720 | Jobs, cancelling, several jobs at once, Blocks and tablet problems, commit 63d7135 | 60 passed, 0 failed; Android 15 20 passed, 0 failed |
| 52168624132 | Restart after the app is killed, and Android's time limit, commit a850d17 | 11 passed, 0 failed; Android 15 20 passed, 0 failed |
| 52171031137 | The percent in the notification, unit tests, commit 2c3a8f4 | 620 passed, 0 failed |
| 52172529391 | Tests for the small features, unit tests, commit aa3e455 | 628 passed, 0 failed |
| 52177689012 | Device tests, commit a5b495c | 221 passed, 0 failed |
| 52180710974 | Tablet problems, with the width of a sheet, commit b24b683 | 14 passed, 0 failed |
| 52171967424 | First run of the phone test on Android 14 and 16, commit 2c3a8f4 | Stopped after 70 minutes, with most steps done. 4 checks failed on Android 14 and 5 on Android 16. The test left parts of one step in the way of the next, and `adb pull` lost files on Android 16; both are fixed in the test. One was the emulator's encoder, which stopped answering, so its job failed before it was cancelled |
| 52180709018 | Second run of the phone test, seven steps on Android 14 and 16, commit b24b683 | 91 passed, 2 failed on each. One was the bug K-084; the other was the test itself, which leaves out names on the phone that it does not know, and it did not know its own "My Show" files |
| 52185717625 | Unit tests after fixing K-084 and K-085, commit 666f002 | 628 passed, 0 failed |
| 52185738024 | Device tests, with a new one for K-084, commit 666f002 | 222 passed, 0 failed |
| 52185750216 | Phone test on Android 14 and 16, a split and several jobs, commit 666f002 | 23 passed, 1 failed on each: Open folder, the test's own mistake named above |
| 52187973244 | Phone test on Android 14 and 16, a split, commit b8e9d69 | Android 16: 14 passed, 0 failed, Open folder too. Android 14: 0 passed, 4 failed at the very start, with nothing on the screen and the emulator's own warnings; most likely the emulator, as the same app passed there one run earlier |
| Xiaomi Pad 6, Android 14, Dec 30 | The phone test on a real tablet, all steps, commit b8e9d69 | 173 passed, 10 failed, 1 not seen. See below |
| 52759701763 | The five steps that failed there, commit ca27c11, on Android 14 and 16 and on Android 14 with the screen of a Pad 6 | 55 passed, 0 failed on each of the three |
| Xiaomi Pad 6, Android 14, Dec 30, second run | The same five steps on the real tablet, commit ca27c11 | 50 passed, 0 failed, 3 not seen (the notification in Xiaomi's list) |
| 52772651332 | The notification step after the test's fix, commit 671afd1, on Android 14 and 16 and at the size of a Pad 6 | 15 passed, 0 failed on each of the three |
| Xiaomi Pad 6, Android 14, Dec 30, third run | The notification step on the real tablet, commit 671afd1 | 15 passed, 0 failed, 0 not seen |

The walkthrough of `main` in run 52150165554 fails from its first check. The script now begins with the tour, which 0.0.18
does not have. That says nothing about 0.0.18.

## Bugs found on the way

- Open folder on the result pages did nothing but show a message: Android refuses the request when a permission is passed
  on with it. New code of this branch, fixed.
- On a tablet, the taskbar was over the bottom buttons of every sheet, so Start in the last look before a split could not be
  tapped. New code of this branch for Split, older for the other sheets. The sheets now keep their buttons above it.
- With red or orange as the chosen colour, cards and "Done" had nearly the colour of an error. They are nearly grey now.
- The progress page read two values before they existed, so opening it would have crashed. New code of this branch, fixed.
- 0.0.18: adding a cleanup rule with a pattern that is not valid closed the form and lost the text. The form now stays open
  and says what is wrong.
- 0.0.18: the steps shown on the tablet's cleanup page looked at capitals, the real rules don't. Both are the same now.
- 0.0.18: picking another video while a job ran made its progress stand still, and Smooth seeking then ended a healthy job
  after two minutes with "The phone's encoder stopped answering" (K-084). The phone test found it.
- 0.0.18: a failed job showed the time of its last progress as the time when it failed (K-085).

## The first run on a real device: Xiaomi Pad 6

173 checks passed, 10 failed and 1 was not seen. No fault of the app is proven. The app's code didn't change after it.

- Five were the test's mistake with tablets. There a tap on a job shows it beside the list, with "Open progress" for its page.
  The test stayed on the list, looked for "Cancel job" there, and took the word "Failed" of an older job for this one's.
  Two of the five are steps that ended early, so their last checks never ran on the tablet.
- One was the test's expectation: Xiaomi opens its own battery page for the app in place of Android's question.
- Three hang together: the test didn't find the notification in the list that Xiaomi shows, so it never tapped Cancel, and the
  job went on. Android itself had the notification, with the right percent and its Cancel button. Why it wasn't found there is
  not known. On emulators, also with the screen of this tablet, it is found and Cancel works.
- One is Open folder: something with the button "Cancel" was in front of the folder, most likely Xiaomi's question which files
  app to use. The test now says what it is, and chooses Android's own files app.

The second run on the tablet settled Open folder: Xiaomi asks which files app to use, and with Android's own the folder opens.
Everything else in those five steps passed too, except the three notification checks, which again couldn't be done. That run
showed texts of the test app in Xiaomi's list, so the notification is most likely there. Android's own list marks such texts as
the system's; the test left out every text marked as the app's own. That is changed in 671afd1, and
the third run confirmed it: the texts carry the app's own name there, a tap opens the app, and Cancel stops the job and leaves
no half video. So every check that failed on the tablet has passed since, and none was a fault of the app. Not seen there: the
percent of "Setting default tracks", because that job was over too soon.

## The first run on a Samsung phone: Galaxy S21 FE, Android 16

175 checks passed, 9 failed and 1 was not seen. No fault of the app is proven. Only the report was read, not the whole log.

Four look like the test's mistake:

- "Light: the icons of the status bar fit" (twice) and "keep screen on: while a job runs". All three ask Android whether the
  app's window has a certain mark. On this phone the answer was never yes, and the checks that expect a no passed. Samsung
  most likely writes the marks as a number (not seen in its output yet). The test now looks at the icons themselves in a
  picture of the screen, and reads the number too.
- "notification: it goes away with the job" read the notification of another app: its words and buttons aren't in this app.
  The test now asks Android for the list of what is shown.

Five are open, and three of them have one cause:

- "Start tapped twice": the test touched the screen twice at the same moment, which no finger does. Most likely the phone
  dropped both, because the last look was still open 90 seconds later. The check of the result's way back and the early end of
  that step follow from it. The test now taps one after the other.
- "merge result: its way back leads to Home": one touch on the cross changed nothing. It works on three emulators and on the
  tablet. The test now says what was over the cross, and touches it once more.
- "smooth_seeking": the step ended early because the screen couldn't be read at "Start 1 video". The same page worked in four
  other steps on this phone. The test now says what was in front.

The phone also needed two changes in how the test finds its folders among many others. They are in the script now.

The changed test ran on three emulators (Android 14, 16 and the size of a tablet). Run 52811285730, six steps: 62, 62 and 59
passed; the 3 that failed were the new look at the icons on the tablet's size, which looked too high. Run 52815654037, after
that was changed: 12 passed and 0 failed on each. On the phone itself the changed test has not run yet.

## Not tested on a real device

Emulators can't show real speed, heat, battery limits of phone makers or video chips.
