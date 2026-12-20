# Tasks

## 1. Read each status on its own

- [x] 1.1 Add tests to `ClaudeHooksStateTest` with a tool status held back by the test: the hooks' status is set while the tool's is unread, install is refused and remove is offered, the notice isn't suggested, a re-read keeps the last status, and `refresh()` returns only when both are read; verify the ones for the new behaviour fail before the fix.
- [x] 1.2 Split the reads in `ClaudeHooksState.refresh()`, stop counting an unread tool as ready or in need of attention, and make `suggestsInstalling` wait for the tool; update the test that pins the old default; verify `ClaudeHooksStateTest`, `SmokeTestScenarioTest` and `TourUiTest` pass.

## 2. Show the tool as being checked

- [x] 2.1 Add UI tests to `ClaudeHooksUiTest` for a slow tool status: hooks shown, "Install" disabled, checking text shown, no request to install the tool, and everything enabled once it answers; verify they fail first.
- [x] 2.2 Add `commandLineToolChecking` in English and Spanish and show it in `CommandLineToolPrerequisite`; tie `claudeHooksNeedsTool` to `toolNeedsAttention`; verify the UI tests pass.
- [x] 2.3 Keep a failed read of the tool's status in the state and show it with a retry; verify with state and UI tests whose `PATH` read fails. Make `ClaudeHooksE2eTest` wait for the tool before clicking "Install".

## 3. Validate

- [x] 3.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.
- [x] 3.2 Look at the section in both languages with a slow tool status, in a rendered capture; the text fits and nothing overlaps.

## Workflow follow-up

- Run the code review, archive the change and remove its item from `docs/roadmap.md` and `docs/roadmap.es.md` before the pull request to `develop` (`Closes #439`).
