# Design

## Context

Herdr TUI agents reach the desktop app as `RunningAgent`s carrying `herdrPaneId`, so `agentFocusTarget` hands `ProjectWorktrees.focusAgent` the exact pane and `herdr agent focus <pane>` focuses it.
Herdr app agents carry nothing but `stateSource = HERDR_APP`: `DetectRunningAgentsUseCase.mergeHerdrApp` groups the app's terminals by agent name and keeps only the state of the most urgent one.
`focusAgent` then calls `openInHerdrApp(worktree)`, and `HerdrAppAgentLauncher.focusLiveAgent` focuses `live.firstOrNull()`, whichever terminal `hc ls` lists first.
The adapter already focuses one terminal by address (`herdr-app do agent.focus --terminal <address>`, recorded in the archived `herdr-app-runner` fixtures), so no new herdr-app or hc command is needed.

## Goals / Non-Goals

**Goals:**
- Clicking the indicator focuses the terminal of the agent the indicator points at.
- "Open in Herdr app" in the desktop app focuses the detected agent that needs the user first, as "Open in Herdr" does.
- A terminal that went away between the read and the click degrades to today's behaviour.

**Non-Goals:**
- `taxilane open --herdr-app --agent <name>`: `--agent` picks the agent to start, and the TUI's `--herdr` ignores it when focusing a live agent too; matching it to a live terminal would make the two runners diverge.
- Telling apart two sessions of the same agent in one worktree: the indicator shows one line per agent name, so it points at the most urgent of them, as with Herdr TUI.
- Provisioning of the app's own worktrees and agent notifications, owned by other changes.

## Decisions

- **`RunningAgent.herdrAppTerminal: String?`**, set by `mergeHerdrApp` to the address of the most urgent app terminal of that agent name, both for agents only the app reports and for process-detected agents the app matches. Alternative: look the terminal up again at click time by agent name; discarded because it repeats an `hc ls` the check already did and loses the urgency the indicator showed.
- **`RunningAgent.runner()` returns `HERDR_APP` when `herdrAppTerminal` is set**, after the Herdr TUI pane and Orca checks. A process-detected Claude whose state herdr-core didn't override now gets a runner and becomes clickable, which matches what the user sees in the app.
- **`AgentFocusTarget.herdrAppTerminal`** carries the address; `focusAgent` passes it on, and `openInHerdrApp` from the button takes the terminal `agentFocusTarget` picks among the agents whose runner is the app, so the button and the click follow the same urgency order and an agent shown in a Herdr TUI pane never steers the app.
- **`OpenWorktreeInHerdrAppUseCase.invoke` takes `terminal: String? = null`** and `HerdrAppAgentLauncher.focusLiveAgent` takes the preferred address: it focuses the live terminal with that address in the worktree's folder, else the first live one. The session name is still reported only when a single Claude is live. Alternative: a separate `FocusHerdrAppAgentUseCase`; discarded because it would repeat the window start, folder matching and fallback to opening that the open use case already does. The use-case default rule counts constructor parameters only, so the new `invoke` parameter adds no exception.
- **Desktop wiring**: `HerdrAppUseCases.open` gains the terminal argument. `ProjectWorktrees.kt` and `AppContainer.kt` are at their length caps, so the change moves code out of them in the same change (the Herdr app opening helpers of `ProjectWorktrees` into a file of their own) instead of raising a cap.

## Risks / Trade-offs

- [The detected terminal is stale by up to one check] → the use case re-reads `hc ls` before focusing and falls back when the address isn't live in the folder.
- [Another session edits `DetectRunningAgentsUseCase`, `ProjectWorktrees` or `AppContainer` in parallel (notifications, provisioning)] → small, line-local edits; on merge keep the base's caps and move code out if needed.
- [Process-detected agents become clickable in the app runner when herdr-core matches their name] → intended parity with Herdr TUI, where a matched pane makes the agent clickable.
