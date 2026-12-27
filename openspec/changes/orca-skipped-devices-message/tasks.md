# Tasks

## 1. Command line

- [ ] 1.1 Add tests for `open --orca` with the simulator booted and a phone held, for one worktree and for a group member with its emulator running, and see them fail on the current text
- [ ] 1.2 Move the message to `skippedDevicesLine` in `RunnerOpeningLines.kt` with the new text; the tests of 1.1 and `RunnerOpeningLinesTest` (skipped, not skipped, path with invisible characters) pass, and `TaxilaneCli.kt` is shorter

## 2. Desktop app

- [ ] 2.1 "Open in Orca": add tests in `ProjectWorktreesTest` and `WorktreeSuccessMessageTest`, seen failing because the message doesn't mention devices, then carry `devicesSkipped` to the message in English and Spanish; an opening without skipped devices keeps its text
- [ ] 2.2 "Open all in Orca": add tests in `WorktreeBoardTest` and `NewChangeDialogUiTest`, seen failing, then name only the repositories whose devices were skipped
- [ ] 2.3 "New change": add a UI test, seen failing, then add the reason to the opening's label
- [ ] 2.4 Keep messages of more than 100 characters 8 seconds; `AppMessagesTest` covers 100 and 101 characters, the second seen failing

## 3. Documentation

- [ ] 3.1 Update `docs/agents.md`, `docs/guide/cli.md`, `docs/architecture/domain.md` and `docs/architecture/ui.md` with their Spanish translations; `mkdocs build --strict` passes

## 4. Verification

- [ ] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass, through `taxilane build run`

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive the change; the roadmap has no entry for it. Then the implementation commit and push, the update with `develop` and the pull request to `develop` with `Closes #542`.
