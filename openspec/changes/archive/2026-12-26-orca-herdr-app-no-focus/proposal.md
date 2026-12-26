# Proposal

No issue: it comes from two points of the roadmap, under "Orca, a second first-class runner" and "The Herdr app, beyond opening worktrees".

## Why

`taxilane open --herdr --no-focus` opens a worktree without interrupting the person, but with Orca or the Herdr app the option is refused. There, an agent that opens worktrees still switches the window to each one while the person is typing. Both apps can open in the background, so the refusal is no longer needed.

## What Changes

- `taxilane open --orca` and `taxilane open --herdr-app` accept `--no-focus`, by flag or as the runner in use: the worktree opens and its agent starts in the background, and the app keeps showing what it showed. It works for a new worktree, one open without an agent, `--new`, a multirepo group and the multirepo's agent.
- With a live agent, `--no-focus` changes nothing in the app and reports `already-open`, in the text line and in `--json`, as with Herdr.
- With `--no-focus`, Taxilane never starts a closed app, since its window would take the focus: the command fails with exit code 1, says to open the app or leave the option out, and opens nothing.
- In Orca, a running emulator, simulator or held physical device is still attached to the worktree, without bringing its tab to the front.
- `taxilane guide`, the session start context and the multirepo context name `--no-focus` with every runner.
- Without `--no-focus`, and in the desktop app, nothing changes.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `runner-choice`: `--no-focus` is accepted by every runner instead of refused by two.
- `orca-integration`: opening from the command line without taking the focus, and when Orca is started.
- `herdr-app-integration`: the same for the Herdr app.
- `multirepo-groups`: a group and the multirepo's agent without the focus in every runner, and the command the multirepo's context names.
- `agent-workflow-guide`: the rules to open another session name `--no-focus` with every runner.

## Impact

- `core`: `HerdrAppClient`, `OrcaClient` and their adapters, both launchers, the Orca use cases, `OrcaOutcome`, `AgentRunnerFactory`, the guide texts and a new error.
- `cli`: `OpenRunners`, the output lines and the help of `open`. `TaxilaneCli.kt` only loses the refusal.
- `desktopApp`: how it builds the Orca runner, the `when` over Orca's outcomes and the texts of the new error.
- `--json` consumers can see `already-open` with Orca and the Herdr app, only when they pass `--no-focus`.
- Documentation in `docs/`, English and Spanish. No new dependencies.
