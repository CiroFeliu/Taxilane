## 1. Core

- [x] 1.1 Add the state labels table to the core (English and Spanish, by `AgentState` and `AppLanguage`), with a desktop test that checks it matches `agentPhaseName`
- [x] 1.2 Add `reportPaneMetadata` and `clearPaneMetadata` to `HerdrClient`, implement them in `CliHerdrClient` with `herdr pane report-metadata` and in `FakeHerdrClient`, with adapter tests on the exact argv
- [x] 1.3 Add the use case that reports a hook's state to the pane showing its Claude session, clears it for working, shows in background when Claude has background shells or they can't be listed, follows needs you and in background every 5 seconds for at most 12 hours until the transition no hook fires, stops when the pane shows something else, and limits every Herdr call to 5 seconds; read the agent name and session Herdr shows in the agent list; with unit tests

## 2. CLI

- [x] 2.1 Add `taxilane hook herdr-state <pane> --seq <time> --state <state> [--pid <pid>]` and `--clear` in a file of its own, with argument parsing tests; like `hook notify-pending`, it is internal and left out of the help, which names the Herdr pane in `agent-state`'s line
- [x] 2.2 Start it from `hook agent-state` in the background with the recorded state, Claude's session and pid and the event's time when `HERDR_ENV=1` and `HERDR_PANE_ID` are set, the clear form on `SessionEnd`, and nothing when Claude runs under another Claude, with tests for inside/outside Herdr, nesting and the main worktree

## 3. Desktop app

- [x] 3.1 Leave the app's agent detection and Orca sync unchanged: a first version that reported to Herdr from the app was dropped after review (see design)

## 4. Docs and verification

- [x] 4.1 Document the feature in `docs/agents.md` and `docs/agents.es.md`, with a coloured `[ui.sidebar.agents]` layout for the `state_text` token in both languages
- [x] 4.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`
- [x] 4.3 Check it by hand against the real Herdr with the worktree's build, with the user's permission for the report commands
