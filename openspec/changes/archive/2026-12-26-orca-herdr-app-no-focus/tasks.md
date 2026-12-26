# Tasks

## 1. Herdr app

- [x] 1.1 Give `focus` to `newSpace` and `newTab` in `HerdrAppClient`, `CliHerdrAppClient` and `FakeHerdrAppClient` (which records it); `CliHerdrAppClientTest` checks `--focus true` and `--focus false` in both commands
- [x] 1.2 Add the `RunnerClosed` error in its own file with its English and Spanish texts; the tests of the error texts cover both runners
- [x] 1.3 Add `takesFocus` to `HerdrAppAgentLauncher`: the new space, tab and live agent leave the focus, and a closed window fails without being started. Tests written first and seen failing: new space, open space without an agent, live agent, `--new`, group, multirepo's agent, and window closed for one worktree and for a group

## 2. Orca

- [x] 2.1 Make the three Orca use cases receive `OrcaAgentLauncher`, in `core`, the CLI and the desktop app, lowering their caps in `USE_CASE_DEFAULT_EXCEPTIONS`; the existing tests pass with no change in behaviour
- [x] 2.2 Give `focus` to `attachEmulator` in `OrcaClient`, `CliOrcaClient` and `FakeOrcaClient`; `CliOrcaClientTest` checks the command with and without `--focus`
- [x] 2.3 Add `takesFocus` to `OrcaAgentLauncher` and `ALREADY_OPEN` to `OrcaOutcome`. Tests written first and seen failing: new terminal, live agent, live Claude that Orca doesn't report, `--new`, running emulator, booted simulator and held physical device, group, multirepo's agent, and Orca closed for one worktree and for a group
- [x] 2.4 Treat `ALREADY_OPEN` like `FOCUSED` in the desktop app; it compiles and its tests pass

## 3. Command line and guide

- [x] 3.1 Pass `takesFocus` to the three runners in `AgentRunnerFactory` and remove the refusal; CLI tests check, for both runners, by flag and as the runner in use, that the worktree, the group and the multirepo's agent open without the focus, and exit code 1 with the app closed
- [x] 3.2 Print `already-open` for both runners in the text line, in `--json`, in a group's entries and in the multirepo agent's JSON; tests cover each one
- [x] 3.3 Add end-to-end tests of `taxilane open --orca --no-focus` and `--herdr-app --no-focus` that check the arguments the fake commands received
- [x] 3.4 Name `--no-focus` with every runner in the two `parallel` rules, the session start line and the multirepo context, and remove `backgroundFlags`; tests cover the three runners and the twelve-line limit
- [x] 3.5 Update the help of `open`, `docs/guide/cli.md` (JSON table included), `docs/guide/multirepo.md`, `docs/agents.md`, `docs/architecture/domain.md` and `infrastructure.md`, with their Spanish translations; `mkdocs build --strict` passes

## 4. Verification

- [x] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck :cli:e2eTest` and the ratchet against `origin/develop` pass

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive with `/openspec-archive-change`, removing from both roadmaps only the two points this change completes. Then the implementation commit and push, the update with `develop` and the pull request to `develop`.
- Before merging, the maintainer checks, typing in another terminal of the app meanwhile:
  - Herdr app: a worktree that isn't open, the same one with its agent live, and with `--new`.
  - Orca: the same three, the third one while Orca is showing that same worktree, and one with its emulator running, checking that the emulator is there when its view is opened by hand. If it isn't, the output must stop saying that it's in the emulator view.
