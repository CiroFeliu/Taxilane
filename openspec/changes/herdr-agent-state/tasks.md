## 1. Core

- [ ] 1.1 Add the state labels table to the core (English and Spanish, by `AgentState` and `AppLanguage`), with a desktop test that checks it matches `agentPhaseName`
- [ ] 1.2 Add `reportPaneMetadata` and `clearPaneMetadata` to `HerdrClient`, implement them in `CliHerdrClient` with `herdr pane report-metadata` and in the in-memory fake, and add the scenario to the Herdr contract battery
- [ ] 1.3 Add the use case that turns a pane's detected agent into metadata, reports it, remembers the last label per pane, clears vanished panes and swallows Herdr failures, with unit tests

## 2. CLI

- [ ] 2.1 Add `taxilane hook herdr-state <worktree> <pane>` and `--clear` in a file of its own, with help text and argument parsing tests
- [ ] 2.2 Start it from `hook agent-state` in the background when `HERDR_ENV=1` and `HERDR_PANE_ID` are set, and the clear form on `SessionEnd`, with tests for inside/outside Herdr, multirepo and main worktree

## 3. Desktop app

- [ ] 3.1 Move the runner sync out of `AppContainer.kt` into its own file and make it report to Herdr as well as Orca; rename the board's `syncOrca` parameter
- [ ] 3.2 Test that the board's check reports changes once and clears vanished panes

## 4. Docs and verification

- [ ] 4.1 Document the feature in `docs/agents.md` and `docs/agents.es.md`, with a coloured `[ui.sidebar.agents]` layout for the `$taxilane` token in both languages
- [ ] 4.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`
- [ ] 4.3 Check it by hand against the real Herdr with the worktree's build, with the user's permission for the report commands
