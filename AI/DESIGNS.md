# Designs A and B

Made on 27 Dec 2026. Pictures only: nothing in the app has changed.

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

**This folder is only on the owner's PC.** It is not in git: the repository is public, and the pictures hold
screenshots from the owner's tablet. Look through them before adding it. `git clean` would delete it.

## What the owner decided

- A's layout, with B as a look that can be picked. A is the default.
- For now only the Home screen and a Jobs tab, after release 0.0.17:
  `plans/2026-12-27-home-and-jobs.md`. The rest is being built on `redesign/build`, see `plans/2026-12-27-redesign/PROGRESS.md`.
