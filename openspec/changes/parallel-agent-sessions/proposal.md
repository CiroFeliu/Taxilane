## Why

`taxilane open --herdr --new` (and its Herdr app and Orca equivalents) starts several sessions of the same agent in one checkout, but agent detection keeps a single agent per name and worktree, so the desktop app shows one Claude where six run: "1 agent working", no "+N", and the other sessions never count (issue #423).

Issue: #423

## What Changes

- Each live session of an agent in a worktree is detected as its own agent: every Claude process, every Herdr pane, every Herdr app terminal and every Orca agent.
- A runner's session is matched to its Claude process by session id when Herdr and Claude Code report it, so each session keeps its own state, name and background shells.
- Each session carries its own state from Claude Code's hooks and session registry, and its own Orca details, instead of the worktree's most urgent one.
- The agent indicator's "+N", the inspector's agent list and "Nothing needs you"'s count of agents working include every session.
- Notifications track each session on its own, so a second session that stops is notified even while the first one keeps working.
- `taxilane status` lists each Claude session as its own agent with its own session name.
- The worktree's state is still decided by its most urgent agent, so "Waiting for you" and the other groups don't change.

## Capabilities

### New Capabilities

### Modified Capabilities
- `worktree-overview`: running agents are detected per session, and the states from Herdr, Orca, Claude Code's hooks and its session registry apply to each session instead of to one agent per name.
- `agent-indicator`: several sessions of the same agent count in the "+N".
- `worktree-views`: "Nothing needs you" counts every session working or in background.
- `claude-session-names`: `taxilane status` shows each session as its own agent with its own name.

## Impact

- `core`: `DetectRunningAgentsUseCase` and a new file for pairing runner sessions with processes, `RunningAgent` (process id and session id), `HerdrAgent` and `CliHerdrClient` (Herdr's `agent_session`), `ClaudeSession` and `FileClaudeSessionRegistry` (`sessionId`), `observedAgents` (one notification key per session).
- `cli`: removal messages name each agent once.
- `desktopApp`: no code change expected; the indicator, the inspector and the count already work on lists of agents.
