# Tasks

## 1. Herdr client and launcher

- [ ] 1.1 Give `focus` to `openWorktree`, `splitPane`, `createTab` and `createWorkspace` in `HerdrClient`, `CliHerdrClient` and `FakeHerdrClient` (which records it); `CliHerdrClientTest` checks `--focus` and `--no-focus` in the four commands
- [ ] 1.2 Read `focused` in `listPanes` into `HerdrPane`; `CliHerdrClientTest` covers true, false and missing
- [ ] 1.3 Add `takesFocus` to `HerdrAgentLauncher`, the `ALREADY_OPEN` outcomes and the rule of the focused pane, and use them in the three Herdr use cases. Tests written first and seen failing: new workspace with and without environment, idle pane, idle pane with the focus, stale pane, busy workspace, live agent, `--new`, group and multirepo's agent, each checking that nothing asked for the focus
- [ ] 1.4 Treat `ALREADY_OPEN` like `FOCUSED` in the desktop app; it compiles and its tests pass
- [ ] 1.5 Update `docs/architecture/domain.md` and `infrastructure.md` with their Spanish translations; `mkdocs build --strict` passes

## 2. Command line

- [ ] 2.1 Move the runner wiring to `OpenRunners.kt` and the help of `open` to `OpenHelp.kt`, lowering the cap of `TaxilaneCli.kt`; the CLI and architecture tests pass with no change in behaviour
- [ ] 2.2 Parse `--no-focus` and refuse it for Orca and the Herdr app, by flag and as the runner in use, for a worktree, a group and the multirepo's agent; tests check exit code 2 and that nothing was opened
- [ ] 2.3 Print `already-open` in the text line, in `--json`, in a group's entries and in the multirepo agent's JSON; tests cover each one
- [ ] 2.4 Add an end-to-end test of `taxilane open --herdr --no-focus` that checks the arguments the fake `herdr` received
- [ ] 2.5 Document the option in the help, `docs/guide/cli.md` (JSON table included), `docs/guide/multirepo.md` and `docs/agents.md`, with their Spanish translations; `mkdocs build --strict` passes

## 3. Guide for agents

- [ ] 3.1 Name `--no-focus` with Herdr in the two `parallel` rules, the session start line and the multirepo context; tests cover the three runners and the twelve-line limit

## 4. Verification

- [ ] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck :cli:e2eTest` and the ratchet against `origin/develop` pass

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive with `/openspec-archive-change`, adding to the roadmap `--no-focus` for Orca and the Herdr app. Then the implementation commit and push, the update with `develop`, the pull request to `develop` with `Closes #471`, and the issue to In review.
- Before merging, the maintainer checks on a real Herdr, typing in another pane meanwhile: a worktree that isn't open and declares `env`, the same one with its agent live, after quitting the agent, and with `--new`.
