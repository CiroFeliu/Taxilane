# Proposal

## Why

The Claude Code section of Preferences reads the hooks' status and the command-line tool's together and shows neither until both have answered. On Windows the tool's status can ask PowerShell for the user `PATH`, which can take up to 60 seconds, so the section stays empty that long even though the hooks' status only reads a file.

Issue: #439

## What Changes

- The hooks' status appears in Preferences as soon as it's read, without waiting for the tool's.
- While the tool's status has never been read, the section says it's being checked, and "Install" and "Update" for the hooks are disabled. Today an unread tool counts as ready.
- "Remove" stays available while the tool is being checked, since removing the hooks doesn't need the tool.
- The text that asks to install the tool first only appears once the tool is known not to be usable.
- The notice that suggests the hooks in the worktree view still waits for the tool's status, so it never names a prerequisite that may not be missing.
- When the tool's status can't be read, for example because PowerShell times out, the section shows the error with "Try again". Today the failure closes Preferences.

## Capabilities

### New Capabilities

### Modified Capabilities
- `claude-code-hooks`: the hooks' section of Settings shows each status as soon as it's read, and the notice waits for the tool's status.

## Impact

- `desktopApp`: `ClaudeHooksState`, `ClaudeHooksViews` and one new text in English and Spanish.
- The guided tour's tool step shares the tool's part of the section, so it shows the same text if the status is still unread.
- The smoke test and the tour keep waiting for both reads.
- `docs/roadmap.md` and `docs/roadmap.es.md`: the planned item is removed.
- No change in `core` or `cli`, nor in how long PowerShell may take.
