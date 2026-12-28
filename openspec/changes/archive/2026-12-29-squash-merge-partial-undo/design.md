# Design

## Context

See proposal.md for the bug. `holdsChangesOf` (`MergedChanges.kt`) answers "merged" when `git merge-tree --write-tree <target> <branch>` is clean and gives the target's tree. Git takes the fork point as the base of that merge, so for each region it only sees three states: the fork point's, the target's and the branch's last one. A region the branch changed and put back equals the fork point's, so it counts as untouched and the target's version stays, whether the target changed it on its own or took it from an earlier state of the branch.

Constraints:

- A false "merged" deletes work; a false "unmerged" leaves a worktree to remove by hand. Every doubt resolves to unmerged.
- The app reads statuses every 3 s, and the archived `status-merged-check-fast` change removed a cost that grew with the target's history. The usual squash-merged branch must not pay more merges than today.
- `ReadWorktreeStatusUseCase` and `isContained` call `holdsChangesOf` and must not change.

### What was checked

With Git 2.54 in scratch repositories:

| Question | Result |
|---|---|
| The issue's steps, and the same with two lines of one file | `merge-tree` from the fork point gives the target's tree |
| The same merge with the squashed commit's tree as `--merge-base` | clean, with another tree |
| Does `--merge-base` take a tree? | Yes with 2.54. The option exists since Git 2.40 and takes a tree since 2.45; before, only a commit |
| A branch that merged `develop`, was squash-merged, and whose target changed again a line `develop` had changed before that merge, with the branch's first commit as base | conflict, although nothing was undone |
| The same, with `merge-tree <fork point> <that commit>` as base | clean, the target's tree |

## Goals / Non-Goals

**Goals:**

- No state of the branch that the target holds and the branch moved away from reads as merged.
- A squash-merged branch whose target didn't change the branch's files costs two short Git commands more than today, and no extra merge.

**Non-Goals:**

- Telling a branch that restored lines the target later changed on its own from the bug. Both read as unmerged.

## Decisions

### Repeat the merge from each state of the branch the target could hold

The merge from the fork point misses the bug because the fork point isn't the state the target took. With the squashed state as base, the same merge sees the undo as a change of the branch that the target lacks. Which state was squashed isn't known, so every candidate is tried, and the branch reads as merged only when all of them leave the target unchanged. An extra base can only turn "merged" into "unmerged", so the choice of candidates can't add a false "merged".

After the merge from the fork point leaves the target's tree:

1. `git log --format=%x01%H --no-show-signature -c -z --no-renames --ignore-submodules=none --name-only <fork point>..<branch>` lists the branch's commits with the files each changed. `-c` lists, for a merge commit, the files that differ from all its parents, so every state of a file in the branch's history appears with the commit that produced it.
2. `git diff -z --no-renames --ignore-submodules=none --name-only <branch> <target>` lists the files where the target differs from the branch.
3. With no file in both lists, the branch reads as merged, as today. A file the branch never changed has no state to hold, and a file where the target equals the branch has nothing undone.
4. Otherwise, each commit that changed a file of both lists is a candidate. For each one, `merge-tree --write-tree <fork point> <commit>` gives that commit brought up to date with the fork point, `git commit-tree <that tree> -m base` a commit for it, and `merge-tree --write-tree --merge-base=<that commit> <target> <branch>` must be clean and give the target's tree. Candidates that give the same tree are merged once, and one that gives the branch's own tree is skipped, since merging the branch from itself changes nothing.

Both lists are read with `-z`, so file names arrive as they are, and the executor's trimming of trailing whitespace can't drop a name made of spaces. With `-z`, Git puts a line feed before the first file of a commit that isn't a merge, so a name is looked up with and without it. Every merge uses the same flags as the first one (no attributes, drivers replaced by the text merge) and runs in the Git directory.

Any other outcome reads as unmerged: another tree, a conflict, a timeout of any of these commands, or a failed `log`, `diff`, `commit-tree` or merge.

