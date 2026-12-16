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

### Processes: one Claude per known session, the rest once per name

Claude Code runs as one `claude` process per session, so the scan makes one `RunningAgent` per Claude process, carrying its `pid`.
Only the processes Claude Code's hooks or session registry know of stay separate; the other Claude processes of a worktree fold into one, as before, so a `claude -p` a script or a tool call runs doesn't show as a session.
Other agents' binaries may start helper processes with the same name, so they stay one per name in the scan, as today; their sessions still multiply when a runner reports several panes.
Alternative discarded: one per process for every agent, which would show phantom agents for helpers and headless runs.

### Session identity

`RunningAgent` gains `pid`, the agent's Claude process, so each session has a key that doesn't depend on which runner answered.
While it merges sources, the detector also wraps each agent with its Claude session id, whether a hook record or the registry knows it, and whether its runner pairing was a guess.
Each Claude process takes the state of its latest live hook record (a session cleared with `/clear` leaves the previous one behind with the same `pid`).
Records without a `pid` (old hooks) give the most urgent of their states to one Claude process with no record of its own, not to all of them, so one blocked session doesn't read as several.
The registry gives each process its `sessionId` and its `ClaudeSessionRef` before the runners are merged, and its state at the end, only where nothing else gave one, as today.
`ClaudeSession` gets `sessionId`, which `FileClaudeSessionRegistry` reads from the parsed JSON object rather than as a field of `SessionFile`: a new field of that `@Serializable` class adds a deserializer branch no input reaches, which would raise `core`'s maximum of missed branches.
`HerdrAgent` gets `sessionId`, which `CliHerdrClient` reads from `agent_session.value` only when its `kind` is `id`.

### Pairing runner sessions with processes

A new file, `AgentSessionPairing.kt` in `domain/usecase`, holds one function used by the Herdr, Orca and Herdr app merges, per worktree and agent name:

1. Reported sessions whose session id equals a known agent's `sessionId` merge with it.
2. Each remaining reported session, most urgent first, merges with an unpaired known agent of that name, preferring one no other runner reports and then the most urgent, whatever session ids they carry: ids that disagree (Herdr's and the registry's around a `/clear`) mean the same session more often than two.
3. Whatever is left on either side stays as an agent of its own.

The merge rules per source are today's (`runningAgent(herdr, process)`, `withOrcaState`, `withHerdrAppTerminal`), applied per pair instead of per name.
Pairing in order of urgency is a guess about which process runs which pane when several could; it only decides which session name a pane shows, since the runner's own state wins over the process's, and a guessed pair never turns to background from its process's shells.
Alternative discarded: reading each pane's foreground processes (`herdr pane get`) on every refresh to match by pid, one extra command per pane every few seconds.

Moving the pairing out keeps `DetectRunningAgentsUseCase.kt` under its 400-line cap and its constructor defaults at 10.

### Background shells per process

`withBackgroundShells` looks up the shells of each Claude agent's own `pid` when its turn ended, instead of every Claude process of the worktree, and skips agents whose runner pairing was a guess.

### One notification key per session

`observedAgents` sets `agentId` to the agent's process (`claude@<pid>`), then its Herdr pane, then its Herdr app terminal, then its name.
The process comes first so a Herdr read that fails for 30 seconds doesn't change a session's key and lose its last known state.
When two agents of a worktree would still share a key (two Orca agents of one name without a process), the later ones get `#2`, `#3`… in detection order.
Pending notifications from before the update are keyed by name and are dropped once, which at most skips one notification after updating.

### CLI messages

Removal and cleanup messages that list running agents by name (`claude, claude is running`) name each agent once.
`taxilane status` lists each session, which the modified `claude-session-names` requirement states.

## Risks / Trade-offs

- A Claude process paired with the wrong pane when session ids are missing shows the other session's name in `taxilane status` → only without hooks and with a Herdr older than `agent_session`; the state shown per pane is still Herdr's.
- A non-Claude agent run in two terminals outside any runner shows once → same as today; documented in the spec.
- `taxilane status` and `--json` list more agents for the same worktree → scripts that took the first `claude` keep working; ones that expected one per name see several.
