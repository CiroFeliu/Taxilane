# Design

## Context

`ReadWorktreeOverlapUseCase` groups by file what each worktree changes against its own base, commits and uncommitted work alike. `git merge-tree --write-tree` (Git 2.38) merges two commits without an index or a working tree and lists the files in conflict, but it only sees commits, and an agent's worktree is often uncommitted when it checks.

`MergedChanges.kt` already uses `merge-tree` for another question, whether a target holds a branch's changes. It's being changed in parallel because `.git/info/attributes` can name a merge driver that hides a conflict and Git has no option to skip that file. The same file would affect the answer here.

Checked with Git 2.54 in a scratch repository: a commit made from a copied index, with its objects in a temporary directory, merges as expected and leaves every file under `.git` unchanged; `git write-tree` runs the user's `post-index-change` hook unless `core.hooksPath` points elsewhere.

## Goals / Non-Goals

**Goals:**

- Tell, for each shared file and pair of worktrees, whether merging what they hold now would conflict.
- Say "can't tell", with the reason, instead of guessing.
- Leave worktrees, indexes, refs and the repository's objects untouched.

**Non-Goals:**

- The control tower's mark.
- Conflicts in files only one worktree changes, such as a folder one side renames and the other adds to.
- Whether each branch conflicts with its base: `taxilane overlap` is about other worktrees.
- Raising the minimum Git of the application.

## Decisions

### Merge the pairs of worktrees that share a file

Every pair of worktrees that shares a listed file is merged once, and each file takes its answer from the pair's result. With a target, only the pairs that include it are merged. `merge-tree` finds the merge base itself, so worktrees with different bases work the same.

A pair whose worktrees left the base at different commits can conflict because of what the base gained in between. It's still reported as a conflict of the pair: merging them does conflict.

Alternative: `git merge-file` for each file with its three versions. It works with older Git, but knows nothing of renames, modes or several merge bases, and would need the working tree's files converted by hand.

### Uncommitted changes go in a temporary commit

For each worktree of a pair:

1. `git rev-parse` gives the paths of its index, the repository's objects and its shallow file, and the object format.
2. The index is copied, with its modification time, to a temporary directory. `git add --all` and `git write-tree` run with `GIT_INDEX_FILE` on the copy and `GIT_OBJECT_DIRECTORY` on the temporary directory.
3. `git commit-tree` makes a commit of that tree on top of `HEAD`, also in the temporary directory.

The copied index keeps what Git knows of each file, so `add` costs what `git status` does. The modification time matters: Git uses it to spot files edited in the same second as the index.
The commands carry `core.hooksPath` on an empty folder, so no hook of the user runs, `core.splitIndex=false`, so no shared index is written next to the real one, `core.safecrlf=false`, so a line ending warning doesn't stop them, and `lfs.storage` in the temporary directory, so Git LFS doesn't store new files in the repository. `add` takes `--sparse`, or one new file outside a sparse checkout would fail the whole worktree.
The temporary directory is private to the user and is deleted when the command ends, also when it fails.

Alternatives:

- Answer "can't tell" for files with uncommitted changes: simple, but it's the common case for an agent about to open its pull request.
- `git stash create`: refreshes the real index and leaves out new files.
- Write the objects in the repository, as `MergedChanges.kt` does with its squash commit: it would leave copies of uncommitted files there until Git's next cleanup.

### The merge runs in an empty repository that borrows the objects

`git init --bare` in the same temporary directory, with `objects/info/alternates` pointing at the repository's objects. The merge reads no `.gitattributes`, no `.git/info/attributes` and no repository configuration; `GIT_CONFIG_GLOBAL`, `GIT_CONFIG_NOSYSTEM`, `GIT_ATTR_NOSYSTEM` and an empty `core.attributesFile` leave out the user's and the machine's. So no driver, a command chosen by the user, ever runs, and every merge is Git's text merge.
It avoids `--attr-source`, which would raise the minimum to Git 2.41, and the problem `MergedChanges.kt` has with `.git/info/attributes`.
A shallow clone's `shallow` file is copied, so its history ends where the clone's does. In a partial clone, an object that isn't on disk makes the merge fail and the answer is "can't tell": the command never downloads anything.

