# Tasks

## 1. Regression tests (core)

- [x] 1.1 Write failing tests in `DetectRunningAgentsUseCaseTest` for the six-panes scenario (six `claude` panes and six processes in one worktree give six agents) and for two Claude processes with their own hook records; verify they fail on today's code

## 2. Session identity (core)

- [x] 2.1 Read `agent_session.value` into `HerdrAgent.sessionId` in `CliHerdrClient`, with a fixture test copied from `herdr agent list` output
- [x] 2.2 Read `sessionId` into `ClaudeSession` in `FileClaudeSessionRegistry`, with a test
- [x] 2.3 Carry each agent's process id and session id inside the detector; the scan makes one Claude agent per process and keeps other agents once per name

## 3. Per-session merges (core)

- [x] 3.1 Add `AgentSessionPairing.kt` (match by session id, then zip by urgency, keep the rest) with unit tests for each step
- [x] 3.2 Hook records per process (own record by pid, records without pid for processes without one) and the registry's session id and name per process; tests for every scenario of the modified hook and registry requirements
- [x] 3.3 Herdr, Orca and Herdr app merges through the pairing; tests for the Herdr, Orca, Orca details and Herdr app scenarios, and the pane matched by session id
- [x] 3.4 Background shells per Claude agent's own process; update `DetectBackgroundAgentsTest`
- [x] 3.5 `observedAgents` keys each session by pane, terminal, process id or name, with a suffix for repeated keys; tracker test with two sessions of one worktree, one stopping while the other works
- [x] 3.6 Keep `DetectRunningAgentsUseCase.kt` under its cap and its defaults at 10; verify the architecture tests

## 4. CLI and desktop

- [x] 4.1 Name each running agent once in removal and cleanup messages; `taxilane status` tests for two sessions in one worktree, text and JSON
- [x] 4.2 Desktop tests: the indicator with six Claude sessions shows "+5", and `workingAgentCount` counts every session

## 5. Docs

- [x] 5.1 Update the pages that describe agent detection in `docs/` (English and Spanish) if they say one agent per name; verify `mkdocs build --strict`

## 6. Verification

- [x] 6.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass
- [x] 6.2 Check with the built CLI against the real Herdr and Claude Code's registry (read-only) that each pane is one agent matched to its process and session name; several panes in one folder are covered by tests only, since reproducing them needs opening Herdr sessions
