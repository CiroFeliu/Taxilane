# Proposal

## Why

When one worktree runs several different agents in the Herdr app (for example Claude and Codex in two tabs of its space), clicking the worktree's agent indicator focuses whichever live terminal herdr-core lists first, not the agent the indicator points at.
The indicator says "Codex · needs you · in Herdr app — click to focus" and the click lands on Claude.
With Herdr TUI the click carries the pane id of that agent and focuses exactly it; the Herdr app runner should behave the same.

## What Changes

- The Herdr app agents Taxilane detects carry the herdr-core address of the terminal they run in, as Herdr TUI agents carry their pane id.
- Clicking an agent indicator whose target runs in the Herdr app focuses that terminal (`herdr-app do agent.focus --terminal <address>`), starting the app window first when needed.
- "Open in Herdr app" in the desktop app, when the worktree already runs live agents in the app, focuses the one that needs the user first, as "Open in Herdr" does with Herdr TUI panes.
- When the terminal is no longer live in the worktree's folder, Taxilane falls back to the current behaviour: focus another live agent there, or open the worktree with its agent.

## Capabilities

### New Capabilities

### Modified Capabilities
- `herdr-app-integration`: adds "Focus the agent asked for", the terminal the desktop app asks for wins over the first live one.
- `agent-indicator`: adds "Focus the exact Herdr app terminal", for the indicator click and "Open in Herdr app".

## Impact

- `core`: `RunningAgent` (new `herdrAppTerminal`), `DetectRunningAgentsUseCase.mergeHerdrApp`, `HerdrAppAgentLauncher.focusLiveAgent`, `OpenWorktreeInHerdrAppUseCase`.
- `desktopApp`: `AgentFocusTarget`, `RunningAgent.runner()`, `ProjectWorktrees.focusAgent`/`openInHerdrApp`, `HerdrAppUseCases`.
- No change to the CLI's output, to `HerdrAppClient` or to `CliHerdrAppClient`: `agent.focus --terminal` is already the command Taxilane runs.
