# Tasks

## 1. Regression tests, seen failing first

- [x] 1.1 In `ProjectWorktreesTest`, with a `rev-parse` of the recorded base that runs out of time: the statuses are unavailable on the first load, and a known status isn't kept on a reload. Verify that both fail against the current code
- [x] 1.2 In the same file, a repository whose records can't be read isn't compared with the main branch. Verify that it fails against the current code

## 2. Core

- [x] 2.1 Make `ResolveRecordedBasesUseCase` return a `Result` and add `baseFor`; verify with `BaseBranchesTest`: failed records, a base that runs out of time, a cancellation, and the base of a recorded, unrecorded and detached worktree
- [x] 2.2 Make `ReadWorktreeOverlapUseCase` fail when the bases can't be read; verify with `ReadWorktreeOverlapUseCaseTest`
- [x] 2.3 Update `docs/architecture/domain.md` and `domain.es.md`; verify that neither says a failed read gives an empty map

## 3. Command line

- [x] 3.1 Adapt `StatusCommand` and `GroupStatusCommand` without changing what they do; verify that their existing tests pass
- [x] 3.2 Make `clean` skip the affected worktrees and `orca sync` fail; verify with new tests in `TaxilaneCliTest`
- [x] 3.3 Update `docs/guide/cli.md` and `cli.es.md` for `clean`, `overlap` and `orca sync`; verify both languages say the same

## 4. Desktop app

- [x] 4.1 Move `WorktreeStatusState` to its own file, give `Unavailable` its reason, and use `baseFor` in `ProjectWorktrees` and `WorktreeBoard`; verify that the tests of group 1 pass, with others for a created worktree, the confirmation of a cleanup and the recovery on the next refresh
- [x] 4.2 Show the reason in the row's tooltip and in the Status section, and describe a command that ran out of time, in both languages; verify with `WorktreeRowModelTest`, `InspectorModelsTest` and `EveryErrorTest`
- [x] 4.3 Update `docs/architecture/ui.md` and `ui.es.md`; verify both languages say the same

- [x] 4.4 Give a missing worktree folder its own reason and keep the newest read of the bases, both found in the code review; verify with `ReadWorktreeStatusUseCaseTest` and an overlapping read in `ProjectWorktreesTest` seen failing first

## 5. Validation

- [x] 5.1 Run `./gradlew test koverVerify`, `./gradlew detekt detektBaselineCheck` and `RatchetTest` against `origin/develop`, through `taxilane build run`; verify that all pass and no length cap was raised
- [x] 5.2 Run `code-review high` on the uncommitted change; verify that every finding that holds up is fixed

## Workflow follow-up

- Archive the change in the same branch, before the pull request.
