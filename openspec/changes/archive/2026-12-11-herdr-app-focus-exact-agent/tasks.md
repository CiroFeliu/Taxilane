# Tasks

## 1. Detected agents carry their Herdr app terminal

- [x] 1.1 Add `herdrAppTerminal: String?` to `RunningAgent` and set it in `DetectRunningAgentsUseCase.mergeHerdrApp` to the most urgent app terminal's address, for app-only agents and for process agents the app matches. Verify: `DetectRunningAgentsUseCaseTest` (or its Herdr app test file) with two different agents in two terminals of one worktree and two terminals of the same agent, asserting each agent's address.

## 2. Focus the asked-for terminal

- [x] 2.1 Give `HerdrAppAgentLauncher.focusLiveAgent` a preferred address and `OpenWorktreeInHerdrAppUseCase.invoke` a `terminal` argument: focus the live terminal with that address in the folder, else the first live one, else open as today. Verify: `OpenWorktreeInHerdrAppUseCaseTest` with `FakeHerdrAppClient` for every scenario of "Focus the agent asked for" and the existing "Focus a live agent", asserting the focused address and the session name rule.

## 3. Desktop app

- [x] 3.1 Add `herdrAppTerminal` to `AgentFocusTarget`, make `RunningAgent.runner()` return `HERDR_APP` when it's set, and pass the terminal through `HerdrAppUseCases.open` from `focusAgent` and from `openInHerdrApp` (waiting-for-user agent first). Move code out of `ProjectWorktrees.kt` and `AppContainer.kt` so both stay within their caps. Verify: `AgentIndicatorModelTest` for "Several agents in the Herdr app" and `ProjectWorktreesTest`/`HerdrAppDesktopTest` asserting the terminal handed to the use case on click and on "Open in Herdr app".

## 4. Docs and checks

- [x] 4.1 Say in the Herdr app section of `docs/agents.md` and `docs/agents.es.md` that the indicator focuses the exact terminal, and remove the roadmap bullet from `docs/roadmap.md` and `docs/roadmap.es.md` when archiving. Verify: `mkdocs build --strict`.
- [x] 4.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`. Verify: all pass.
