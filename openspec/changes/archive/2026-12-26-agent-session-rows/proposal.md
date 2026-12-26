# Proposal

## Why

Several agent sessions can run in one checkout (`taxilane open <path> --herdr --new`), and Taxilane detects each one, but the desktop app folds them into one row with "needs you +6".
Telling which session waits, and what it is about, takes hovering the row, and the tooltip doesn't name them either.
Issue: #493.

## What Changes

- A worktree's row with two or more agent sessions can be expanded into one line per session, with its name, its state and how long it has been in that state.
- Clicking a line focuses that session's pane in Herdr or its terminal in Orca or the Herdr app, not the most urgent one.
- Rows start collapsed, and the app remembers the expanded ones, also after a restart.
- The row itself stays as it is, with the most urgent state and "+N", expanded or not. The lines don't count as worktrees.
- It works in every view that lists worktrees, including the repositories of a multirepo change.
- A session's name is the title of its Herdr tab, or the title its terminal shows in Herdr when the tab has none. In Orca it is its terminal's title. Without any of them it is Claude's session name, and without that the agent's name.
- The indicator's tooltip and the detail's Agent section name each session when there are several.

A worktree with one session or none looks the same as today.

## Capabilities

### New Capabilities

- `agent-session-rows`: the lines of a worktree's sessions in the lists: when they are offered, what they show, what clicking them does and how their expansion is remembered.

### Modified Capabilities

- `agent-indicator`: the tooltip names each session when there are several.
- `worktree-detail`: the Agent section names each session when there are several.
- `herdr-integration`: the desktop app reads the titles of Herdr's tabs, within limits.
- `orca-integration`: the desktop app reads the titles of Orca's terminals, within limits, and focuses one terminal.

## Impact

- `core`: the Herdr and Orca clients read more fields and Herdr's tab list; a new use case adds names and times to the detected agents; a new use case focuses an Orca terminal; `settings.json` gains `expandedSessions`.
- `desktopApp`: the list pane, the row's name cell, the Agent section, the indicator's tooltip and both translations. New code goes in files of its own, and the capped files it touches end up no longer than today.
- `cli`: no change. `taxilane status` doesn't make the new reads.
- Docs: the desktop app guide, the architecture pages and the roadmap, in both languages.
- No new dependency.
