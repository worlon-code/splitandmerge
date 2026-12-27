# Redesign of all screens (A's layout with B as a look: approved; build after the release)

Mock-ups: [`index.html`](index.html), with a checklist of 85 screens, dialogs, sheets, menus and states at the top; each
is drawn in A and B, on phone and tablet. One image per item: [`renders/`](renders/).
Design only. No app code, resources or build files were changed.

## Problem

Found by looking at the screens of 0.0.16 on branch `wip/av1-smooth-seeking`: the CI walkthrough
(run 51995725419), a Xiaomi Pad 6, and an emulator in dark mode. Nothing here was tested with users.

### Across the app

- Home has four stacked floating buttons that cover job rows, in three unrelated colours.
- Tablet layouts exist only for Library, Split setup, Rename and Cleanup patterns (Default tracks and Logs
  have a wide variant). The others stretch the phone layout.
- Dark theme: cards are `#0A0A0A` on black and hardly visible; violet selected chips clash with teal.
- Technical words on screen: `matroska,webm`, `h264 (#0)`, `und`, regex, "Safe Mode Copying", "Delete row".
- `SCREENS.md` and `SCREEN_FLOWS.md` describe a bottom bar, a Queue screen and a "New job" button that the app
  doesn't have.
- Rename shows an empty list and no explanation when a folder has no videos (read from code, not run).
- Dead UI: `OnboardingScreen` has a route nothing opens; `CleanupPreviewSheet`, `FolderCollisionSheet` and
  `ContainerPromotionSheet` are never shown.

### Per screen

| Screen | Main problems | Proposed change |
|---|---|---|
| First run | No "later"; appears together with the notification question | "Not now"; ask for notifications at the first job |
| Library, phone | FABs cover rows; rows named "split"/"merged" with no size or type | Task tiles, running card, recent list with type, size, time |
| Library, tablet | Narrow list (dates wrap), large blank pane, unlabelled icon row that repeats the FABs | Tiles + list beside a details pane |
| Failed job | Tablet: the pane has only "Show details", then a sheet repeats the error | All actions in the pane; sheet on phone only |
| Finished jobs | Can't be removed, so the list only grows | Optional: Jobs tab with filters and "Clear finished" |
| File details | Raw engine text | Plain names, tracks grouped; reached from the file card on Split |
| Split setup, exact byte copy | Offers "Size Cap" (MB or GB) or "Parts" (typed number), no track choice; the warning is small red text | "Exact byte copy" switch in a card; the same "By number / By size" in both modes; no track row |
| Split setup | Starts with the byte-exact switch; 2 to 50 slider; "Both" and a 9 GB box even for tiny files; summary hidden under Continue | "By number / By size", a stepper (tap to type), today's "Both" as a "keep each part under" switch, preview bar |
| Split confirm | Repeats the form; note cut off | Short review sheet, or none |
| Track picker | Opens in the middle of the form | Bottom sheet / side pane |
| Split several | Settings first, videos off screen | Videos first, shared settings after |
| Progress | "Processing Job"; empty space; no parts; waiting shows 0% and dashes | Named by task, part list, separate waiting state |
| Split result | Doesn't say where the files are | Folder and time; optional "Open folder" |
| Merge order | "Add Part" covers "Continue"; names cut so all parts look the same; byte parts "0m 0s" | Middle ellipsis, part number kept, drag handle, button in the list |
| Merge output | Default name keeps "part001" | Strip the part suffix |
| Merge result | "Done" said three times; three stacked buttons | One banner, one summary, two buttons |
| Smooth seeking | Six-line text first; verdicts in small wrapped text | One short banner, a chip per video, time and size by Start |
| Smooth result | Table cut off | Short summary with before/after jump marks |
| Default tracks | "1 files"; paragraph about "seed" tracks; two tracks badged DEFAULT; codec ids | Plain labels; "use for similar files" in the editor |
| Rename | Under "Beta" in Settings; regex list takes a third of the screen; two "Select All" | Home tile; rules as one row or a side pane |
| Settings | Jargon; rows very wide on tablet; theme in a drop-down | Grouped cards, segmented theme, two columns on tablet |
| Cleanup rules | Regex as main content; sample names a piracy site | Example words per rule, neutral sample |
| Help | Pictures out of date ("MKV Slice", missing buttons) | Short text guides |
| Licences | A tap opens the browser without saying so | Say so; limit the width |
| Logs | Long ISO times | Short times |

## Decision: approved by the owner (2026-12-27), way (ii)

**A's layout for everyone, with B as a selectable look (colours, type, shapes), chosen in Settings separately from
light/dark.** A is the default. Drawn on screen 64 (Settings) and screen 65 (Appearance).

**Nothing is built before the next release.** Before any change: the features in
[`AI/FEATURE_CHECKLIST.md`](../../FEATURE_CHECKLIST.md) are checked, and they must all still work afterwards.
B's own layouts (queue as Home, running-job bar, timelines, sheets) are not part of the approval; their drawings
are kept for reference only.

A later note, [`plans/2026-12-27-home-and-jobs.md`](../2026-12-27-home-and-jobs.md), narrows the first step: after
release 0.0.17, only Home and a Jobs tab in design A are built, and the rest of the redesign is on hold. The effort
figures below are for the whole redesign, not for that first step.

Two ways to do it. Days are rough guesses, not measured, without the optional new features.

