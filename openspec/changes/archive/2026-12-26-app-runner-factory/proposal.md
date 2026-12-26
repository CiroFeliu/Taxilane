# Proposal

Issue: #521.

## Why

The command line builds its agent runners with the engine's `AgentRunnerFactory`; the desktop app still builds the same three by hand, and builds the per-worktree opens a third way. The issue says there is no difference in behaviour today, but there is one: "Open in Orca" from the app never looks up the physical Android device the worktree holds, so Orca doesn't show it, while `taxilane open --orca` does. The spec already requires it from both.

## What Changes

- The desktop app gets its three runners from `AgentRunnerFactory`, and opens every worktree, group and multirepo agent through them.
- Fix: "Open in Orca" from the app shows the connected Android device the worktree holds, in place of its running emulator, as the command line does.
- The architecture rule on runners loses its exception list, and also rejects building a runner's launcher or one of its open use cases outside `core`.
- Nothing else changes for whoever uses the app or the command line.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `architecture-rules`: runners are constructed only in the engine with no exceptions, and the pieces a runner is made of are not assembled outside `core`.
- `orca-integration`: a scenario for the held physical device when the worktree is opened from the desktop app.

## Impact

- `core`: `AgentRunnerFactory` and the three runners gain typed operations; the design rules and their tests.
- `desktopApp`: `AppContainer.kt` and `OrcaWiring.kt`.
- `cli`: no change.
- Documentation in `docs/`, English and Spanish. No new dependencies.
