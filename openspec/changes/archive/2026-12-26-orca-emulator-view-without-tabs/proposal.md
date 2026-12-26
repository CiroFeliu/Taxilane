# Proposal

## Why

`taxilane simulator start` says the simulator is shown in Orca's emulator view, and reports `"orcaView": "shown"`, when the worktree has no tabs in Orca and nothing is shown there (issue #535). Orca answers that the device is attached in both cases, but it only adds the emulator's tab to a worktree that already has a tab.

## What Changes

- `taxilane simulator start`, `taxilane emulator start` and `taxilane device acquire` stop saying that the device is shown when Orca lists no terminal in the worktree. They still attach it, say on standard error that it may not be shown and what to do, and report the new value `"orcaView": "no-terminals"`. The exit code and standard output don't change.
- Opening a worktree in Orca, from the command line, the desktop app or a group, attaches its running device after the agent's terminal exists instead of before, so a worktree without tabs gets the emulator's tab too. The agent's terminal stays in front.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `orca-integration`: when a started or acquired device is shown and reported as shown in a worktree without terminals in Orca, and when a device is attached while opening a worktree.

## Impact

- `core`: `ShowEmulatorInOrcaUseCase`, `OpenWorktreeInOrcaUseCase` and the `OrcaEmulatorView` model.
- `cli`: the notes of the three commands and the `orcaView` JSON value. The value is new; no existing one changes its meaning except `shown`, which is no longer reported without terminals.
- Desktop app: opening in Orca follows the new order; its starts ignore the result, so nothing else changes.
- Docs: `docs/guide/cli.md`, `docs/agents.md` and `docs/architecture/domain.md`, with their Spanish translations.
