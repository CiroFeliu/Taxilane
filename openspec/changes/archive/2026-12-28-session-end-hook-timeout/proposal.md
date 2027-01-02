# Proposal

## Why

Claude Code gives `SessionEnd` hooks 1.5 seconds unless a hook declares its own `timeout`, and Taxilane installs its hook without one. On a loaded machine starting `taxilane hook agent-state` can take longer, so Claude Code cancels it (`SessionEnd hook [taxilane hook agent-state] failed: Hook cancelled`, issue #556) and the session's record or the desktop turn it holds can be left behind.

## What Changes

- `taxilane hooks install` writes the `SessionEnd` hook with `"timeout": 10`.
- Hooks installed without that time limit, or with a shorter one, read as outdated, so the CLI and the desktop app offer to update them.
- A longer time limit set by hand is kept: it reads as installed, and it survives an update that rewrites the hook for another reason.
- A regression test fails when the `SessionEnd` hook Taxilane installs has no time limit.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `claude-code-hooks`: the installed `SessionEnd` hook carries a time limit, and a Taxilane hook's time limit becomes part of what makes an installation current.

## Impact

- `core`: `ClaudeCodeHooks` (the desired hooks, the comparison with the installed ones and what is written) and its tests.
- `docs/agents.md`, `docs/guide/cli.md` and their Spanish translations: the time limit of the `SessionEnd` hook.
- `cli`: `taxilane guide status` decides its warning about the `SessionStart` hook from that event alone. The hooks commands and the desktop app don't change: both read the state and the preview from `ClaudeCodeHooks`.
- Users of earlier versions see their hooks as outdated once, until they update them.
