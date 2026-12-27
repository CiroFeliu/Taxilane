# Design

## Context

`holdsChangesOf` (`MergedChanges.kt`) decides from the files alone: a branch is merged when merging it into the target changes nothing. `ReadWorktreeStatusUseCase` and `deleteBranchIfContained` use it after ancestry fails. The archived `status-merged-check-fast` change accepted the two cases of this proposal as unrecognized.

Constraints:

- A false "merged" makes `taxilane clean --yes --delete-branches` delete work; a false "unmerged" only leaves a worktree to remove by hand. Every doubt resolves to unmerged.
- The app reads statuses every 3 s when focused, and `taxilane status` is run often by agents.
- `CleanUpWorktreesUseCase` and `RemoveWorktreeUseCase` are being changed in another branch. Both delete branches through `deleteBranchIfContained(executor, config, branch, mainBranch)`, which has no GitHub port.
- `TaxilaneCli.kt` and `ProjectWorktrees.kt` are length-capped, and `AppContainer.kt` is exactly at its cap.

### What was checked

Read-only, against public repositories with `gh` 2.108:

| Question | Result |
|---|---|
| `gh pr list --head <name> --state merged --limit 10 --json number,headRefOid,commits,mergeCommit` | 1.1-1.7 s |
| Does a later push move a merged pull request's `headRefOid`? | No: `Homebrew/brew#22683` keeps its head although its branch is now 1,535 commits ahead |
| No remote, or a remote that isn't GitHub's | exit 1; 0.1 s for the GitLab remote |
| Refused connection | exit 1 in 0.1 s |
| No session | exit 4 |
| Does `branch.<name>.*` follow the branch? | `git branch -m` moves it and `git branch -D` removes it |

## Goals / Non-Goals

**Goals:**

- Reading a status stays local and read-only.
- Deletion checks the evidence again at the moment of deleting, with Git only.

**Non-Goals:**

- Remembering negative answers on disk.

## Decisions

### Ask GitHub, behind the existing port

`GitHubClient` gains `mergedPullRequests(directory, branch): List<MergedPullRequest>?`, where `MergedPullRequest` has the commits (`headRefOid` plus `commits[].oid`) and the merge commit. `null` means it couldn't be asked; an empty list means there is none. Ids that aren't hexadecimal object ids are dropped, since they end up as Git arguments. `gh` lists a pull request's first 100 commits; `headRefOid` covers the usual case of a longer one.

Alternative considered: finding the squash in the target's history, by testing whether some commit of the target held the branch's changes. It works offline and for any host, but it doesn't recognize conflicts resolved differently, and it costs one merge per commit of the target that touched the branch's files, which is the cost `status-merged-check-fast` removed.

Alternative considered: `GET /commits/<sha>/pulls`. It avoids the branch name, but whether it still lists a pull request after the commit was force-pushed out of it wasn't established, and that would be a false "merged".

### Three facts make a merge

1. The branch's tip is one of the commits of a merged pull request, so all its history is in that pull request.
2. The branch still points at that tip when the evidence is used. A status checks the worktree's `HEAD` instead, since the worktree may have switched after being listed.
3. The merge commit is the target or an ancestor of it (`git merge-base --is-ancestor`), for each target separately.

The second fact covers commits made after the merge, local or pushed. The third covers a target not fetched yet, a pull request merged into another branch, and a target whose history was rewritten. Uncommitted changes already keep a worktree out of cleanup.

### Record the evidence in the branch's Git config

The record is `branch.<name>.taxilane-merged-pr = <tip> <merge commit>`, beside `gh-merge-base`. `isMergedByPullRequest(executor, directory, branch, target)`, in a new `MergedPullRequests.kt`, reads it and checks facts 2 and 3. `ReadWorktreeStatusUseCase.holdsChanges` and `isContained` call it when `holdsChangesOf` says no, so the two removal use cases get the rule without changing. It costs up to three short Git commands, only for diverged branches Git reads as unmerged; without a record, one.

