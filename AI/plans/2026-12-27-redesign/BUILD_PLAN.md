# Video Splitter redesign: build plan

27 Dec 2026. **Approved by the owner on 27 Dec 2026**, with all five suggestions below. One addition: the progress display while a job runs has its own design in each look.

## Problem

The redesign (layout A, look B as a second choice) is drawn but not built, apart from a first version of Home and Jobs. The drawings leave out some things the app does today, and version 0.0.18 is newer than both the drawings and the Home branch.

## What I checked

- All screen code of 0.0.18 (`fd46e1d`), read, not run.
- The text of all 85 drawings, and the pictures of about 30 of them.
- `FEATURE_CHECKLIST.md`: 206 features. **73 small things were missing.** They are in the checklist now, so the list has 279, and 280 with the new progress wish.
- `feature/home-and-jobs` joins 0.0.18 without conflicts (tried on a copy; the joined version is not built or tested yet). On its own, older base its last run had 109, 13 and 87 checks passed and none failed.

## What is left, screen by screen

| # | Screens | State | Left to do |
|---|---|---|---|
| 1 | Home, Jobs, job details | First version on its own branch | Join with 0.0.18, size and kind on rows, plain words instead of "Type: SPLIT", filters, Clear finished, Details card in the right pane |
| 2 | Video details, Split, exact copy, tracks, review, Split several | Drawn | All |
| 3 | Progress, notification, results | Drawn | All, plus the Details card |
| 4 | Merge list, merge name and folder | Drawn | All |
| 5 | Smooth seeking | Drawn | All; first tablet layout |
| 6 | Default tracks | Drawn | All |
| 7 | Rename | Drawn | All |
| 8 | Settings, updates, cleanup rules, logs, licences, Help | Drawn | All |
| 9 | Second look | 4 screens drawn in light, all in dark | Picker and colours for every screen, light and dark |
| 10 | First start and folder messages | Drawn | New look only |

## Where each feature lands

