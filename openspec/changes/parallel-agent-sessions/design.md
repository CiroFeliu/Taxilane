# Design

## Context

`DetectRunningAgentsUseCase` builds `Map<worktreePath, List<RunningAgent>>` in steps: a process scan (`ps` + `lsof`), Claude Code's hook records, Herdr's `agent list`, Orca, the Herdr app, Claude Code's session registry and background shells.
Every step keys agents by name: the scan makes processes `distinct()` by name, Herdr panes, Orca agents and Herdr app terminals are grouped by name keeping the most urgent, and the hook records and the registry give the worktree's most urgent state to "the" Claude agent.
That was right when one agent ran per worktree; since `taxilane open --new` it hides every session but one.

Every consumer already works on lists: the agent indicator (`moreCount = agents.size - 1`), the inspector's agent section, `workingAgentCount`, `taxilane status`, cleanup protection and the worktree state (most urgent agent).
The notification tracker keys agents by `AgentKey(worktreePath, agentId)` and today `agentId` is the agent's name.

Herdr's `agent list` reports, for each pane, `agent_session.value`, the Claude session id.
Claude Code's session registry (`~/.claude/sessions/<pid>.json`) has `sessionId` next to `pid`, and the hook records (`AgentSessionRecord`) have `sessionId` and, from recent hooks, `pid`.

## Goals / Non-Goals

**Goals:**
- One `RunningAgent` per live session in every source, with each session's own state, Orca details, session name and background shells.
- An exact match between a Herdr pane and its Claude process when the session id is known, and a stable fallback when it isn't.
- One notification key per session.

**Non-Goals:**
- Showing the session name in the desktop app's indicator or inspector: the tooltip gets one line per session, as for different agents.
- Matching Orca agents and Herdr app terminals to processes by id: neither reports a session id today.
- Changing how the worktree's state or group is decided.

## Decisions

### Processes: one Claude per process id, other agents once per name

Claude Code runs as one `claude` process per session, so the scan makes one `RunningAgent` per Claude process, carrying its `pid`.
Other agents' binaries may start helper processes with the same name, so they stay one per name in the scan, as today; their sessions still multiply when a runner reports several panes.
Alternative discarded: one per process for every agent, which would show phantom agents for helpers.

### Session identity on `RunningAgent`

`RunningAgent` gains `pid: Long?` and `sessionId: String?`.
The hook records give each Claude process its own state (the record whose `pid` is the process's); records without a `pid` (old hooks) keep today's rule and give the most urgent of them to the processes with no record of their own.
The registry gives each process its `sessionId` and its `ClaudeSessionRef` before the runners are merged, and its state at the end, only where nothing else gave one, as today.
`ClaudeSession` and `FileClaudeSessionRegistry` read `sessionId`; `HerdrAgent` and `CliHerdrClient` read `agent_session.value`.

### Pairing runner sessions with processes

A new file, `AgentSessionPairing.kt` in `domain/usecase`, holds one function used by the Herdr, Orca and Herdr app merges, per worktree and agent name:

1. Reported sessions whose session id equals a known agent's `sessionId` merge with it.
2. The remaining reported sessions and known agents of that name, each sorted by urgency, are zipped in order and merged.
3. Whatever is left on either side stays as an agent of its own.

The merge rules per source are today's (`runningAgent(herdr, process)`, `withOrcaState`, `withHerdrAppTerminal`), applied per pair instead of per name.
Pairing in order of urgency when there's no id is a guess about which process runs which pane; it only decides which session name and background shells a pane shows, since the runner's own state wins over the process's.
Alternative discarded: reading each pane's foreground processes (`herdr pane get`) on every refresh to match by pid, one extra command per pane every few seconds.

Moving the merges out keeps `DetectRunningAgentsUseCase.kt` under its 400-line cap and its constructor defaults at 10.

### Background shells per process

`withBackgroundShells` looks up the shells of each Claude agent's own `pid` when its turn ended, instead of every Claude process of the worktree.

### One notification key per session

`observedAgents` sets `agentId` to the session's most stable handle: Herdr pane id, then Herdr app terminal, then process id, then the name.
Two Orca agents of the same name without a process share the name as key, so the tracker sees one; Orca's state on the most urgent one keeps today's behaviour for them.
Pending notifications from before the update are keyed by name and are dropped once, which at most skips one notification after updating.

### CLI messages

Removal and cleanup messages that list running agents by name (`claude, claude is running`) name each agent once.
`taxilane status` lists each session, which the modified `claude-session-names` requirement states.

## Risks / Trade-offs

- A Claude process paired with the wrong pane when session ids are missing shows the other session's name in `taxilane status` → only without hooks and with a Herdr older than `agent_session`; the state shown per pane is still Herdr's.
- A non-Claude agent run in two terminals outside any runner shows once → same as today; documented in the spec.
- `taxilane status` and `--json` list more agents for the same worktree → scripts that took the first `claude` keep working; ones that expected one per name see several.
