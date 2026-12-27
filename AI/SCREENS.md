# Screens

> One row per screen, as built on 2026-12-27. Every feature on them, and how it is tested, is in
> [`FEATURE_CHECKLIST.md`](FEATURE_CHECKLIST.md). The drawings are in
> [`plans/2026-12-27-redesign/`](plans/2026-12-27-redesign/). The first design (Stitch, `Design/`) is only history now.

## 1. Two designs, any colour

Settings has three choices that don't depend on each other: the design, the colour, and System, Light or Dark.

| | Classic (default) | Blocks |
|---|---|---|
| Enum | `AppLook.CLASSIC` | `AppLook.BLOCKS` |
| Colour until one is chosen | Teal | Amber |
| Idea | A guided page, cards | A timeline: numbered blocks for parts, rows with a bar at the left |
| Progress | A ring with the percentage | A card with figures, and one block for each part or step that fills up |

One composable per screen draws both. It asks `LocalAppLook.current` only where the two differ. Colours come from
`theme/` (`colorSchemeFor(look, isDark, color)`; `AppColor.kt` makes a readable set from any colour), shared parts from `ui/components/` (`AppParts.kt`, `Rows.kt`,
`StatsCard.kt`, `PageWithButton.kt`). No screen writes a colour of its own.

A window of 600 dp or more is a tablet: most pages then have two panes, or a centred column where there is only one.

## 2. Inventory

| Screen | Compose function | View model |
|---|---|---|
| Home (phone, tablet) | `LibraryScreen`, `LibraryScreenTablet` | `LibraryViewModel` |
| Jobs, and the details of a job | `JobsScreen`, `JobDetails` | `LibraryViewModel` |
| Video details | `FileDetailsScreen` | `FileDetailsViewModel` |
| Split, with its review and track list | `SplitConfigScreen`, `SplitReview`, `TrackList` | `SplitConfigViewModel` |
| Split several videos | `SplitManyScreen` | `SplitManyViewModel` |
| Smooth seeking | `SmoothScreen` | `SmoothViewModel` |
| Progress of a split, merge or Smooth seeking job | `JobProgressScreen` | `JobProgressViewModel` |
| Split done | `SplitResultScreen` | `SplitResultViewModel` |
| Merge: order of the parts | `MergeOrderScreen` | `MergeOrderViewModel` |
| Merge: name and folder | `MergeConfigScreen` | `MergeConfigViewModel` |
| Merge done, Smooth seeking done | `MergeResultScreen` | `MergeResultViewModel` |
| Default tracks: files, editor, running, finished | `DefaultTracksFlowScreen` | `DefaultTracksViewModel` |
| Rename: names, running, finished | `RenameVideosScreen` | `RenameVideosViewModel` |
| Settings | `SettingsScreen` | `SettingsViewModel` |
| Updates (on a tablet in the first look: a card in Settings) | `UpdatesScreen` | `SettingsViewModel` |
| Cleanup rules, with "Test a name" | `CleanupPatternsScreen` | `CleanupPatternsViewModel` |
| Logs | `LogViewerScreen` | `LogViewerViewModel` |
| Open source licences | `OssNoticesScreen` | `OssNoticesViewModel` |
| How to use | `HelpScreen` (texts in `HelpTopics.kt`) | none |
| First run: pick a folder | `FirstRunDialog`, over Home | none |

Routes are in `ui/nav/Routes.kt` and `ui/nav/AppNav.kt`. A video opened from another app starts at Split.

## 3. Moving around

Home, Jobs and Settings are in a bar at the bottom, or in a rail at the left on a tablet. The other pages have only a
back or close arrow. The drawings show the rail on every tablet page. It is left out there on purpose: one tap on it in
the middle of a merge list or a set of new names would throw them away.

## 4. Rules for a new screen

- Words are plain and short. Warnings that keep files safe stay word for word.
- The main button stays at the bottom of a phone page (`PageWithButton`, `ListWithButton`), except on a very low screen.
- Draw both looks, light and dark, in `LooksScreenshotTest`, with made-up names only.
- Add a row for every feature to `FEATURE_CHECKLIST.md`.