| Today | In the new design |
|---|---|
| Four floating buttons, icon row (tablet) | Five tiles on Home: Split, Merge, Smooth seeking, Default tracks, Rename |
| Gear / side bar | Bottom bar on phone, side bar on tablet: Home, Jobs, Settings |
| Recent Jobs list | Home shows what runs now and the last 5; Jobs has all |
| Job sheet: Resume, Start over, Retry, details, delete | Same sheet on phone. On tablet the right pane has all of it, no sheet on top |
| File details page | Kept, opened from the file card on Split (choice 2) |
| Parts / Size Cap / Both | "By number" or "By size", and "Also keep each part under". **That switch starts on with the size from Settings**, which is today's "Both" |
| Slider 2 to 50 | Minus and plus, or tap the number to type. Still 2 to 50 |
| Transport (byte-exact) | "Exact byte copy", same warning, any number of parts up to 65,535, MB or GB, same error texts |
| Track list inside the form | Sheet on phone, side pane on tablet; at least one track must stay |
| Confirm page | Short review sheet with every value it has today (choice 1) |
| Split several | Videos first, then shared settings **with the same "Also keep each part under" switch**; name, remove, "can't be read" stay |
| Progress | Same facts: step, percent, speed, time left, "2nd in line" for waiting jobs, list of parts, Details card, "Checking the fastest way on this phone" |
| Split result | Real file names, size, Share per part, Merge back, folder and time taken, Open folder |
| Merge result | Also keeps container, chapters, attachments and time taken |
| Smooth seeking result | Longest jump, Play, Share, length, container, tracks, Details card |
| Merge list | Drag to move, **plus Move up and Move down** in each row's menu; delete; warnings for wrong or missing exact parts word for word |
| Smooth seeking page | Tick **and remove** per video, reason when left out, three warnings before the start; long text (with the AV1 note) under "Learn more" |
| Default tracks | **"Keep current"** for audio and subtitles, None, forced, Select all **and Select none**, "Use for similar files" with its hint, all six result counts and the reasons |
| Rename | Tile on Home. Rules for this batch only, own rule, Select none, add a number, edit a name, step view on tablet, all counts and reasons |
| Settings | All 11 settings. "Safe Mode Copying" becomes "Copy parts first when merging" (the drawing's "Keep extra file information" describes it wrongly) |
| Cleanup rules | Patterns stay visible when you edit; try a name, steps now on phone too; back up, restore, reset, add, edit, delete |
| Logs | Line numbers, share, load all, clear all; short times in the view, full times in the shared file |
| Licences | Publisher stays (missing in the drawing) |
| Help | Pictures stay, taken again from the new screens, and Smooth seeking gets one (the drawing drops them) |

## What changes for you

- The slider becomes minus, plus and typing. The two split names above change.
- Status words become plain: "Name taken" instead of "COLLISION", "Stop" instead of "Abort", "Put it back" instead of "Rollback", "Delete from list" instead of "Delete row".
- Merge suggests a name without "part001".
- Dark cards get a thin outline, because they are hard to see on black in both looks. Black stays black.
- In Settings the two looks are called "Classic" (layout and look A, the default) and "Blocks" (look B). They were "Teal" and "Amber" until the colour became a choice of its own. The drawing's "Timeline look" would promise a layout that is not built. Light or dark stays a separate choice.

Nothing is removed.

## Left out, because the app can't know it yet

Time a split will take, length of each made part, percent of each single part, "was 30 s" and the before and after picture on the Smooth seeking result. Each needs work in the engine, so they can be separate ideas later.

## Choices, all approved as suggested

1. **Check before a split starts:** keep a short review sheet. *My suggestion: keep.* Without it, Start begins at once.
2. **After picking a video:** go straight to Split, with the details one tap away on the file card. *My suggestion: yes.* Today the details page always comes first.
3. **New extras now:** Jobs filters, Clear finished (removes rows, never files), Open folder. *My suggestion: these three.*
4. **Extras later:** undo a rename, retry failed renames, rules without patterns, Resume on the failed progress screen. *My suggestion: later.*
5. **Unused code:** delete the old welcome screen and three sheets that nothing opens. *My suggestion: delete.* You would see no difference.

The first start stays as it is: a folder is required, there is no "Not now". The tablet gets two panes held upright and sideways, and I test both, so that needs no answer.

## Order of work

One commit or more per step on `redesign/build`, pushed after each step.

1. Make `redesign/build` from `design/redesign-a-and-b`, join `feature/home-and-jobs`. Add the 73 rows. Fill "Before" from the 0.0.18 test run; anything no test covers is marked "read in code, not run".
2. Colours, text sizes, shapes and shared parts for both looks. Finish Home, Jobs and job details.
3. Split screens.
4. Progress, notification and results.
5. Merge, then Smooth seeking.
6. Default tracks, then Rename.
7. Settings with the look picker, updates, rules, logs, licences, Help.
8. Every screen in the second look, light and dark, phone and tablet. Full test run, "After" column filled for all 279 rows.

You get screenshots after steps 2 to 8.

## Files touched

- `theme/`, `ui/components/`: colours, shapes, shared parts.
- `ui/` screens listed above. `ui/nav/`: Jobs, tiles, links.
- `data/` settings: one new value for the look.
- Jobs database code: one new "delete finished rows" command.
- `ui/onboarding/`, `ui/dialogs/`: deleted if you agree.
- `AI/`: checklist, `DESIGNS.md`, the older plans (they still say "on hold"), `SCREENS.md`, `CHANGELOG.md`.
- `scripts/ci/app_walkthrough.py` and the tests.

The engine for splitting, merging and Smooth seeking is not touched. Only Smooth seeking re-encodes.

## Tests added or updated

- Android Tests on GitHub: only the steps of the changed screen while building, everything after steps 2, 5 and 8.
- The walkthrough finds buttons by their words, so it changes with each screen. A check that fails is never taken out to pass.
- New: look and dark switch, the "keep under" default for one and several videos, Clear finished keeps files, dark and second-look screenshots on phone and tablet, tablet upright and sideways.
- Not covered by emulators: real speed, heat, background limits by Samsung or Xiaomi, video chips. Those need your phone or tablet at the end.

## Migration notes

No database change. The look is a new setting that starts as "Classic". Jobs, rules, folder and settings are kept.

## Rollback plan

Main is not touched. Each step can be undone by itself on the branch. No pull request, merge or release unless you ask.

## Open questions

None.
