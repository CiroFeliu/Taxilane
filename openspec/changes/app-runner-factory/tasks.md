# Tasks

## 1. Fix: the held device when opening in Orca from the app

- [ ] 1.1 Move the app's Orca bundle to `orcaUseCases` in `OrcaWiring.kt` with its current behaviour, and add `OrcaWiringTest` with a worktree that holds a connected Android device; the test is seen failing because no device is shown
- [ ] 1.2 Add typed `open` to `OrcaAgentRunner` and `orca(takesFocus)` to `AgentRunnerFactory`, and open through that runner in `orcaUseCases`; the test of 1.1 passes, and one in `AgentRunnerFactoryTest` checks the factory's Orca runner shows the held device

## 2. One wiring for the three runners

- [ ] 2.1 Add typed `open` to `HerdrAgentRunner` and `HerdrAppAgentRunner`, and `herdr` and `herdrApp` to the factory, with `create` delegating to the three; tests check each typed runner is the one `create` gives and that the Herdr app's `open` focuses the terminal it is given
- [ ] 2.2 Build the runners in `AppContainer` with the factory, open worktrees through them and delete the launchers, session naming and imports left unused; the desktop app's tests pass and the cap of `AppContainer.kt` is its new length
- [ ] 2.3 Update `docs/architecture/ui.md` and `domain.md` with their Spanish translations; `mkdocs build --strict` passes

## 3. Barrier

- [ ] 3.1 Delete `RUNNER_CONSTRUCTION_EXCEPTIONS` and the rule's exceptions, and reject launchers and runner open use cases built outside `core`; `DesignRulesTest` covers a runner, a launcher and an open use case built outside, `OpenWorktreeInTerminalUseCase` allowed, and a tree without runners, and `RepositoryArchitectureTest` passes
- [ ] 3.2 Update the rule and the list of rules with pending cases in `docs/architecture/overview.md` and its Spanish translation; `mkdocs build --strict` passes

## 4. Verification

- [ ] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive, removing from both roadmaps only "runners wired once in the engine". Then the implementation commit and push, the update with `develop` and the pull request to `develop` with `Closes #521`.
