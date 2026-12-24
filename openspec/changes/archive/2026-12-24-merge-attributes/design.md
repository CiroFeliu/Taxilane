# Design

## Context

`holdsChangesOf` (`MergedChanges.kt`) asks `git merge-tree` whether merging a branch would change its target. A merge driver that resolves conflicts by itself can fold the branch's change away and leave the target's own tree, so the branch reads as merged and the cleanup deletes it. #436 took the attributes from the empty tree and emptied `core.attributesFile`, and #446 emptied `merge.default`. `$GIT_DIR/info/attributes` was accepted as a risk then, because Git reads it from the common Git directory in every worktree and has no option or variable to skip it.

Checked with Git 2.54 in a scratch repository, with `develop` editing a line the branch deletes:

| `.git/info/attributes` | Today | With the driver replaced |
|---|---|---|
| none | conflict | conflict |
| `merge=union` | clean, target's tree | conflict |
| `merge=keep`, with `merge.keep.driver=true` | clean, target's tree | conflict |

A branch whose changes the target holds gives a clean merge with the target's tree in every row, and two different edits of a binary file conflict in every row once the driver is replaced.

## Goals / Non-Goals

**Goals:**

- The same answer whatever merge driver `.git/info/attributes` names, and "not merged" when it can't be told.
- Squash-merged branches are still recognized in repositories that use merge drivers.

**Non-Goals:**

- Changing the comparison by patches used with an older Git: it doesn't run merge drivers.

## Decisions

### Replace the drivers instead of the attributes file

Git looks a driver's name up in the configuration before its built-in ones, so `-c merge.<name>.driver=<command>` replaces `union` and `binary` as well as the user's. The check:

1. Lists the configured drivers with `git config --null --name-only --get-regexp '^merge\..*\.driver$'`. Exit 1 means there are none. Any other failure means not merged.
2. Runs the same `merge-tree` with one `-c` for `union`, `binary` and each listed driver. A name that is in none of them already falls back to Git's text merge.

A driver name with `=` can't be passed through `-c`, which splits at the first one, so such a configuration reads as not merged.

The replacement is `git merge-file -q --marker-size=%L %A %O %B || { test $? -lt 128 || cat %O > %A; exit 1; }`: Git's text merge, run by the shell Git uses for drivers. It leaves the conflict markers a merge with several fork points needs, and every exit code other than 0 becomes a plain conflict. When `merge-file` can't merge (255, a binary file), the result is the original content, as in Git's built-in binary merge. Leaving one side's version there made a branch that kept that version read as merged when there are several fork points, which code review found and a test covers.

### Run the merge in the Git directory

Git runs a driver on temporary files it creates in the current folder. In the worktree they would show up as untracked files, and stay there if the merge is killed. The merge runs in the worktree's own Git directory instead (`--git-dir=.`), where `HEAD` is still the worktree's. The directory comes from the `rev-parse` the check already runs.

### A merge that times out reads as not merged

Each file with a driver that both sides changed starts a shell and a `git merge-file`: 300 of them take about 5 s, against 0.06 s for the built-in merge. With a pattern as wide as `* merge=union` and a very large divergence the merge can reach its 30 s limit. That reads as not merged instead of failing the status or the cleanup.

Alternatives considered:

- `false` as the replacement: simpler, but any file with a driver that both sides changed would conflict, so a squash-merged branch that touched a changelog with `merge=union` would never read as merged.
- Reading `.git/info/attributes` and answering "not merged" when it names a driver: the same loss for every branch, and one more parser.
- Running in a temporary Git directory that borrows the objects: ignores everything, but it writes a repository per check and loses shallow and partial clone settings.
- Listing the drivers only when the merge says "merged": saves the command for unmerged branches, but needs two merges. `git config` takes a few milliseconds.

### Tests and barrier

`MergedChangesRealGitTest` gains the regression cases, written first and seen failing, against real Git: `union`, a configured driver, and a merge with several fork points. The real-Git tests are the barrier: any other way of folding a change away through that file is one more case there.

## Risks / Trade-offs

- [`-merge` in `.git/info/attributes` names no driver, so nothing replaces it] → With one fork point it always conflicts, which is safe. With several fork points, Git takes the original content as the common one, and a branch that resolved the file back to that content can read as merged. Git does the same with any binary file and no attributes. Refusing every history with several fork points would stop recognizing merged branches for everyone, so it is accepted.
- [`git merge-file` and `merge-tree` use different diff algorithms] → Only for files with a driver; both are sound three-way merges, and a difference is a conflict in one of them for close edits.
- [One more process per check, and one per file with a driver that both sides changed] → Only for branches both ahead of and behind a target, and the timeout above bounds it.

## Migration Plan

None: no stored data changes. Rolling back is reverting the change.
