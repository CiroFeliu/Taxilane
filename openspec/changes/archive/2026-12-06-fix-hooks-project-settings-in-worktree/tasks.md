## 1. Regression tests

- [x] 1.1 CLI test: `hooks status` (text and `--json`) run from a linked worktree reports the worktree's `.claude/settings.json`; seen failing before the fix.
- [x] 1.2 CLI test: `hooks install --project --yes` and `hooks uninstall --project --yes` run from a linked worktree write only the worktree's settings; seen failing before the fix.
- [x] 1.3 CLI test: `hooks install --project` from a subfolder of a linked worktree writes the worktree's settings; the git fake answers `--show-toplevel` only for known working trees.
- [x] 1.4 CLI test: `guide --status` warns about the rules twice when the SessionStart hook is installed in the worktree's settings, not the main checkout's.

## 2. Fix

- [x] 2.1 Resolve the project settings path from `worktreeTopLevel(workingDirectory)` in `hooksSettingsPath`, `hooksStatus` and `sessionStartHookInstalled` in `TaxilaneCli.kt`, keeping the outside-a-repository behaviour.
- [x] 2.2 `./gradlew test koverVerify` passes.

- [x] 2.3 Use `worktreeTopLevel` for the guide's project `AGENTS.md` (install, uninstall, status), with a test from a linked worktree.

## 3. Docs

- [x] 3.1 Check `docs/` pages that describe `hooks status`/`--project` (English and Spanish) and update them if they say "repository" where the worktree is meant, and the `hooks` and `guide` help in `CliHelp.kt`.
