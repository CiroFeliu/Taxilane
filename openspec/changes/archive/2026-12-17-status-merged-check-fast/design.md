# Design

## Context

`ReadWorktreeStatusUseCase` reads, for each worktree, Git's status, the divergence from its upstream, from the main branch and from its recorded base, the last commit date and, when the branch is both ahead of and behind a target, whether the target already holds its changes (`holdsChangesOf` in `MergedChanges.kt`). The CLI reads up to 8 worktrees at once; the agents, ports, bases and turns are read in parallel with them.

`holdsChangesOf` runs `git rev-list --cherry-pick --right-only --count <target>...<branch>` (rebase merge) and, when that finds unmatched commits, builds a squash commit of the branch on its fork point with `commit-tree` and runs the same count again (squash merge). `--cherry-pick` computes the patch id of the commits on both sides of the symmetric difference, so its cost grows with every commit the target gained since the branch forked and with the size of the files those commits touch. `DeleteMergedBranchUseCase` uses the same function.

### Measurements

Read-only, with `GIT_TRACE2_EVENT` for every Git process `status` starts and timing wrappers on `PATH` for `ps`, `lsof`, `herdr` and `orca`. The repository where #436 happens wasn't used; the figures come from synthetic repositories.

| Repository | `status --json` | Where the time goes |
|---|---|---|
| This repository, 6 worktrees | 0.9 s | `git status` 0.4-0.5 s each, in parallel; agents, ports and the rest under 0.05 s |
| 30,000 files, 9 worktrees up to 1,200 commits behind, one-line commits | 2.0 s | `git status` up to 1.0 s each; 16 `--cherry-pick` counts, 0.1-0.2 s each |
| 2,500 commits behind, each commit edits a 6 MB `project.pbxproj` | — | one `--cherry-pick` count 13 s; a squash-merged branch needs two (about 28 s, near the 30 s `GIT_READ` timeout) |
| Same repository | — | `git merge-tree --write-tree develop feature` 0.06 s, same answer for the unmerged and the squash-merged branch |

After the change, with the worktree's CLI build against the released 1.3.0 on the same repositories (same merged state for every worktree in both):

| Repository | 1.3.0 | This change |
|---|---|---|
| 2,500 commits behind with the 6 MB `project.pbxproj`, 3 worktrees (one squash-merged, one unmerged) | 26.2 s, four `--cherry-pick` counts adding up to 38.8 s of Git time | 0.5 s, two `merge-tree` runs adding up to 0.11 s |
| 30,000 files, 9 worktrees up to 1,200 commits behind | 2.4 s | 1.4 s, now dominated by `git status` |

Commits that touch a large project file are typical of iOS repositories (`project.pbxproj`), which matches the report: the worktrees far behind the main branch pay one or two of those counts each, and 8 of them at once on a loaded machine add up to the 38-57 s reported. Git's status, the divergence counts, the ports and the agents are not the cause.

## Goals / Non-Goals

**Goals:**

- The merged check costs about one merge of the branch's own changes, whatever the target's history since the fork.
- No branch whose changes the target doesn't hold reads as merged (cleanup and branch deletion rely on it).

**Non-Goals:**

