## Why

A process scan that fails (`ps` or `lsof` fails or runs out of time) is taken as complete outside `taxilane clean`, so a worktree or a build folder can be deleted under a running agent:

- The desktop app's cleanup detects the agents again right before removing. When the scan fails while Herdr, the Herdr app or Orca reports some agent, the partial list replaces the agents the app already knew.
- `taxilane remove` builds a detection of its own that knows no runner, and goes on when the scan runs out of time.
- `taxilane xcode clean --swift-build` and `taxilane xcode trim` build another one without Claude Code's session registry, and discard the failure without saying so. The desktop app's DerivedData quota and "Delete unused .build" discard it too.

Issues: #473 and #459. #451 fixed the same problem in `taxilane clean` and the watch.

## What Changes

- `remove`, `xcode clean --swift-build` and `xcode trim` detect agents as the rest of Taxilane does, with every runner and the session registry.
- When the scan runs out of time, none of them deletes anything, they say that running agents couldn't be checked and exit with code 1. `remove --force` still removes.
- When the processes can't be listed for another reason, they go on and say it on standard error, as `clean` does.
- The desktop app's cleanup removes nothing when the scan runs out of time and says why. When it fails for another reason, it keeps the worktrees where the last scan that worked found an agent, and says that running agents couldn't be checked.
- The desktop app's quota and "Delete unused .build" delete nothing when the scan runs out of time, and show the error.
- The agent detector is only constructed in the engine, checked by an architecture test.

## Capabilities

### New Capabilities

### Modified Capabilities
- `worktree-cleanup`: the desktop app's cleanup doesn't act on a scan that failed.
- `command-line-tool`: `remove` doesn't act on a scan that ran out of time.
- `xcode-provider`: folders in worktrees aren't released or deleted on a scan that ran out of time.
- `architecture-rules`: the agent detector is constructed only in the engine.

## Impact

- `core`: `AgentDetection`, `DetectRunningAgentsUseCase`, `DeleteUnusedSwiftBuildsUseCase`, `TrimDerivedDataUseCase`, a new typed error and the architecture tests.
- `cli`: `TaxilaneCli.kt` and `CleanupPlan.kt`.
- `desktopApp`: `ProjectWorktrees.kt`, `WorktreeBoard.kt`, `AppContainer.kt` and the texts.
- Guide and architecture pages, in English and Spanish.
- No change in the JSON documents.
