# Proposal

## Why

A worktree's state is shown only as a coloured badge, and its name only on hover or to assistive technologies (issue #408). When a view groups its rows by state, the group heading already names the state of every row under it; when it groups them by project or by change, nothing visible does, and telling which worktrees are working, waiting, merged or new means hovering over each badge.

## What Changes

- When a worktree view is not grouped by state (grouped by project in "Active" or "All worktrees", or by change in the multirepo view), each worktree row shows its state's name as a short text label next to the badge, in its own fixed-width cell, so branch names still line up across rows.
- In the narrow list, the label cell is left out and the badge alone remains, as today.
- Views grouped by state, which include every single project's view, keep today's row: the heading already names the state.
- The badge's icon, colour, tooltip and accessible name don't change.
- New per-row state texts in English and Spanish, singular, separate from the plural group headings ("Fusionado", not "Fusionados").
- Deviation from the issue: the issue asks for the label in every row; it is shown only where no heading already names the state, to avoid repeating it in the default "Active" view.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `worktree-row`: the row gains a fixed-width state label cell, shown only when the view isn't grouped by state, and dropped in the narrow list. Its texts fall under `ui-localization`'s existing "Texts are complete in every language", which needs no change.

## Impact

- `desktopApp`: `ui/worktree/WorktreeRow.kt` (at its length cap, so the badge cell moves to a file of its own), `WorktreeRowModel.kt`, `WorktreeListPane.kt`, and the translation tables in `ui/i18n`.
- No change to `core`, `cli`, or the badge's states and their grouping.
