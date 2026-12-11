# Tasks

## 1. Regression tests first

- [x] 1.1 Named tests in `SyncHerdrAppWorktreesUseCaseTest` for a removal recorded more than a day before the check, a removal recorded through a symlinked folder, and an unreadable repository folder, each seen failing on the current code. Verify: `./gradlew :core:test --tests '*SyncHerdrAppWorktreesUseCaseTest'` fails on the three.

## 2. Matching removals

- [x] 2.1 `canonicalPath` in `SameDirectory.kt`. Verify: tests for an existing path, a missing path under a symlink and a relative path.
- [x] 2.2 `recordTaxilaneRemoval` stores canonical paths, only for tracked checkouts, without expiry, before the folder goes; the check keeps records until used and drops those that can't match. Verify: the regression tests for a) and b) pass; record tests for tracked and untracked checkouts; a removal test sees the record written before `git worktree remove`.
- [x] 2.3 `checkoutsIn` reports unreadable repository folders and the check leaves their checkouts alone. Verify: the regression test for c) passes.

## 3. The setting

- [x] 3.1 `HerdrAppPreferenceRepository` port, `JsonHerdrAppPreferenceRepository`, `herdrAppDeletesMergedBranches` in `Settings`, wired in `EnginePorts`/`HostEnginePorts`; `HerdrAppWorktreeActions.deletesMergedBranches`. Verify: adapter test; a use case test that deletes nothing with the setting off.
- [x] 3.2 Desktop: `HerdrAppPreferences`, the checkbox in Settings → Tools when the Herdr app is detected, English and Spanish texts. Verify: a compose test that toggles it and one that hides it without the app.

## 4. Docs and checks

- [x] 4.1 `docs/agents.md` and `docs/agents.es.md`, "Herdr app" section: the setting. Verify: `mkdocs build --strict`.
- [x] 4.2 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/release/1.3.0`.