| | (i) Two full layouts | (ii) A's layout for everyone, B as a look |
|---|---|---|
| What "B" gives | Everything in the B mock-ups: queue as Home, running-job bar, timelines and jump marks, bottom sheets instead of dialogs | A's screens with B's colours, type and shapes. None of B's layouts |
| Work to build | A 17.5 + B's screens about 15 + picker 1 + extra tests 3 = **about 36 days** | A 17.5 + B's colours, type, shapes 2 + picker 1 + screenshot checks 1 = **about 21.5 days** |
| Every later screen change | Made twice, for phone and tablet in each | Made once |
| Layouts to check | 2 designs x 2 widths x light/dark = 8 | 1 layout x 2 widths, plus 2 looks x light/dark for colour |
| Tests and CI walkthrough | Two sets of steps, since the buttons and their words differ | One set; add screenshots in the B look |
| Main risk | A fix or feature lands in one design and not the other | B looks different but does not work differently, which may not be what was liked about it |

Both need: a stored setting for the design (no database change), and colours, type and shapes read from the
theme instead of written into screens.

Way (ii) can grow: one B element (the timeline on Split, say) can later be added to both looks. The table is kept
as the record of what was chosen between.

## Proposed change

Two directions, both drawn for every screen.

- **A, Guided (recommended).** Task tiles on Home, teal Material 3, bottom bar (Home, Jobs, Settings) or rail,
  one bottom action per screen, list + detail on tablet.
- **B, Cutting room.** The job queue is Home, with a "New" button and a running-job bar; timeline and jump
  marks; dark first, amber accent.

A is proposed as the default: it keeps the current routes and ViewModels, shows all five tools to a first-time user, and
is the smaller job. B's timeline can be borrowed into A (already done in a small way on Split).

### New features, all optional

Not needed for the redesign. Each can be left out.

1. Jobs tab with filters and "Clear finished" (planned as S14, never built). Without it the bar is Home, Settings.
2. "Open folder" on results.
3. Plain-text cleanup rules.
4. Free space and time estimate on Split (Smooth already has a time estimate).
5. Part list with per-part progress (in the S7 spec; needs the engine to report it, if it doesn't already).
6. (B only) split presets and jump-mark drawings, press-and-hold to start.
7. Rename: undo (the app has none), retry failed files, Cancel during the scan.
8. Smaller ones marked in the mock-ups: "Cut the first one" when space is short, Resume on the failed progress
   screen, word chips in the name editor, match count when adding a rule, test steps on phone.

## Files touched (paths + intent)

Under `app/src/main/kotlin/com/splitandmerge/mkvslice/`. Nothing is changed yet.

| Path | Intent |
|---|---|
| `data/` settings store, `ui/settings/` | Stored design choice (A or B) and the picker |
| `theme/Color.kt`, `theme/Theme.kt`, `theme/Type.kt` | New tokens, visible dark surfaces, one accent |
| new `ui/components/` files | Shared scaffold, two-pane layout, rows, chips, bottom action bar |
| `ui/nav/AppNav.kt`, `ui/nav/Routes.kt` | Bottom bar / rail, Jobs route, drop onboarding route |
| `ui/library/*` | Home tiles, new rows; merge phone and tablet files |
| `ui/components/JobDetailSheet.kt` | Same content as pane and as sheet |
| `ui/filedetails/`, `ui/splitconfig/`, `ui/splitconfirm/`, `ui/splitmany/` | New layout; confirm becomes a sheet |
| `ui/mergeorder/`, `ui/mergeconfig/`, `ui/result/`, `ui/progress/` | Layout and wording; name suffix |
| `ui/smooth/`, `ui/defaulttracks/`, `ui/rename/` | Layout and wording |
| `ui/settings/`, `ui/cleanup/`, `ui/logs/`, `ui/oss/`, `ui/help/` | Layout and wording |
| `ui/onboarding/`, `ui/dialogs/` | Delete if the owner agrees |
| `app/src/main/assets/` (help pictures) | Remove |
| `AI/SCREENS.md`, `AI/SCREEN_FLOWS.md`, `AI/COMPONENTS.md` | Bring up to date |

## Effort estimate

For the two ways of offering both designs, see the decision table above. Per step, for one design only:

Rough guess in working days for one person who knows the code, without new features. Not measured.

| Step | A | B |
|---|---|---|
| 1. Theme and shared components | 2 | 3 |
| 2. Home, navigation, job details | 2 | 3 |
| 3. Split (details, setup, confirm, several, tracks) | 3 | 4 |
| 4. Smooth, progress, results, merge | 3 | 4 |
| 5. Default tracks, rename, cleanup | 3 | 3 |
| 6. Settings, logs, licences, help | 1.5 | 1.5 |
| 7. Fix UI tests and the CI walkthrough, check on devices | 3 | 3.5 |
| **Total** | **about 17.5** | **about 22** |

Each optional feature adds about 0.5 to 2 days. Steps 1 and 2 can ship alone.

## Tests added/updated

The walkthrough and device tests find controls by their words ("Split", "Continue", "Choose", "Delete row").
They need updating with each step. Add screenshot runs for dark mode and for 600 dp and 840 dp widths.

## Migration notes

No database change for A without the optional features. "Clear finished" needs one new query, no schema change.

## Rollback plan

One branch, one commit per step; a step can be reverted on its own. No stored data changes.

## Open questions

1. Answered: A's layout, B as a selectable look (way (ii)).
2. Which optional features, if any? In particular the Jobs tab.
3. Drop the confirm screen completely, or keep a review sheet?
4. Delete the unused onboarding screen and three sheets, or wire them up?
5. Should Rename leave "Beta" and become a Home tile?
6. Is the app used mostly on the tablet, and held upright or sideways? It decides which layout to build first.
