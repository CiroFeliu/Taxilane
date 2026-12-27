# Tasks

## 1. Command line

- [x] 1.1 Add tests for `open --orca` with the simulator booted and a phone held, for one worktree and for a group member with its emulator running, and see them fail on the current text
- [x] 1.2 Move the message to `skippedDevicesLine` in `RunnerOpeningLines.kt` with the new text; the tests of 1.1 and `RunnerOpeningLinesTest` (skipped, not skipped, path with invisible characters) pass, and `TaxilaneCli.kt` is shorter

## 2. Desktop app

- [x] 2.1 "Open in Orca": add tests in `ProjectWorktreesTest` and `WorktreeSuccessMessageTest`, seen failing because the message doesn't mention devices, then carry `devicesSkipped` to the message in English and Spanish; an opening without skipped devices keeps its text
- [x] 2.2 "Open all in Orca": add tests in `WorktreeBoardTest` and `NewChangeDialogUiTest`, seen failing, then name only the repositories whose devices were skipped
- [x] 2.3 "New change": add a UI test, seen failing, then add the reason to the opening's label
- [x] 2.4 Keep messages of more than 100 characters 8 seconds; `AppMessagesTest` covers 100 and 101 characters, the second seen failing

## 2b. Simulator started while a phone is held

- [x] 2b.1 Add tests for `simulator start` and the app's start with a held phone, seen failing because the simulator is shown in Orca, then use one shared lookup in both; `HasDeviceBesideSimulatorUseCaseTest` covers each device and failing lookups

## 2c. The reason, after checking with Orca 1.4.324

- [x] 2c.1 Change the reason to one that holds on every Orca version in the opening messages and in `device acquire`, with their tests seen failing first; specs and docs say which versions shut the simulator down

## 3. Documentation

- [x] 3.1 Update `docs/agents.md`, `docs/guide/cli.md`, `docs/architecture/domain.md` and `docs/architecture/ui.md` with their Spanish translations; `mkdocs build --strict` passes

## 4. Verification

- [x] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass, through `taxilane build run`

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive the change; the roadmap keeps its entry about showing both devices, with what Orca 1.4.324 does and #555. Then the implementation commit and push, the update with `develop` and the pull request to `develop` with `Closes #542`.