- Making `git status` faster in large working trees (untracked cache, fsmonitor): it isn't the cause, and it's the user's Git configuration.
- Changing how many worktrees are read at once, the signature of `engine.readWorktreeStatus`, or the CLI's output. `status --all`/`--watch` (#432) and `status <path>` (#433) build on the same reading unchanged.
- Reporting which step is slow (the issue's alternative): with the check bounded there is no step left to report.

## Decisions

### Ask Git whether merging the branch would change the target

`holdsChangesOf(target, branch)` becomes:

1. `git merge-base <target> <branch>` gives the fork point; without one, not held.
2. `git rev-parse --show-object-format <fork>^{tree} <branch>^{tree} <target>^{tree}`: the repository's object format and the three trees. When the branch's tree equals its fork point's, its whole change cancels out: not held (the "Commits that cancel out" scenario).
3. `git --attr-source=<empty tree> -c core.attributesFile= -c merge.renormalize=false merge-tree --write-tree <target> <branch>`. Exit 0 with the target's tree on its first line: held. Exit 0 with another tree, or exit 1 (conflicts): not held.

This covers squash and rebase merges, several squash merges of the same branch, and merges whose conflicts were resolved the branch's way. Its cost is a three-way merge of the files both sides changed, so it doesn't grow with the number of commits.

Alternatives considered:

- Bounding the patch comparison to the target's commits after the branch's last commit (`^<commit>` on the left side): fast for recent branches, but an old unmerged branch pays again for months of history. The maintainer chose merge-tree alone over merge-tree with this fallback.
- Caching the answer by (branch, target) commit ids: the one-shot CLI would need it on disk, and the first read after every push to the target would still be slow.
- `git cherry`: the same patch-id comparison, with the same cost.

### Merge without the repository's attributes

Code review found that `merge-tree` honours `.gitattributes` merge drivers: with `merge=union` (common on `*.pbxproj`) or a custom `ours` driver, a branch that deletes a line develop edited merges cleanly into develop's own tree, so it would read as merged and cleanup would delete its branch. The merge reads attributes from the empty tree (`--attr-source`, its id taken from the object format, SHA-1 when the format is unknown), empties `core.attributesFile` and turns off `merge.renormalize`, so it is a plain text merge and that case conflicts. A real-Git regression test reproduces it. `.git/info/attributes` can't be turned off from the command line; a merge driver set there still applies, which is a local, deliberate setting.

### Keep the patch comparison for Git older than 2.40

`merge-tree --write-tree` exists since Git 2.38 and `--attr-source` since 2.40; Taxilane accepts Git 2.29. Any exit code other than 0 or 1 (an older Git rejects the option with a usage error) falls back to the current `--cherry-pick` path, unchanged.

### Accept the case it no longer recognizes

A branch squash-merged into the target whose lines the target changed again afterwards conflicts in the merge, so it reads as not merged, where today it reads as merged. The error is on the safe side: such a worktree isn't offered for cleanup and its branch isn't deleted as merged; the user removes it by hand. The spec states it in a scenario.

### Writing objects

Like `commit-tree` today, `merge-tree --write-tree` writes the merged trees and blobs to the object database. It doesn't touch the index or take Git's optional locks, so "Read statuses without writing to the repository" holds as it is specified.

### Tests and barrier

- Regression test, written first and seen failing: a `MergedChangesTest` scenario where Git supports `merge-tree` asserts that the check runs `merge-base`, `rev-parse` and `merge-tree` and never `rev-list --cherry-pick`. Today's code fails it because it starts with the count. That command-level assertion is the barrier: a timing test against a large real repository would be slow and flaky on CI, so it isn't automated, and the measurements above stay here.
- Scenarios with a fake executor for each outcome (held, other tree, conflict, cancel out, no fork point, older Git falling back to the current path).
- A real-Git test (`ProcessBuilderShellCommandExecutor`, isolated global config as in `RealGitContractTest`) with a squash merge followed by more commits, a rebase merge, an unmerged branch, commits that cancel out, a `merge=union` driver folding a change away, and a squash merge whose lines were edited again, so the reading of Git's output is checked against Git itself. CI runs Git 2.43 or later on Ubuntu and macOS.

## Risks / Trade-offs

- [The case above now reads as not merged] → Safe side for cleanup; documented in the spec; the worktree is removed by hand.
- [A Git older than 2.40 stays slow] → Same behaviour as today; `doctor` keeps 2.29 as the minimum, and the docs don't need to change.
- [A merge driver in `.git/info/attributes` folds a branch's change away] → It can't be disabled per command; it's a local setting the user chose, and the in-repository `.gitattributes`, where projects set drivers, is ignored.
- [`merge-tree` on a huge conflicting file is slow] → It merges only the files both sides changed, once per target; measured at 0.06 s with a 6 MB file changed on both sides.

## Migration Plan

None: no stored data or output changes. Rolling back is reverting the change.
