# Design

## Context

- `CliHerdrClient` passes a fixed `--focus` to `worktree open`, `pane split`, `tab create` and `workspace create`. `HerdrAgentLauncher.focusLiveAgent` also runs `agent focus`.
- Herdr 0.9.5 takes `--no-focus` in the four commands. `worktree open`, `pane split` and `tab create` were checked with `--help`; `workspace create` is stated in the issue.
- `herdr pane list` reports `focused` for each pane, true for a single pane of the whole server. Taxilane doesn't read it today.
- The launcher reaches the three Herdr use cases (worktree, group, multirepo's agent) and is built once per command in the CLI and once in the desktop app.
- `TaxilaneCli.kt` has 3181 lines with a cap of 3187, and `CliHelp.kt` 397 of 400. Other open changes touch both.

## Goals / Non-Goals

**Goals:**
- A forgotten call can't take the focus by accident: the compiler asks every caller of the port for its choice.

**Non-Goals:**
- `--no-focus` in Orca and in the Herdr app.
- Opening without focus from the desktop app, where the click asks to go there.
- Making `--no-focus` the default for agents by detecting who runs the command.

## Decisions

### The launcher carries the choice

`HerdrAgentLauncher` gets `takesFocus: Boolean = true`, and the use cases pass `launcher.takesFocus` to the client. Only the CLI builds one with `false`.

- Discarded: a `focus` parameter in the `AgentRunner` port. Orca's and the Herdr app's runners would receive it and have to ignore it or fail.
- Discarded: a parameter in each use case, which repeats the same value through five signatures.

### `focus` has no default in `HerdrClient`

`openWorktree`, `splitPane`, `createTab` and `createWorkspace` take `focus: Boolean` with no default. `CliHerdrClient` turns it into `--focus` or `--no-focus`, always explicit, so Herdr's own default never decides. This is the barrier against the problem coming back, together with a test that runs every opening path with `takesFocus = false` and checks that the fake received no request for the focus.

### A new outcome, `ALREADY_OPEN`

`focusLiveAgent` is renamed `useLiveAgent` and returns `ALREADY_OPEN` instead of `FOCUSED` when it doesn't take the focus. In JSON it's `already-open`, and the multirepo's `opened` is `false` for it.

- Discarded: reporting `focused`, which would be false, and an orchestrator could believe the person is looking at that pane.
- The desktop app never gets it. Its `when` expressions treat it like `FOCUSED`, with no new texts.

### The focused pane is never reused without focus

`HerdrPane` gets `focused`, false when Herdr doesn't report it. In `paneForAgent`, without focus, a focused pane gives `Split`, so it's neither typed into nor closed. The focus is read after the processes, right before the choice is used, and again right before a pane is closed (`closeReplacedPane`), because resolving the environment takes long enough for the person to enter the pane meanwhile. A pane they entered stays open next to the agent's. The issue doesn't mention this case, but its criterion that what the person types never mixes with the launch needs it.

### Refused in Orca and the Herdr app

The check runs first in `open`, on the resolved runner, before looking for the target or starting anything, and covers the multirepo folder too.

- Discarded: ignoring the option with a warning. The focus would jump anyway, which is what the caller asked to avoid.
- Discarded: supporting them now. Orca's `terminal create` works without `--focus`, but `emulator attach`, starting the app and its live-agent switch need checking against the real app; the same goes for `--focus false` in the Herdr app. It goes to the roadmap.

### Guide texts depend on the runner

`WorkflowRules` and `GroupContext` share one function that gives the runner's flags: `--herdr --no-focus`, `--orca` or `--herdr-app`. The rule in `taxilane guide` adds that `--no-focus` is left out when the person asks to be taken there. The session start line only has the command, and no line is added, so the twelve-line limit holds.

### Code moves out of the capped files

- The runner construction of `TaxilaneCli.kt` (the runners, their launchers and the session naming) goes to `AgentRunnerFactory` in `engine`, where the architecture rules want it, so `TaxilaneCli.kt` leaves `RUNNER_CONSTRUCTION_EXCEPTIONS`. Which runner a command uses, and the new check, go to `OpenRunners.kt` in the CLI. The desktop app keeps building its own runners. The cap of `TaxilaneCli.kt` is lowered to its new length.
- The help of `open` goes from `CliHelp.kt` to `OpenHelp.kt`.

## Risks / Trade-offs

- [Herdr could move the focus in a case its help doesn't tell, such as closing the first pane of a background workspace] → Tests only check the arguments Taxilane sends. The maintainer checks the real behaviour before merging, with the steps in `tasks.md`.
- [A Herdr version without `--no-focus` rejects the option] → The command fails with Herdr's own message, and works without `--no-focus`.
- [The person goes into the new pane during the launch] → It's their choice and can't be prevented.
- [An agent following a guide for Herdr runs the command after the default runner changes] → With `--herdr` in the command it still opens in Herdr.
- [Conflicts in `TaxilaneCli.kt` with the changes in progress on `remove`, `xcode` and `status`] → The moved block is contiguous and in none of those areas; the caps of the base are kept when merging.
