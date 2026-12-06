# Proposal

Issue: #364 (https://github.com/CiroFeliu/Taxilane/issues/364)

## Why

`taxilane new --fetch` fetches from `origin` but then branches from the local commit of the start ref (the working directory's `HEAD` by default), even when the local branch is behind the `origin` branch it was just updated from. The new worktree starts out of date and has to be rebased, which defeats the point of `--fetch`.

## What Changes

- With `--fetch`, when the start ref (the working directory's `HEAD`, or `--from <ref>`) is a local branch `B` and `origin/B` exists after the fetch, `taxilane new` compares them:
  - `B` behind `origin/B`: the new branch starts at `origin/B`, and standard error says so.
  - `B` equal to `origin/B`: no change.
  - `B` ahead of `origin/B`: the new branch starts at the local `B`, so its unpushed commits are kept, and standard error says so.
  - `B` diverged from `origin/B`: the new branch starts at the local `B`, and standard error warns that it lacks `origin/B`'s new commits.
- The desktop app's "Fetch from origin first" option resolves its start point the same way, so a local branch chosen in "Start from" (or the base repository's `HEAD`) gets the same treatment.
- Without `--fetch`, a start ref that isn't a local branch (a remote branch, tag, commit or detached `HEAD`), or a local branch without an `origin` counterpart, nothing changes.
- The multirepo group path (`taxilane new <id> --repos … --fetch`) already branches from `origin/<base>` and is left as it is.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `command-line-tool`: adds "Start from origin after a fetch on the command line", for a local start branch behind, ahead of or diverged from `origin`.
- `worktree-workspace`: adds "Start from origin after a fetch in the desktop app", the same rule for the desktop dialog.

## Impact

- `core`: `ResolveStartPointUseCase` gains a fetch-aware resolution and a small result model.
- `cli`: `taxilane new` uses it when `--fetch` is given and prints the note on standard error.
- `desktopApp`: the create-worktree flow uses it when the fetch option is on.
- Docs: `docs/guide/cli.md`/`.es.md` (`--fetch`) and `docs/architecture/domain.md`/`.es.md` (`ResolveStartPointUseCase`).
