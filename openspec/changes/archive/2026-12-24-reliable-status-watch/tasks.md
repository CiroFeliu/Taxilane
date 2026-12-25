## 1. Reuse only good reads

- [x] 1.1 Write failing tests for a listing, a status, a main branch and bases that fail between two good reads, and for the system clock set back; verify they fail before the fix.
- [x] 1.2 Add `isComplete` to `GitRead`, reuse only complete reads, and measure their age with a `TimeSource`; verify the tests of 1.1 and the existing watch tests pass.
- [x] 1.3 Add the architecture rule against the system clock in `cli`; verify with its own tests.

## 2. Never list another repository's worktrees

- [x] 2.1 Write a failing test for `status --all` with a registered folder inside another repository; verify it fails before the fix.
- [x] 2.2 Check the folder in `ListWorktreesUseCase`, and teach the Git fake `--show-prefix`; verify with the contract battery on real Git and the fake.

## 3. Watch a multirepo folder

- [x] 3.1 Write the contract test of every variant of `status` over the three fixtures; verify the two multirepo ones fail before the fix.
- [x] 3.2 Split `ReadGroupsUseCase`, move the group status out of `TaxilaneCli.kt` and add the groups watch; verify the tests of 3.1 and new tests of what it reads again pass.
- [x] 3.3 Update the help, the guides and the architecture pages in both languages; verify with `mkdocs build --strict`.

## 4. Fix what the review found

- [x] 4.1 Write failing tests for a base that can't be resolved in time, a folder inside a submodule, a Git that is killed, a missing repository of the multirepo and a repository that can't be read when the watch starts; verify they fail before the fix.
- [x] 4.2 Fix them in `core` and `cli`; verify the tests of 4.1 pass.

## 5. Validate

- [x] 5.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.
- [x] 5.2 Run the built CLI's `status --all` and `--watch` over real repositories: a folder inside another repository and a multirepo folder.

## Workflow follow-up

- `code-review high` on the uncommitted change, fix what holds up, re-run the tests.
- Archive the change, updating the roadmap if it mentions this, then commit and push.
- Update with `develop`, then open the pull request against `develop` closing #474, #458, #475 and #456, and move them to In review.
