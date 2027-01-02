# Tasks

## 1. Registry

- [x] 1.1 Add `ComposeProjectRegistryContract` with the fake and the JSON adapter, with the scenarios of several worktrees per project and `forget`, seen failing
- [x] 1.2 `record` keeps the project's other worktrees and `forget` drops single entries, in `JsonComposeProjectRegistry` and `FakeComposeProjectRegistry`

## 2. Teardown

- [x] 2.1 The two tests of `SharedComposeProjectTeardownTest` fail on the current code; extend them with the kept report, the forgotten entry, the last user's removal and an unreadable worktree list
- [x] 2.2 `WorktreeComposeTeardown` keeps the projects in use, reports them in `ComposeDownReport.kept` and forgets the removed worktree's entries; `RemoveWorktreeUseCase` and `CleanUpWorktreesUseCase` give it the worktrees left

## 3. Command line

- [x] 3.1 Tests for both cases in `remove`, `clean --down-compose-projects` and the `worktree-remove` hook, seen failing
- [x] 3.2 Print the kept projects and add `composeProjectsKept` to the JSON of `remove` and `clean`, without growing `CommandJson.kt` or `TaxilaneCli.kt`

## 4. Documentation

- [x] 4.1 Update `docs/guide/cli.md` and `docs/guide/providers.md` with their Spanish translations

## 5. Verification

- [x] 5.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass, through `taxilane build run`

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive the change and add the dry run of `clean` to the roadmap. Then the implementation commit and push, the update with `develop` and the pull request to `develop` with `Closes #558`.
