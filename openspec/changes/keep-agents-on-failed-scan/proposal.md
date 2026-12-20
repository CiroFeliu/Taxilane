## Why

When a process scan fails (`ps` or `lsof` fails or runs out of time, for example on a loaded machine), `taxilane status --watch` prints a line without the agents that were running and another one with them back on the next check that works. A client that follows the stream takes it as the agents having ended, in every watched project at once with `--all`. The bug is in `develop` and not in any release.

A failed scan also deletes the worktrees' Claude session records, since no Claude process seems to be running, so the agents' states stay unknown after the scan works again.

`taxilane clean` has the same blind spot where it costs more: when the scan fails and a runner reports an agent, it says nothing and can remove a worktree where an agent outside the runner is working. In a multirepo folder it never says it.

Issue: #447

## What Changes

- A failed process scan is told apart from a scan that found no agents, also when Herdr, the Herdr app or Orca report some.
- `taxilane status --watch` keeps the agents of the last scan that worked while scans fail, and prints nothing because of the failure. What the runners report is still read and shown on every check.
- A failed scan no longer deletes session records, in any command or in the desktop app.
- `taxilane clean` stops without selecting or removing anything when the scan runs out of time. When the processes can't be listed for another reason, it goes on and always says so, also when a runner reports agents and in a multirepo folder.
- The guide says what the watch and `clean` do when they can't read the processes.

## Capabilities

### New Capabilities

### Modified Capabilities
- `command-line-tool`: the watch keeps the last known agents when a process scan fails.
- `worktree-overview`: session records survive a process scan that fails.
- `worktree-cleanup`: `taxilane clean` doesn't act on a scan that ran out of time, and always says when the agents couldn't be checked.

## Impact

- `core`: `DetectRunningAgentsUseCase`, `ClaudeBackgroundShells` and `ReadGroupsUseCase`.
- `cli`: `StatusCommand.kt`, `StatusWatchCommand.kt` and the `clean` command.
- `docs/guide/cli.md` and `docs/guide/cli.es.md`.
- No change in the JSON documents, in the output of the commands other than `clean`, or in what the desktop app shows during a failed scan.
