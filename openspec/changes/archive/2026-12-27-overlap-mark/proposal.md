# Proposal

## Why

Two worktrees that change the same file find out when the second pull request conflicts. `taxilane overlap` already tells it, but only to whoever runs it, usually an agent and in its own worktree. The person looking at the control tower with several changes open sees nothing.

## What Changes

- Each worktree row shows a mark in its Git cell when another worktree of the repository changes some of the same files. It has two forms, told apart by icon and color: files are shared, or some of them would conflict when merged.
- The Status section of the detail lists the shared files under each worktree that also changes them, conflicting files first, and says when Git can't tell or a worktree couldn't be compared.
- The app reads overlaps only for the projects shown, one project at a time, only after something was re-read, and no more often than the cadence's summaries interval (30 s in Balanced, 120 s in Light).
- `overlap.ignore` of `.taxilane.json` applies, as in the command.
- Fix: comparing worktrees no longer rewrites their Git index. `git diff` refreshes it when a file's date changed but not its content, which breaks what `taxilane overlap` promises and would make the app re-read in a loop.

Out of scope:

- Marks on the header of a change or a group, on the sidebar and in the tray, and notifications.
- Sorting or filtering by overlap, and jumping from the list to the other worktree.
- A setting to turn the mark off.
- Overlaps between repositories of a multirepo: each repository is compared on its own.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `worktree-overlap`: comparing worktrees leaves their index as it was.
- `worktree-row`: the overlap mark in the Git cell.
- `worktree-detail`: the shared files in the Status section.
- `worktree-auto-refresh`: when the app reads overlaps and what it may cost.

## Impact

- `core`: `ReadWorktreeOverlapUseCase` (the `git diff` option) and a pure function that turns a `WorktreeOverlap` into what each worktree shares.
- `desktopApp`: new files for the reads, the mark and the shared files list; small hooks in `AppContainer`, `ProjectWorktrees`, `WorktreeBoard`, `WorktreeListPane`, `WorktreeRow`, `WorktreeRowModel`, `WorktreeDetailPane` and `StatusSection`; texts in English and Spanish.
- `cli`: no change in its output.
- Docs: `guide/desktop-app`, `guide/providers`, `architecture/ui`, `architecture/domain` and the roadmap, in both languages.
