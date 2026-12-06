## 1. Regression tests

- [ ] 1.1 CLI test: `hooks status` (text and `--json`) run from a linked worktree reports the worktree's `.claude/settings.json`; seen failing before the fix.
- [ ] 1.2 CLI test: `hooks install --project --yes` and `hooks uninstall --project --yes` run from a linked worktree write only the worktree's settings; seen failing before the fix.
- [ ] 1.3 CLI test: `guide --status` warns about the rules twice when the SessionStart hook is installed in the worktree's settings, not the main checkout's.

## 2. Fix

- [ ] 2.1 Resolve the project settings path from `worktreeTopLevel(workingDirectory)` in `hooksSettingsPath`, `hooksStatus` and `sessionStartHookInstalled` in `TaxilaneCli.kt`, keeping the outside-a-repository behaviour.
- [ ] 2.2 `./gradlew test koverVerify` passes.

## 3. Docs

- [ ] 3.1 Check `docs/` pages that describe `hooks status`/`--project` (English and Spanish) and update them if they say "repository" where the worktree is meant.
