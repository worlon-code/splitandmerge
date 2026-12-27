# Designs A and B

Drawn on 27 Dec 2026, and built on branch `redesign/build`.

| | A: Guided | B: Cutting room |
|---|---|---|
| Home | Buttons for the tasks, the running job, recent jobs | A list of jobs with one "New" button |
| Colours | Teal, light or dark | Amber, dark first |
| Special | List and details side by side on a tablet | Timelines that show where a video is cut |

## Where they are

All in `AI/plans/2026-12-27-redesign/`:

- `index.html`: every screen in A and B, phone and tablet, with a list of screens at the top. Open it in a browser.
- `renders/`: the same as pictures. `main_lib`, `main_split`, `main_smooth`, `main_settings`, then one per screen
  (13 start and Home, 14–26 split, 27–35 progress and results, 36–41 merge, 42–45 Smooth seeking, 46–52 default
  tracks, 53–63 rename, 64–71 settings and updates, 72–78 cleanup patterns, 79–85 logs, licences and help).
- `PLAN.md`: the problems found and the proposed changes.

## What the owner decided

- A's layout, with B as a look that can be picked. A is the default.
- Progress has a design of its own in each look.
- How it was built, with what was tested: `plans/2026-12-27-redesign/PROGRESS.md`.
