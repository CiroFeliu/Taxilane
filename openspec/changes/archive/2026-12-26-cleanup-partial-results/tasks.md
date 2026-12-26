# Tasks

## 1. Report what was removed (#513)

- [x] 1.1 Write "a failure after removing still returns what was removed" for `CleanUpWorktreesUseCase` and `RemoveWorktreeUseCase`, with every Git command after the first removal running out of time, and see both fail
- [x] 1.2 Return the branch step's failure as a kept branch in both use cases, forced deletion included; verify with 1.1 and with a test where the second of three branches fails, the others are deleted and Compose is taken down
- [x] 1.3 Report a removal or a prune that can't finish as a failure of its worktree; verify with a test for each, seen failing first
- [x] 1.4 Give each kept branch its outcome in `CleanupReport`; verify that `taxilane clean` and the app's notice show the reason, with tests for a branch that isn't merged, one that couldn't be checked and one Git refused to delete
- [x] 1.5 Update `docs/architecture/domain.md` and its Spanish page; verify with `mkdocs build --strict`

## 2. Judge the group again (#517)

- [x] 2.1 Write a test of the board where an agent appears in `api` after the group's dialog opens, and see it fail because `web` is removed
- [x] 2.2 Apply every repository's scan before judging and remove nothing when a worktree of the group must be kept; verify with 2.1 and with tests for uncommitted changes, a worktree already gone, last known agents after a failed scan and a cleanup that isn't of a group
- [x] 2.3 Show the notice with the worktree and the reason, in English and Spanish; verify with an interface test that it appears in the multirepo view and can be dismissed
- [x] 2.4 Update the architecture page of the interface, the desktop app guide and the multirepo guide in both languages; verify with `mkdocs build --strict`

## 3. Integration

- [x] 3.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`, and verify they pass
- [x] 3.2 Run `code-review high` on the change, fix what holds up and verify the tests still pass

## Workflow follow-up

- Archive the change, commit, push, merge `develop` into the branch and open the pull request against `develop` with "Closes #513" and "Closes #517".
