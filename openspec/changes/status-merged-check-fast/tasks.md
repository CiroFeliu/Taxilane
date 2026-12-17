## 1. Merged check

- [ ] 1.1 Add to `MergedChangesTest` the regression scenario where Git supports `merge-tree`: the check runs `merge-base`, `rev-parse` of the three trees and `merge-tree --write-tree`, and never `rev-list --cherry-pick`; run it and see it fail on today's code
- [ ] 1.2 Rewrite `holdsChangesOf` in `MergedChanges.kt` as in the design (fork point, cancel-out by tree, `merge-tree --write-tree` compared with the target's tree, conflicts as not held), keeping today's patch comparison as the path for any `merge-tree` exit code other than 0 or 1; `MergedChangesTest` covers held, other tree, conflict, cancel out, no fork point, unreadable trees and the older-Git fallback, and passes
- [ ] 1.3 Update `ReadWorktreeStatusUseCaseTest` and `DeleteMergedBranchUseCaseTest` (and `CleanUpWorktreesUseCaseTest` if it scripts the old commands) to the new commands; `./gradlew :core:test` passes

## 2. Real Git

- [ ] 2.1 Add a real-Git test of `holdsChangesOf` with an isolated global config: squash merge followed by more commits, rebase merge, squash of two branches together, unmerged branch, commits that cancel out, and a squash merge whose lines the target edited again (not held); it passes with the local Git and on CI

## 3. Docs

- [ ] 3.1 Rewrite "Squash and rebase merges" in `docs/architecture/domain.md` and `domain.es.md` for the merge-based check, its older-Git fallback and the case it doesn't recognize, and fix the squash example of **Remove** in `docs/guide/desktop-app.md` and `.es.md` if it no longer holds; `mkdocs build --strict` passes

## 4. Verification

- [ ] 4.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass
- [ ] 4.2 Measure the worktree's CLI build with `GIT_TRACE2_EVENT` on the synthetic repositories of the design (the 9-worktree one and the large `project.pbxproj` one with a squash-merged branch) and record the before/after figures in the design

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive with `/openspec-archive-change`; update `docs/roadmap.md` and `.es.md` line about squash merges after conflict resolution or with other branches (now recognized; the GitHub-based idea stays for the edited-again case).
- Implementation commit, push, update with `develop`, PR `--base develop` assigned to CiroFeliu with `Closes #436`, issue to In review.