Alternatives considered:

- The commit itself as base, without bringing it up to date. A commit made before the branch merged its target holds old versions of the target's files, and the merge conflicts wherever the target changed the same lines before and after. That is the fourth row of the table, a common workflow that reads as merged today.
- Only the commits that descend from the fork point. It avoids that problem but misses a state squashed from a commit made before the branch merged its target.
- Resolving conflicts in favour of the target (`-X ours`), to accept a line the branch restored and the target changed on its own. An undone line next to one the target changed forms a single conflict, which would be resolved to the target and hide the undo.
- Reading the branch as unmerged whenever both lists share a file, with no further merge. It would stop recognizing a squash merge once the target changes any file the branch touched, which the spec promises ("Squash merge of a file with a merge driver").
- One merge per commit of the branch, without the lists. Every squash-merged branch would pay it on every status read.

### A cap on the candidates

More than 50 distinct candidates read as unmerged without merging. Each costs two merges, on every status read until the worktree is cleaned up. A branch with that many commits on files the target changed afterwards is rare, and its pull request can still prove the merge.

### A new file

The check goes in `UndoneChanges.kt` beside `MergedChanges.kt`, which keeps one call. `mergeAsPlainText` takes the merge's own arguments so both files build the same command.

### A commit for each base

Git from 2.40 to 2.44 accepts `--merge-base` only with a commit, and Ubuntu 24.04 ships 2.43. So each base tree gets a commit with no parents, built with `commit-tree` and the fixed author, committer and date of `SQUASH_COMMIT_ENVIRONMENT`: the same tree always gives the same object, written once. Every Git that reaches this check (2.40 or later) then runs the same commands, which the real-Git tests cover. The patch comparison used below 2.40 already reads the bug as unmerged, and doesn't change.

Alternative considered: the tree itself as base, which Git takes since 2.45, reading the branch as unmerged with an older one. It was the first plan; the cross review pointed out that the tests, and squash merges recognized today, would fail with Git 2.43.

### Changes after the reviews

- File names are read with `-z` and never filtered as blank: a file named with a space was dropped from both lists, and undoing it read as merged.
- Both lists pass `--ignore-submodules=none`: with `ignore = all` in `.gitmodules` or `diff.ignoreSubmodules`, a submodule was in neither list, and undoing its change read as merged.
- A timeout of `log`, `diff` or `commit-tree` reads as unmerged instead of failing the whole status, as the spec's "The states can't be compared" requires.

### Tests and barrier

- `MergedChangesRealGitTest`, seen failing first: "a squash-merged branch that then undoes part of its change isn't merged", with the issue's two files and with two lines of one file. These are the barrier.
- In the same class, cases that must keep reading as merged: drafts squash-merged while the target changed the same file, and a branch that merged its target before the squash while the target changed again a line of that file. And one that now reads as unmerged: lines put back that the target changed on its own.
- `MergedChangesTest`, with the fake executor: no shared file runs no extra merge; each candidate is brought up to date and merged; duplicates and the branch's own tree are merged once or skipped; another tree, a conflict, a timeout, a failed `log`, `diff` or update, and the cap read as unmerged.
- No new `@Serializable` class, use case default, exception entry or length cap.

## Risks / Trade-offs

- [A branch that restored lines the target later changed on its own, or lines next to ones the target changed, stops reading as merged] → Safe side; stated in the spec and the guides; a recorded pull request recognizes it.
- [A commit that conflicts with the fork point is brought up to date with the conflict markers in its tree] → The markers differ from both sides, so those regions read as unmerged only where the target and the branch differ.
- [A squash-merged branch with candidates pays two merges and a `commit-tree` for each on every read] → Only when the target changed a file the branch touched, and capped at 50.
- [A file named with the byte 0x01 followed by an object id would be read as a commit of the log] → Such a name isn't expected; the commit doesn't exist, so bringing it up to date fails and the branch reads as unmerged when one of its files is shared.

## Migration Plan

None. Rolling back is reverting the change.
