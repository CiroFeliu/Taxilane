# Proposal

## Why

Every heavy build takes a whole build slot, so on a machine with one slot a 12-second compile of one module waits behind another worktree's full test run, and two such compiles never run together. The hook also sends through the turn invocations that build nothing, such as `./gradlew dependencies` or a `--dry-run`. Both were left as follow-ups of the build turn (roadmap, "The build turn everywhere").

## What Changes

- More invocations are light and skip the build turn: Gradle's reports about the build (`projects`, `properties`, `dependencies`, …, also with a module path), `--dry-run` and `--help`; Maven's `help:` goals and `dependency:tree`; `xcodebuild -showTestPlans`, `-help` and `-usage`; `swift build --show-bin-path`.
- A build is small or full. A small one takes half a slot, a full one takes a whole slot as today. The number of slots of each capacity profile doesn't change.
- Small means a Gradle command that only compiles one named module or runs a filtered set of its tests. Everything else, and everything Taxilane doesn't recognise, is full.
- The line stays first in, first out whatever the size: a small build never overtakes a full one that waits, not even one of its own worktree.
- `taxilane build status` shows the slots in use in halves and marks the small builds. Its JSON gains `inUse` and a `size` for each build and waiter. The app's Builds figure and view show the same.
- `taxilane status` and its JSON don't change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `build-turn`: builds weigh by size, the strict order of the line, more light invocations, sizes across Taxilane versions, and what `build status` and the app show.

## Impact

- `core`: `HeavyBuildCommand`, a new file for the size, `BuildTurn`, `BuildTurnUseCases`, `NioBuildTurnStore` (one optional field in `build-turns.json`).
- `cli`: `BuildTurnText` and the hook's behaviour through `HeavyBuildCommand`. No new command or option.
- `desktopApp`: `BuildTurnWatch`, `BuildSlotsView`, the Builds figure and its English and Spanish texts.
- `docs`: the CLI, desktop app, architecture and roadmap pages, in both languages.
- Hooks don't need to be reinstalled.
