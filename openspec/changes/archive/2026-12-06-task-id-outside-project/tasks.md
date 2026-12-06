# Tasks

## 1. Resolve a task id by folder name

- [x] 1.1 Add regression tests to `ResolveWorktreeTargetTest` for a config without a worktrees folder, a worktree under `.claude/worktrees`, the worktrees-folder match winning, two same-named folders, a Windows path and the main worktree never matching by name; run them and see the unregistered-repository case fail
- [x] 1.2 Make `byTaskId` in `ResolveWorktreeTarget.kt` fall back to the linked worktrees named after the task id's folder, and verify `./gradlew :core:test --tests '*ResolveWorktreeTargetTest*'` passes
- [x] 1.3 Add a CLI end-to-end test (or the closest existing CLI test) where an unregistered repository runs `new TASK-123 --worktrees-root <dir>` and then a command with `TASK-123`, and verify it resolves the worktree
- [x] 1.4 Update the target sentence in `docs/architecture/domain.md` and `domain.es.md` if it describes how a task id matches, and verify both say the same (it only names the errors, so no change)

## 2. Validation

- [x] 2.1 Run `./gradlew test koverVerify` and verify every module passes its tests and coverage rules

## Workflow follow-up

- Run `code-review high`, fix its findings, archive the change, make the implementation commit, bring the branch up to date with `develop` and open the pull request with `Closes #361`.
