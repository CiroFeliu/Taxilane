# Tasks

## 1. Reproduce the bug

- [ ] 1.1 Add to `MergedChangesRealGitTest` "a squash-merged branch that then undoes part of its change isn't merged", with the issue's two files and with two lines of one file; verify that both fail before the fix

## 2. Check the states the target could hold

- [ ] 2.1 Add `UndoneChanges.kt` with the check of the design (files in both lists, candidates brought up to date, merge from each, cap) and call it from `holdsChangesOf` after the merge from the fork point; verify that the tests of 1.1 pass
- [ ] 2.2 Add to `MergedChangesRealGitTest` the cases that keep reading as merged (drafts with the target changing the same file, a branch that merged its target before the squash) and the restored lines the target changed on its own, which read as unmerged; verify that they pass together with every existing test of the class
- [ ] 2.3 Cover every path in `MergedChangesTest` with the fake executor: no shared file without extra merges, candidates merged once, the branch's own tree skipped, and another tree, a conflict, a timeout, a failed `log`, `diff` or update and the cap reading as unmerged; verify with `./gradlew :core:test koverVerify`
- [ ] 2.4 Verify with the existing tests of `ReadWorktreeStatusUseCase`, `DeleteMergedBranchUseCase`, `CleanUpWorktreesUseCase` and `RemoveWorktreeUseCase` that none of those classes had to change, adjusting only the commands their fakes answer

## 3. Documentation

- [ ] 3.1 Update "Squash and rebase merges" in `docs/architecture/domain.md` and its Spanish page with the new steps, their cost and the Git versions; verify with `mkdocs build --strict`
- [ ] 3.2 Update the notes on squash merges in `docs/guide/cli.md` and `docs/guide/desktop-app.md` and their Spanish pages: a commit that undoes part of a merged change keeps the branch, and so do restored lines the target changed; verify with `mkdocs build --strict`

## 4. Integration

- [ ] 4.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; verify that all pass

## Workflow follow-up

- Run `code-review high` and the cross review, and fix what holds up.
- Archive the change and check the roadmap before opening the pull request to `develop` with `Closes #557`.