It is written once per merge, by the lookup and never by a status read, so "Read statuses without writing to the repository" holds. The Git config isn't among the entries `ReadGitMetadataFingerprintUseCase` watches, so the write doesn't trigger a reload. A failed write means the merge isn't recorded, and the branch stays unmerged.

Alternative considered: a file in `~/.taxilane`. It needs a store, a schema, pruning of branches that no longer exist, and a new port in both removal use cases.

### The lookup is a separate step after the status

`RecordMergedPullRequestUseCase(repository, MergeLookup(worktree, status, mainBranch, base))` decides whether to ask, asks, and records, returning whether it recorded a merge. It records one only when a target already contains the merge commit, so a branch with pull requests merged into several branches keeps the one that counts. When it returns `true` the caller reads the status again. Eligible worktrees are those in the spec; the remote name comes from `branch.<name>.merge`, with `branch.<name>.remote` set and other than `.`. A branch that tracks its base or the main branch, as `git worktree add -b x <path> origin/develop` leaves it, is asked about by its own name when that remote branch exists, and not at all otherwise. `status.upstream` can't be used, because it is `null` once the remote branch is pruned.

One instance lives in `TaxilaneEngine`. It runs at most 4 lookups at once, and remembers in memory:

- Per branch, the commits of the branch, its base and the main branch when it was last asked. While they don't change, the answer can't make the branch merged: fact 3 needs a merge commit the local target already had at that moment. That is why no timer is needed for negative answers.
- Per repository, when a lookup last failed: none is made for 10 minutes, the interval the Orca board uses. A lookup waiting for its turn checks it again, so 20 branches without network wait for one limit.

A lookup that is cancelled, fails or can't write its record forgets the commits, so it is tried again. Records are written one at a time, because Git doesn't wait for a locked config file.

Callers:

- **App**: `ProjectWorktrees.readStatus` sets the state, then launches the lookup and reads again if it recorded something, with the list shown at that moment, so a refresh during the lookup doesn't lose the answer. The logic goes in a new file with one dispatch line in `ProjectWorktrees.kt`. `HeadlessAppUseCases` moves out of `AppContainer.kt` to a file of its own to make room, and the cap goes down with it.
- **`taxilane clean`**: a new file in `cli` wraps the status reading for `cleanRepository` and `cleanGroups`. It reads statuses as today, asks about the eligible ones, and reads again the recorded ones. `cleanRepository`'s reading moves out of `TaxilaneCli.kt`.

### `taxilane status` doesn't ask

Asking would add one or two seconds to every one-shot run, since a new process has no memory, and make the output depend on the network. The cost is that `status` can say unmerged for a branch `clean` then lists. It agrees again from that `clean`, or from the app's first refresh, on.

Alternative considered: asking there too, with negative answers kept on disk. It needs the store discarded above.

### Tests and barrier

- `GitHubClient`'s parsing: canned `gh` output for merged, none, malformed ids, failure, timeout and missing `gh`.
- `MergedPullRequestsRealGitTest`, with real Git and a fake `GitHubClient`: both cases of the proposal, seen failing first; a commit after the merge; a merge not fetched; a merge into another branch; and deletion after a late commit. These are the barrier against a false "merged".
- `RecordMergedPullRequestUseCase` with fakes: each eligibility rule, one lookup over repeated refreshes, a new one after a target moves, and the wait after a failure.
- No new `@Serializable` class, use case default or exception entry.

## Risks / Trade-offs

- [The app now contacts GitHub in the background for anyone with `gh` signed in, where only the Orca board did] → Only names of published branches are sent, to the host of their own remote. The guides say so.
- [A merge later reverted in the target still reads as merged] → Same as a merge by ancestry today; the commits stay in the pull request.
- [A repository with frequent fetches asks once per unmerged published branch and fetch] → 20 branches and a fetch every 5 minutes are 240 lookups an hour, against GitHub's limit of 5,000 points an hour.
- [`git config` finds the config file locked] → The merge isn't recorded and the next refresh, or the next `clean`, tries again.
- [`taxilane remove --delete-branch` right after a merge nobody recorded keeps the branch] → Same as today, and the message already explains it.

## Migration Plan

None. The Git config key is ignored by earlier versions and by Git, and disappears with the branch.
