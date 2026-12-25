# Tasks

## 1. Merge as plain text whatever the drivers

- [x] 1.1 Add to `MergedChangesRealGitTest` the cases with `merge=union`, a configured driver and several fork points in `.git/info/attributes`, and a squash-merged branch that still reads as merged; verify the unmerged ones fail before the fix
- [x] 1.2 Replace the built-in and configured drivers in `MergedChanges.kt`, and verify those tests pass
- [x] 1.3 Cover in `MergedChangesTest` the listed drivers, a failed listing and a name that can't be replaced, update the use case tests that name the command, and verify they pass

- [x] 1.4 Run the merge in the Git directory, keep the original content of a binary file, and read a timeout as not merged; verify with a real-Git test of each of the first two and a unit test of the timeout

## 2. Documentation

- [x] 2.1 Describe the new step in `docs/architecture/domain.md` and `domain.es.md`, and verify both say the same

## 3. Integration checks

- [x] 3.1 Verify `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass

## Workflow follow-up

- Run the code review on the uncommitted change, archive this change, check the roadmap, and bring the branch up to date with `develop`.
- Open the pull request to `develop` with `Closes #455`.
