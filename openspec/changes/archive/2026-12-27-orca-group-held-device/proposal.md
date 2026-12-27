# Proposal

Issue: #543.

## Why

Opening one worktree in Orca shows the physical Android device it holds. Opening a multirepo group doesn't, from the desktop app or the command line: the lookup of the held device has a default of "none", and the group's opening never passes it.

## What Changes

- Opening a group in Orca, from both surfaces, shows in each member's worktree the connected Android device that member holds, by the rules that already apply to a single worktree.
- `taxilane open <id> --orca --json` in a multirepo folder adds `physicalDevice` to each entry of `repos`, as the JSON of a single worktree already has. Today the group's JSON has no field to report it. The addition breaks no existing field.
- The two use cases that open worktrees in Orca lose every constructor default, so a lookup left out no longer compiles.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `orca-integration`: a group's opening shows and reports the physical device each member holds.
- `architecture-rules`: the lookups of the devices shown in Orca join the classes that can't have defaults.

## Impact

- `core`: `OpenGroupInOrcaUseCase`, `OpenWorktreeInOrcaUseCase`, `OrcaAgentRunner`, `AgentRunnerFactory`, a new `OrcaDeviceLookups`, the architecture rules and the detekt baseline.
- `cli`: the group's JSON in `MultirepoJson.kt`. `TaxilaneCli.kt` doesn't change.
- `desktopApp`: no code change; it opens groups through the same runner.
- Docs: `docs/guide/cli.md`, `docs/architecture/domain.md` and `docs/architecture/overview.md`, with their Spanish translations. No new dependencies.
