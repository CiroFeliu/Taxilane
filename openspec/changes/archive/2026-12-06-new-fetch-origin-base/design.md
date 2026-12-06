# Design

## Context

`taxilane new <id>` resolves its start point with `ResolveStartPointUseCase` (`git rev-parse --verify --quiet <ref>^{commit}` in the working directory, `ref` being `--from` or `HEAD`) and passes the commit to `git worktree add --no-track … -b <branch> <commit>`. `--fetch` only runs `FetchRemoteUseCase` first, so a local `develop` behind `origin/develop` still yields the local commit (see proposal.md - Why).

The desktop dialog does the same with its "Start from" ref, resolved in the base repository after its optional fetch; without a ref it passes no start point and Git uses the base repository's `HEAD`. With the fetch on, it resolves `HEAD` explicitly instead, so the comparison applies to the current branch too.

`CreateGroupUseCase` resolves each repository's base with `ResolveMainBranchUseCase`, which prefers `origin/<name>` whenever that ref exists, so a group already starts at `origin/<base>` (fresh after `--fetch`), as its spec requires.

## Goals / Non-Goals

**Goals:**

- After a fetch, never start from a local branch that is only behind its `origin` counterpart.
- Never drop local commits silently: when the local branch has commits `origin` lacks, keep it and say so.

**Non-Goals:**

- Changing behaviour without a fetch: the user may want the local state on purpose, and without fetching `origin/B` may itself be stale.
- Updating the local branch (`git pull`/fast-forward) in the main checkout: Taxilane doesn't touch the user's checkout.
- Changing the group path, which already starts at `origin/<base>` (a local `<base>` ahead of `origin` is ignored there by design, since the group's spec defines it that way).
- A desktop notice for the ahead/diverged cases, or a dedicated no-commits message when the desktop app resolves `HEAD` in an empty repository with the fetch on (it shows `StartPointNotFound`, a rare case), or a new field in `taxilane new --json`: the CLI note goes to standard error; both can follow if asked for.

## Decisions

### Compare the local branch with `origin/<same name>`

A start ref that resolves (`git rev-parse --symbolic-full-name`) to `refs/heads/B` is compared with `refs/remotes/origin/B`. `origin` is the remote `--fetch` fetches, and `ResolveMainBranchUseCase` already pairs branches with `origin/<name>` the same way.

Alternative: the branch's configured upstream (`B@{upstream}`). Rejected: the upstream may be another remote that `--fetch` didn't update, or unset for a branch that does exist on `origin`.

### Ahead and diverged keep the local branch

- Behind (`git merge-base --is-ancestor B origin/B` succeeds and they differ): start at `origin/B`.
- Ahead (`origin/B` is an ancestor of `B`): start at `B`, note it, because those commits are the user's unpushed work the new change probably builds on.
- Diverged (neither is an ancestor): start at `B` and warn that `origin/B`'s new commits are missing.

Alternatives for diverged: fail and ask for `--from`, or start at `origin/B`. Failing blocks a common situation (a local merge not yet pushed) for no gain, and `origin/B` would silently drop local commits; keeping local plus a warning is the least surprising and the user can redo it with `--from origin/B`.

### One fetch-aware resolution in `core`, shared by the CLI and the desktop app

`ResolveStartPointUseCase` gains `afterFetch(directory, ref): Result<FetchedStartPoint>`, returning the commit plus, when a comparison happened, the local branch, its `origin` ref and how they relate (`BEHIND`, `AHEAD`, `DIVERGED`; equal gives no comparison). Unknown refs fail with `StartPointNotFound` as today. The result model lives in `domain/model`. The CLI prints one note per non-equal relation before the existing "branched at" line; the desktop app only takes the commit.

The comparison is best effort: when one of its Git calls fails (a timeout, or `merge-base --is-ancestor` exiting with more than 1, as in a shallow clone), the start point is the ref's own commit with no comparison, rather than failing a creation that would work without `--fetch`. The CLI prints the note only after the worktree is created and not with `--json`, next to the existing "branched at" line, which names `origin/B` when the branch moved there.

The recorded base branch (`gh-merge-base`) is unchanged: it is still the branch name `B`, whichever commit the branch starts at.

## Risks / Trade-offs

- [Two extra `git merge-base --is-ancestor` calls per `new --fetch`] → Local and cheap; skipped when the refs are equal or there's no `origin/B`.
- [A user who wanted the stale local commit with `--fetch`] → Unlikely given what `--fetch` is for; `--from <commit>` still pins any commit.
- [`TaxilaneCli.kt` is near its length cap] → The CLI change is a handful of lines; the note texts go in their own small file.
