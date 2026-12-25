# Tasks

## 1. Light invocations

- [x] 1.1 Run `taxilane overlap` and `git log HEAD..origin/develop --oneline`; if another branch now changes `HeavyBuildCommand.kt`, `BuildTurn*.kt`, `BuildSlotsView.kt` or the `build-turn` spec, agree the order with the user before editing. Verify: the output names none of them.
- [x] 1.2 In `HeavyBuildCommandTest`, move the scenarios that use `properties` and `dependencies` as builds to `printSize`, and add cases for every light invocation of the spec, module paths, a light task next to a build and an option that is another's value. Verify: the new cases fail and the moved ones pass.
- [x] 1.3 Extend the light rules of `HeavyBuildCommand` for Gradle, Maven, `xcodebuild` and Swift, splitting "only reads the build" from "keeps running". Verify: `HeavyBuildCommandTest` passes.
- [x] 1.4 Update the hook's row and the build section of `docs/guide/cli.md` and `cli.es.md`, and `HeavyBuildCommand` in `docs/architecture/domain.md` and `domain.es.md`. Verify: both languages list the same invocations as the spec.

## 2. Size and admission in core

- [x] 2.1 Add `BuildSize.kt` and `HeavyBuildCommand.sizeOf(words)`, with tests for every scenario of "Small builds", launchers and assignments before the build, a long-running task and `--tests=`. Verify: the tests pass, and `HeavyBuildCommand.kt` stays under 400 lines.
- [x] 2.2 Give `BuildSlot` its size and store it in `NioBuildTurnStore` as an optional text. Verify: `NioBuildTurnStoreTest` covers a round trip, a file without sizes, and an unknown size that reads as full without losing the other builds.
- [x] 2.3 Write failing tests in `BuildTurnUseCasesTest` for the scenarios of "Builds weigh by their size" and "Build waiters are served in order", including the same worktree's small build behind its full one, and a lowered limit. Verify: they fail for the expected reason.
- [x] 2.4 Make `AcquireBuildSlotUseCase` count halves, use a check of the tickets ahead that doesn't skip its own worktree, and write the size in the ticket's `request`. Verify: 2.3 passes and the existing cases pass unchanged.
- [x] 2.5 Put the slots in use in `BuildTurnState`, `BuildWaitProgress` and the `BuildTurnError` messages. Verify: `BuildTurnTest` covers whole slots with today's text and half slots.
- [x] 2.6 Update the build turn section of `docs/architecture/domain.md` and `infrastructure.md` and their Spanish pages: size, halves, order and the optional field. Verify: both languages say the same.

## 3. Command line

- [x] 3.1 Show the slots in use and the small builds in `buildStateLines`, `buildStateJson` and `buildWaitProgressLine`. Verify: `BuildCommandsTest` covers text and JSON with full builds only, with a small one, with no limit, idle, and with a waiter without a size.
- [x] 3.2 Add an end-to-end case to `BuildTurnEndToEndTest` with a `build-turns.json` entry without a size and one with an unknown one, both held by a live process. Verify: `taxilane build run -- ./gradlew :cli:e2eTest` passes and `build status --json` counts both as full.
- [x] 3.3 Document sizes, `inUse` and `size` in the build section and the JSON table of `docs/guide/cli.md` and `cli.es.md`. Verify: the documented output matches a real `taxilane build status`.

## 4. Desktop app

- [x] 4.1 Carry the slots in use from `BuildTurnWatch` to `MachineSummary`, and use them in the Builds figure, its summary and the over-the-limit warning. Verify: `BuildTurnWatchTest`, `MachineLabelsTest` and `MachineStatusItemsTest` cover two small builds in one slot, 1.5 of 2, no limit and a lowered limit.
- [x] 4.2 Mark the small builds and waiters in `BuildSlotsView` and say in its explanation that a small build takes half a slot, in English and Spanish. Verify: `BuildSlotsViewUiTest` covers both.
- [x] 4.3 Update the build slots section of `docs/guide/desktop-app.md` and `desktop-app.es.md`. Verify: both languages say the same.
- [x] 4.4 Check the Builds view and the status bar in the hidden app (`taxilane headless start`) with a small and a full build running. Verify: a capture shows the half slot and the mark.

## 5. Integration

- [x] 5.1 Remove the bullet about weighing builds from "The build turn everywhere" in `docs/roadmap.md` and `docs/roadmap.es.md`. "Direction" stays as it is, since a detail of an existing capability belongs in the spec and the release notes. Verify: `git diff` touches no other line.
- [x] 5.2 With the built CLI and one slot, run two small builds at once from two worktrees, then a full one with a small one behind it. Verify: `build status` shows both small ones running, and the last small one waits behind the full one.
- [x] 5.3 Run `taxilane build run -- ./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`. Verify: everything passes, with no cap, floor or baseline loosened.
- [x] 5.4 Run `openspec validate --all --strict --no-interactive`. Verify: no failures.

## Workflow follow-up

- Run `code-review high` on the uncommitted change and fix what holds up.
- Archive the change in the same branch, commit, push and open the pull request against `develop`.
- Say in the next release notes that `build status --json` has `inUse` and that `running` can be longer than `limit`.
