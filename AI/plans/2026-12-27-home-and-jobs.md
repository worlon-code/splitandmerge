# Home screen and Jobs tab in design A

Status: **built on 27 Dec 2026 on the branch `feature/home-and-jobs`, after release 0.0.17. Not merged.**

## Problem

On the home screen, four floating buttons cover the job rows, and there is no page of its own for jobs.

## Proposed change

- New Home screen in design A: buttons for the tasks, the running job, and recent jobs.
- New Jobs tab with all jobs.
- A bottom bar on phones and a side bar on tablets: Home, Jobs, Settings.
- All other screens stay as they are. The full redesign follows on `redesign/build` (approved 2026-12-27).
- **Ready for a choice of design later.** Design B must be addable as a selectable look (and design A's other
  screens), without rewriting these two screens. So colours, type and shapes come from the theme and are not written
  into the screens, and the screens take their data from the view models only. No design picker is built yet.

## Files touched (paths + intent)

- `ui/library/`: Home and the new Jobs screen, phone and tablet.
- `ui/navigation/` and the bottom and side bars: the Jobs tab.
- `ui/theme/`: the values that a second look would change.
- `scripts/ci/app_walkthrough.py` and the UI tests that tap the floating buttons.

## Tests added/updated

The home and job rows of `AI/FEATURE_CHECKLIST.md`, before and after. UI tests and the walkthrough.

## Migration notes

None.

## Rollback plan

Revert the commits.

## Open questions

None.
