# Tasks

## 1. Ask GitHub for merged pull requests

- [x] 1.1 Add `mergedPullRequests` to `GitHubClient`, `NONE` and `FakeGitHubClient`, and implement it in `CliGitHubClient`; verify with tests for merged, none, malformed ids, failure, timeout and missing `gh`
- [x] 1.2 Update the `GitHubClient` and `CliGitHubClient` sections of the architecture pages in both languages; verify with `mkdocs build --strict`

## 2. Recognize a recorded merge

- [x] 2.1 Write `MergedPullRequestsRealGitTest` with lines edited again and with conflicts resolved differently, for the status and for branch deletion, and see them fail
- [x] 2.2 Add `isMergedByPullRequest` and use it in `ReadWorktreeStatusUseCase` and `isContained`; verify with 2.1 and with a commit after the merge, a commit before the deletion, a merge not fetched, a merge into another branch and an unreadable record, all reading as unmerged
- [x] 2.3 Verify with the existing tests of `CleanUpWorktreesUseCase` and `RemoveWorktreeUseCase` that neither class had to change
- [x] 2.4 Update "Squash and rebase merges" and branch deletion in `docs/architecture/domain.md` and its Spanish page; verify with `mkdocs build --strict`

## 3. Record merges

- [x] 3.1 Add `RecordMergedPullRequestUseCase` with the eligibility rules and the check of the branch's last commit; verify with a test for each scenario of "Accept only a pull request that holds the branch's last commit" and "Ask GitHub only about published, unmerged branches"
- [x] 3.2 Remember the commits asked about and the last failure per repository; verify that repeated refreshes ask once, that a moved target asks again, and that a failure waits 10 minutes
- [x] 3.3 Expose one instance in `TaxilaneEngine`; verify with an engine test

## 4. `taxilane clean`

- [x] 4.1 Ask before selecting, in a repository and in a multirepo folder, from a new file, lowering the cap of `TaxilaneCli.kt` if it applies; verify with CLI tests that a merge not recorded yet is listed and, with `--yes --delete-branches`, removed with its branch
- [x] 4.2 Verify with CLI tests that without `gh` the output and exit code don't change, that a failure stops the remaining lookups, and that `taxilane status` never asks
- [x] 4.3 Update `docs/guide/cli.md` and its Spanish page; verify with `mkdocs build --strict`

## 5. Desktop app

- [x] 5.1 Launch the lookup after showing each status and read it again when a merge is recorded, from a new file, without going over the caps of `ProjectWorktrees.kt` and `AppContainer.kt`; verify with tests that the status shows before the answer, turns merged after it, and that an answer for an old list is discarded
- [x] 5.2 Update `docs/guide/desktop-app.md` and its Spanish page, saying what is asked to GitHub and when; verify with `mkdocs build --strict`

## 6. Integration

- [x] 6.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`, and verify they pass
- [x] 6.2 With the built CLI, run `taxilane clean` without `--yes` in a scratch clone of a public repository holding a branch of a squash-merged pull request whose lines changed again, and verify it is listed; then add a commit and verify it isn't
- [x] 6.3 Run `code-review high` on the change, fix what holds up and verify the tests still pass

## Workflow follow-up

- Archive the change and update the roadmap in both languages: remove the squash merge item of "Robustness", and add asking other hosts as a new bullet.
- Commit, push, merge `develop` into the branch and open the pull request against `develop`.
