# Design

## Context

See proposal.md for the motivation. Today Taxilane reads Herdr (`herdr agent list`) to learn which agent runs in which pane and merges that with its own sources: the `agent-state` hook records, Claude Code's session registry and the background-shell check, which turns a `done` Claude into `in background`. It already pushes its state outward to one runner: Orca's board, from the desktop app's periodic check (`syncOrca`) and from `hook agent-state`, which starts `taxilane orca sync <path>` in the background.

Herdr 0.9.5 offers `herdr pane report-metadata --source <id> <pane>` with display-only fields (`--display-agent`, `--state-label STATUS=TEXT`, `--token NAME=VALUE`, their `--clear-*` forms) and guards (`--agent <label>` applies the name and state labels only while that agent is detected in the pane; `--seq` drops stale reports from the same source). Tokens aren't guarded and stay until cleared or the pane closes.

## Goals / Non-Goals

**Goals:**
- Herdr's sidebar shows Taxilane's state for agents in Herdr panes, with the desktop app closed.
- The state comes from the core; the Herdr adapter only decides how to show it.

**Non-Goals:**
- Changing Herdr's icon or semantic state, waits or notifications.
- Telling apart several Claude sessions in the same worktree: they share the worktree's state, as in the desktop app today.
- Writing the user's Herdr `config.toml`: the coloured layout is documented, not installed.

## Decisions

### Display-only metadata, not `report-agent`
`herdr pane report-agent` would change Herdr's semantic state, but it takes lifecycle authority from Herdr's own Claude detection, only knows `idle|working|blocked|unknown` (no done, no background) and must be released when the agent exits. Metadata changes text only, so a Taxilane bug can't break Herdr's waits or notifications.

### Three fields per report
- `--display-agent "<agent> · <label>"`: visible with Herdr's default sidebar layout, so it works with no configuration.
- `--state-label <status>=<label>` for all five Herdr statuses: whatever Herdr thinks, its `state_text` token shows Taxilane's label.
- `--token taxilane=<label>`: for users who lay out the row themselves and colour it with Herdr's value rules.
All with `--source taxilane`, `--agent <agent>` and `--seq <epoch millis>`. Alternative considered: only the token, which needs every user to edit their config before seeing anything; only the name, which can't be coloured. The user chose both.

### Two reporters: the hook and the app
- `hook agent-state` reads `HERDR_ENV`/`HERDR_PANE_ID` from its own environment (Claude Code runs it inside the pane) and starts `taxilane hook herdr-state <worktree> <pane>` in the background, through the same launcher Orca's sync uses, so the hook stays fast. That command detects the worktree's agents, picks the one in that pane, and reports it. For `SessionEnd` it starts a clear instead, because the agent is no longer detectable and the token isn't guarded.
- The desktop app's periodic check already calls `syncOrca` with each worktree's agents; it becomes a runner sync that also reports to Herdr. A reporter kept by the app remembers the last label per pane, reports only changes and clears panes whose agent disappeared. This covers transitions no hook fires, such as a background shell finishing.
Alternative considered: a long-running `taxilane herdr watch` process or a Herdr plugin action. Herdr plugins only run commands on events, and a watcher is a new daemon to install and keep alive; the hook plus the app (which keeps running in the tray when its window is hidden) cover the cases without one.

### Labels live in the core
The CLI needs the texts, so `AgentState` → label in English and Spanish moves into a core text table keyed by `AppLanguage`, read from the language preference. The desktop app keeps its own `agentPhaseName`; a test checks both give the same words for every state, so they can't drift. `null` state (agent running without a known state) reports nothing and clears what was reported.

### Failures are swallowed in the adapter's caller
The reporter catches `WorktreeError` from `herdr` (not installed, server down, unknown subcommand in an older Herdr) and moves on. The background hook always exits 0.

### Herdr app and Orca
Orca already shows Taxilane's state on its board card and comment; unchanged. The Herdr app (`hc`) only has terminal labels (`hc label <t> k=v`) and nothing says its agent list shows them, so it gets no reporter; a follow-up can add one if it gains display metadata.

### File length caps
`TaxilaneCli.kt` has 5 lines below its cap and `AppContainer.kt` and `WorktreeBoard.kt` are at theirs. The new hook command lives in its own file with only a dispatch line in `TaxilaneCli.kt`; the app's runner sync moves out of `AppContainer.kt` into a file of its own; the board only renames its `syncOrca` parameter.

## Risks / Trade-offs

- [The token outlives the agent if neither `SessionEnd` nor the app clears it, e.g. Claude is killed with the app closed] → the name and state labels are guarded by `--agent`; the token is only visible to users who placed it, and the next report or the app's next check clears it.
- [With the app closed, a background shell finishing without a new turn keeps `in background`] → Claude Code usually starts a turn when a background task ends, which fires the hooks; the app covers it when running.
- [A background report from an old hook arrives after a newer one] → `--seq` with the report's time makes Herdr drop the stale one.
- [The visible agent name is longer] → it's the documented way to change the name; users who prefer the token can configure their row and ignore the name.

## Migration Plan

Nothing to migrate. Users get the name and labels after updating Taxilane, as long as Claude Code's hooks are installed. Rolling back leaves metadata until the panes close or the agents exit.
