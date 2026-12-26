# Design

## Context

The model is the archived `herdr-no-focus` change: the launcher carries `takesFocus`, the client's `focus` has no default, and a live agent gives `ALREADY_OPEN`.

What each app allows was checked by reading only; nothing was opened:

| | Herdr app 0.1.20 | Orca 1.4.243 (minimum) and 1.4.323 (latest) |
|---|---|---|
| Source | `herdr-app --skill`, `herdr-app commands`, the app's `AGENTS.md` | Source code of both tags; Orca isn't installed on the machine used |
| New agent | `space.new` and `tab.new` take `--focus false`: "keeps the shown space and tab" | `terminal create` without `--focus` adds an inactive tab and doesn't change the workspace shown |
| Live agent | Nothing to run: `agent.focus` is skipped | Nothing to run: `terminal switch` and `orca open` are skipped |
| Devices | None | `emulator attach` without `--focus` never activates the emulator's tab |
| App closed | Opening the window is the only way to run commands | `orca open` launches the app in front; it has no background option |

Other constraints:

- `OrcaAgentLauncher` is built inside each Orca use case from parameters with defaults, which the ratchet caps (`OpenWorktreeInOrcaUseCase` 8, `OpenGroupInOrcaUseCase` 7, `OpenMultirepoAgentInOrcaUseCase` 4), so none of them can gain another one.
- `TaxilaneCli.kt` and `WorktreeError.kt` are at their length caps, and another change in progress touches both.

## Goals / Non-Goals

**Goals:**
- A new call to either app can't take the focus by accident: the compiler asks every caller of the port for its choice.

**Non-Goals:**
- Opening without focus from the desktop app, where the click asks to go there.
- `taxilane emulator start`, `simulator start` and `device acquire`, which keep showing the device in Orca as today.
- Starting a closed app in the background.

## Decisions

### The launchers carry the choice

`OrcaAgentLauncher` and `HerdrAppAgentLauncher` get `takesFocus: Boolean = true`, as `HerdrAgentLauncher` has. `AgentRunnerFactory` passes the value it already receives to the three runners.

The Orca use cases receive the launcher instead of `naming`, `samePath`, `timeout` and `pollInterval`, like the ones of Herdr and the Herdr app. Their caps in `USE_CASE_DEFAULT_EXCEPTIONS` go down.

- Discarded: a `takesFocus` parameter in each Orca use case. It raises three caps and repeats the value through three constructors.

### `focus` has no default in the ports

`HerdrAppClient.newSpace` and `newTab`, and `OrcaClient.attachEmulator`, take `focus: Boolean` with no default; `OrcaClient.createTerminal` already does. `CliHerdrAppClient` always sends `--focus true` or `--focus false`. `CliOrcaClient` adds `--focus` only when true, since Orca has no negative form.

This is the barrier, together with a test that runs every opening path of both runners with `takesFocus = false` and checks that the fake got no request for the focus, no switch, no raised window and no start.

### A closed app is not started

With `takesFocus = false`, the launchers check that the app is running and fail with `RunnerClosed(runner)` otherwise. A group checks it once, before its first worktree. The exit code is 1, because the command is right and the machine's state isn't.

The error goes in its own file in `domain/model`, so `WorktreeError.kt` isn't touched, and its texts in a file of their own in `ui/i18n`.

- Discarded: starting the app anyway and saying so. Its window comes to the front while the person types, which is what the option promises not to do.
- Discarded: launching in the background with `open -g`. It only exists on macOS, and neither app documents that it respects it. Orca's `ORCA_BACKGROUND_LAUNCH` runs it without a window at all.

### Devices are attached without focus, not skipped

`emulator attach` runs without `--focus`. In both versions of the source it links the device to the worktree and leaves its tab in the background. The output keeps reporting the device. With a live agent nothing is attached, because Orca would swap the device the person may be looking at; the live agent is therefore looked for first.

- Discarded: not attaching. The person would find the worktree without its emulator later.
- `ShowEmulatorInOrcaUseCase` passes `focus = true`, as today.

### `ALREADY_OPEN` in Orca

`OrcaOutcome` gets `ALREADY_OPEN`, mapped to the existing `RunnerOutcome.ALREADY_OPEN`. `HerdrAppAgentLauncher` returns that one directly. `focusLiveAgent` is renamed `useLiveAgent` in both launchers, as in Herdr's. The desktop app never gets the outcome, and treats it like `FOCUSED` with no new texts.

### The refusal and the per-runner flag disappear

`OpenRunners.focusRefusal` and its call in `TaxilaneCli.kt` are removed. `RunnerId.backgroundFlags` is removed too: the guide texts write `--no-focus` for every runner. The cap of `TaxilaneCli.kt` isn't changed: the file ends less than ten lines under it, and lowering it would conflict with the change in progress there.

## Risks / Trade-offs

- [Orca's behaviour comes from its source, not from running it] → Tests only check the arguments Taxilane sends. The maintainer checks the real behaviour before merging, with the steps in `tasks.md`.
- [Orca asks its new inactive terminal to take the keyboard within its window, even without `--focus`; by the source it has no effect while that tab isn't mounted] → The case to check by hand is a worktree that Orca is already showing. If it does move the keyboard there, the documentation says so.
- [Orca's sidebar may scroll to the worktree that opened] → Accepted: it moves neither the workspace shown nor the keyboard.
- [An earlier check of Orca 1.4.243 saw nothing visible after attaching an emulator without `--focus`, while its source adds a background tab] → In the worst case the person opens the emulator's tab by hand.
- [With no space shown in the Herdr app, a new one is shown even with `--focus false`] → There was nothing to interrupt.
- [An agent following the guide finds the app closed] → The error tells it what to do, nothing was opened, and `taxilane guide parallel` says to ask the person to open the app.
- [Conflicts in `TaxilaneCli.kt` with the change on multirepos] → Only four contiguous lines are removed.
