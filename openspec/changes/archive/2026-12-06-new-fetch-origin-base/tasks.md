# Tasks

## 1. Core: fetch-aware start point

- [x] 1.1 Write the regression test first in `core` (`ResolveStartPointUseCaseTest`): a local `develop` behind `origin/develop` resolves, after a fetch, to `origin/develop`'s commit; see it fail before the fix
- [x] 1.2 Add the `FetchedStartPoint` model (commit, local branch, origin ref, relation `BEHIND`/`AHEAD`/`DIVERGED`) in `domain/model` and `ResolveStartPointUseCase.afterFetch(directory, ref)`; verify tests for behind, ahead, diverged, equal, no `origin/B`, tag/commit/detached `HEAD`, unknown ref and option-like ref pass
- [x] 1.3 Keep `core` at 100% lines and within its branch rule (`./gradlew :core:test :core:koverVerify`)

## 2. CLI: `taxilane new --fetch`

- [x] 2.1 Write the CLI regression test first (`TaxilaneCliTest`): `new TASK-123 --fetch` on a `develop` behind `origin/develop` runs `git worktree add` with `origin/develop`'s commit; see it fail before the fix
- [x] 2.2 Use `afterFetch` in `taxilane new` when `--fetch` is given (with `--from` or `HEAD`), print the behind/ahead/diverged note on standard error from a texts file of its own, and keep the recorded base branch; verify tests for each note, `--from develop`, and no change without `--fetch`
- [x] 2.3 Keep `cli` at 100% lines and branches, and `TaxilaneCli.kt` within its cap (`./gradlew :cli:test :cli:koverVerify` and the architecture tests)

## 3. Desktop app

- [x] 3.1 Use the fetch-aware resolution in the create-worktree flow when "Fetch from origin first" is on (start ref or `HEAD`); verify with a `ProjectWorktrees` test that a local `develop` behind `origin/develop` starts at `origin/develop`, and that without the option nothing changes

## 4. Docs

- [x] 4.1 Update `--fetch` in `docs/guide/cli.md` and `docs/guide/cli.es.md`, and `ResolveStartPointUseCase` in `docs/architecture/domain.md` and `docs/architecture/domain.es.md`; verify both languages say the same

## 5. Integration

- [x] 5.1 Run `./gradlew test koverVerify` and check it passes
- [x] 5.2 Check the group path still starts at `origin/<base>` with `--fetch` (existing `CreateGroupUseCaseTest`)

## Workflow follow-up

- Run `code-review high` on the change and fix what holds up.
- Archive the change, update the roadmap if it applies, make the implementation commit and push.
- Bring the branch up to date with `develop` and open the PR (`--base develop --assignee CiroFeliu`, `Closes #364`), then set #364 to In review.