### A merge driver makes the answer "can't tell"

Ignoring drivers isn't enough: `merge=union` never conflicts, `-merge` always does, and a hosting service may apply neither. `git check-attr merge`, run in each worktree, reads every attributes file, and `merge.default` covers the files without the attribute. For a file both sides hold and changed differently since their common commit:

| `merge` attribute | Answer |
|---|---|
| unspecified, set or `text` | what the text merge says |
| unset (`-merge`, `binary`) or `binary` | conflict |
| any other name | can't tell, naming the driver |

Git calls no driver when only one side changed the file (a worktree stacked on another), when both hold the same content or when one deleted it, so those take the text merge's answer. `git diff-tree` from the common commit to each side tells them apart. `merge.text.driver`, which replaces the built-in merge under its own name, isn't looked at.

### A renamed file

When one side renames a file the other edits, the conflict is listed under the new name, which isn't a shared file. If the merge has conflicts in files the pair doesn't share, a shared file that either side no longer holds is reported as "can't tell", because it may have been moved. So is a file with a driver or `-merge` that one side no longer holds and the merge resolved: the new name's own attributes decide. Git doesn't say which file each one came from.

### The model and the outputs

`MergeForecast` is `Clean`, `Conflict` or `Unknown` with a typed reason: Git too old, a merge driver, a file one side moved, or a failure with Git's message. `OverlappingFile` gains the forecast of each pair, and its own is the worst of them: conflict, then unknown, then clean.

The text keeps the file and worktree lines, which scripts may read, and adds one line for each pair that isn't clean, or a single one when all are. The JSON adds `merge` (`conflict`, `clean` or `unknown`) and `pairs` to each file.

### Git 2.38

`git --version` is read once. Below 2.38, or when the version can't be read, nothing is copied and every pair is "can't tell". The application's minimum stays at 2.29.

### Failures stay in their pair

A worktree that can't be copied, a merge that fails (unrelated histories) or a command that times out makes "can't tell" of its pairs, with the first line of Git's message. The list of files, which doesn't depend on any of it, is always printed and the exit code stays 0.

### `FileManager.createTemporaryDirectory`

The domain has no way to ask for a temporary directory. The port gains one, implemented with `Files.createTempDirectory`, and its contract battery checks it on the adapter and on `InMemoryFileManager`.

### Tests and barrier

A real-Git test covers each row of the tables above and compares every file under `.git` and both working trees before and after. It's the barrier against a later change that writes in the repository. Unit tests with a scripted executor cover the failures. No exception is added to `ArchitectureExceptions.kt`.

## Risks / Trade-offs

- [Large new files that Git doesn't ignore are compressed into the temporary directory] → The time limit of a Git read bounds it, and the pair becomes "can't tell".
- [The user's clean filters run on new files too, and one other than Git LFS may write where it wants] → Without them the content wouldn't be what a commit holds. `git add` runs the same filters.
- [A new nested repository without commits makes `git add` fail] → That worktree's pairs are "can't tell", with Git's message.
- [A worktree in the middle of a merge or rebase] → Its files are taken as they are, conflict markers included.
- [The `git diff` that lists the files refreshes the real index when a file only changed its date] → It did so before this change, as `git status` does, and no content changes. Turning it off would list those files as changed.
- [Submodules both sides move] → Git can't look inside them from the temporary repository and reports a conflict.
- [Two worktrees that both conflict with their base, not with each other] → Out of scope; the pull request shows it.
- [More Git processes] → Five for each worktree in a pair and four for each pair, at most 8 at once. Worktrees that share nothing cost nothing more.

## Migration Plan

None: no stored data changes. Rolling back is reverting the change.
