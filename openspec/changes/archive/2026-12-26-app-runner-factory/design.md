# Design

## Context

See proposal.md for the motivation. What reading the code shows:

| | Desktop app today | `AgentRunnerFactory` | Effect of moving |
|---|---|---|---|
| Clients and environment resolver | the engine's | the engine's | none |
| Focus | default, `true` | explicit | the app passes `true` |
| Agent start timeout | default, `AGENT_START_SECONDS` | parameter | the app passes the same value |
| Claude process check | default, `isLiveClaudeProcess` | parameter | the app passes the same function |
| PowerShell in Herdr | default, the host system | `isWindows` | the app passes the same system |
| Emulator and simulator shown in Orca | looked up | looked up | none |
| Held physical device shown in Orca | looked up by the runner, **not** by the per-worktree open | looked up | the bug fixed here |

The app has two paths. Multirepo groups and agents go through a map of `AgentRunner`. "Open in…" on a worktree builds each runner's open use case directly, because the UI needs what the common `RunnerOpening` doesn't carry in its own terms: `HerdrOpening`, `OrcaOpening`, and the terminal to focus in the Herdr app. `openWorktreeInOrca` in `OrcaWiring.kt` leaves out `heldPhysicalDevice`, whose default is "none", so nothing warned about it.

`AppContainer.kt` has 1008 lines with a cap of 1015, and other changes in progress touch it and `OpenWorktreeInOrcaUseCase`.

## Goals / Non-Goals

**Goals:**
- One place assembles a runner: a new launcher option or lookup reaches the app and the command line at once.

**Non-Goals:**
- Removing the constructor defaults that switch features off (#522). The factory still doesn't pass Orca's PowerShell flag or its launcher's own timeout; both surfaces share the same defaults.
- Showing the held device when a multirepo group is opened in Orca: `OpenGroupInOrcaUseCase` ignores it from both surfaces.
- Changing what the app shows after opening.

## Decisions

### The factory hands out typed runners, and each has a typed `open`

`AgentRunnerFactory` gains `herdr`, `orca` and `herdrApp`, each taking `takesFocus` and returning its concrete runner; `create(id, takesFocus)` delegates to them, so the command line doesn't change. Each runner gains `open`, which returns its own vocabulary (`HerdrOpening`, `OrcaOpening`, and `RunnerOpening` with the terminal to focus for the Herdr app), and `openWorktree` becomes `open` plus the existing mapping. `open` has no default arguments: a caller says whether it wants a new session.

- Discarded: exposing the factory's launchers. The diff is smaller, but the app would keep assembling `OpenWorktreeInOrcaUseCase`, which is how the lookup got lost.
- Discarded: moving the app to the common `RunnerOpening`. It changes the app's success messages and their tests for no benefit here.

### The app keeps one instance of each runner

`AppContainer` creates the three runners once, with `takesFocus = true` since a click asks to go there, and derives the map of runners from them. The Orca bundle is built in `OrcaWiring.kt` (`orcaUseCases`), which takes its dispatcher as a parameter, so the regression test exercises the app's own wiring with fakes. The cap of `AppContainer.kt` goes down to its new length.

### Barrier

`RUNNER_CONSTRUCTION_EXCEPTIONS` is deleted together with the rule's parameter, instead of being left empty: the ratchet doesn't watch that list, so an entry could come back unnoticed. The agent detector's rule works the same way.

The rule alone wouldn't have caught this bug, since `openWorktreeInOrca` constructs no runner. A second check rejects, in production code outside `core`, the construction of any `…AgentLauncher` and of any `Open…InHerdr`, `Open…InHerdrApp` or `Open…InOrca` use case. `core` is left out because the runners themselves are made of them.

## Risks / Trade-offs

- [Visible change: "Open in Orca" from the app now shows the held phone instead of the emulator] → It is what the spec asks and what the command line does. The pull request says so, since the issue doesn't.
- [With the simulator booted and a phone held, the app used to show the simulator and now shows neither, without saying why] → It is the rule the command line already follows: Orca shuts down the simulator it was showing when another device is shown. The app is already silent when an emulator and a simulator both run; telling the user there is a change of its own.
- [The new check goes by name, so a use case named otherwise escapes it] → Every current one follows the pattern, and the check of the runners themselves goes by type.
- [Only tests with fakes check it; Orca isn't run] → The command sent to Orca is the one the command line already sends.
- [Conflicts in `AppContainer.kt` with the changes in progress] → The edit is limited to the runners' wiring.
