# Proposal

Issue: #515

## Why

`taxilane status` drops the failure of the process scan, so "couldn't check for running agents" looks the same as "no agents are running". A script that reads `"agents": []` takes the worktree as free while Claude works in it. The scan itself has the same gap: `lsof` ending with `1` counts as a good scan even when it returned none of the processes asked for.

## What Changes

- `status --json`, each element of `status --all --json` and the groups document of a multirepo folder gain `agentsProblem`, a string with the reason, present only when the scan failed.
- `status`, as text or JSON, says it once on standard error. The exit code stays `0`.
- `status --watch` doesn't change: it keeps the last known agents and prints neither the field nor the note.
- `lsof` ending with `1` without any requested process fails the scan if one of those processes of the user's is still running. If they have all ended, it's still a good scan without agents.
- Barriers: cases in `StatusVariantsTest` for every variant of `status`, and tests of the `lsof` answer.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `command-line-tool`: what `status` says when agents couldn't be checked, and what the watch leaves out.
- `worktree-overview`: when an `lsof` answer without any process counts as a failure.

## Impact

- `core`: `DetectRunningAgentsUseCase`. Every caller of the detection gets the stricter `lsof` rule as an ordinary scan failure, which each one already handles.
- `cli`: `StatusCommand`, `StatusJson`, `StatusFeed`, `StatusAllCommand`, `GroupStatusCommand`, `MultirepoJson` and one line of `TaxilaneCli`.
- Docs: `guide/cli` and `architecture/domain`, in both languages.
