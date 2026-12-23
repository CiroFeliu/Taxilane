# Proposal

Issue: #471

## Why

When an agent runs `taxilane open <id> --herdr`, Herdr jumps to the new workspace while the person is typing in another pane. What they keep typing lands in the pane that just opened, sometimes in front of the agent command, which then fails. An agent that opens several worktrees takes the focus once for each.

## What Changes

- `taxilane open --herdr` accepts `--no-focus`: the worktree opens and its agent starts in the background, and the focus stays where it was. It works for a new workspace, an open one without an agent, one with a live agent, `--new`, a multirepo group and the multirepo's agent.
- With a live agent, `--no-focus` leaves everything as it is and reports a new outcome, `already-open`, in the text line and in `--json`.
- With `--no-focus`, the agent never starts in the pane that has the person's focus: it gets a pane of its own.
- `--no-focus` is refused with exit code 2, opening nothing, when the worktree would open in Orca or in the Herdr app, whether by flag or because it's the runner in use.
- `taxilane guide`, the context Claude Code gets at session start and the one it gets in a multirepo folder tell agents to pass `--no-focus` when Herdr is the runner in use.
- Without `--no-focus`, and in the desktop app, nothing changes.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-integration`: opening from the command line without taking the focus, and its outcome when the agent is already running.
- `multirepo-groups`: the same for a group and for the multirepo's agent, and the command the multirepo's context names.
- `runner-choice`: `--no-focus` is refused by the runners that don't support it.
- `agent-workflow-guide`: the rules to open another session name `--no-focus` with Herdr.

## Impact

- `core`: `HerdrClient` and `CliHerdrClient`, `HerdrAgentLauncher`, the Herdr use cases, the outcome enums, `WorkflowRules` and `GroupContext`.
- `cli`: parsing, help, output lines and JSON of `open`. The runner wiring moves out of `TaxilaneCli.kt`, and the help of `open` out of `CliHelp.kt`.
- `desktopApp`: only the `when` expressions over the outcomes.
- `--json` consumers can see a new value, `already-open`, only when they pass `--no-focus`.
- Documentation in `docs/`, English and Spanish. No new dependencies.
