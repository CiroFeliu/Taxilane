# Design

## Context

See proposal.md for the motivation. Today Taxilane reads Herdr (`herdr agent list`) to learn which agent runs in which pane and merges that with its own sources: the `agent-state` hook records, Claude Code's session registry and the background-shell check, which turns a `done` Claude into `in background`. It already pushes its state outward to one runner: Orca's board, from the desktop app's periodic check (`syncOrca`) and from `hook agent-state`, which starts `taxilane orca sync <path>` in the background.

Herdr 0.9.5 offers `herdr pane report-metadata --source <id> <pane>` with display-only fields (`--display-agent`, `--state-label STATUS=TEXT`, `--token NAME=VALUE`, their `--clear-*` forms) and guards (`--agent <label>` applies the name and state labels only while that agent is detected in the pane; `--seq` drops stale reports from the same source). Tokens aren't guarded and stay until cleared or the pane closes.

## Goals / Non-Goals

**Goals:**
- Herdr's sidebar shows Taxilane's state for Claude sessions in Herdr panes, with the desktop app closed.
- The state comes from the core; the Herdr adapter only decides how to show it.

**Non-Goals:**
- Changing Herdr's icon or semantic state, waits or notifications.
- Reporting agents other than Claude: Taxilane's state for them is Herdr's own.
- Writing the user's Herdr `config.toml`: the coloured layout is documented, not installed.

## Decisions

### Display-only metadata, not `report-agent`
`herdr pane report-agent` would change Herdr's semantic state, but it takes lifecycle authority from Herdr's own Claude detection, only knows `idle|working|blocked|unknown` (no done, no background) and must be released when the agent exits. Metadata changes text only, so a Taxilane bug can't break Herdr's waits or notifications.

### Two guarded fields per report
- `--display-agent "claude · <label>"`: visible with Herdr's default sidebar layout, so it works with no configuration.
- `--state-label <status>=<label>` for all five Herdr statuses: whatever Herdr thinks, its `state_text` token shows Taxilane's label, and users colour it with Herdr's value rules.
Both with `--source taxilane`, `--agent claude` (checked against the real Herdr: a report for another agent isn't shown) and `--seq`. The user first chose the name plus a custom `$taxilane` token for colouring. Review showed the token isn't guarded by `--agent`, so it would keep a stale label after a crash with nobody left to clear it; `state_text` carries the same label, is guarded and takes the same colour rules, so the token was dropped.

### Only the hook reports, and it owns its pane
`hook agent-state` reads `HERDR_ENV`/`HERDR_PANE_ID` from its own environment (Claude Code runs it inside the pane) and starts `taxilane hook herdr-state <pane> --seq <event time> --state <state> --pid <claude pid>` in the background, through the same launcher Orca's sync uses, so the hook stays fast. That process reports the state the hook just recorded, as in background when the Claude process has a background shell, without detecting the worktree's agents, so each session's pane gets its own state. For `SessionEnd` it starts `--clear` instead.

Working is not reported: the hook clears the pane and Herdr's own working state shows. Interrupting a turn with Esc fires no hook, and Herdr already shows it going idle, which a reported `working` label would hide.

Two other transitions fire no hook: answering or dismissing a permission prompt (needs you → working or idle) and a background shell ending (in background → done). After reporting one of those two states, the background process stays and checks every 5 seconds, for at most 12 hours:
- After needs you, Herdr's state for the pane. It clears the pane once Herdr shows anything other than blocked, except a working seen before Herdr ever showed blocked: some notifications (an elicitation dialog) wait for the user while Herdr still says working, and Herdr's detection can lag. The price is that a prompt answered within the first 5 seconds, before a check sees it blocked, keeps `needs you` until the next hook event.
- After in background, Claude's background shells, through `ps`. A failed listing says nothing, so the watch checks again instead of reporting done; at the hook, a failed listing shows in background and lets the watch decide.
The watch's report carries the event's sequence plus one, so any later hook event wins. It stops as soon as Herdr shows the pane with another name than the one it reported (a later hook reported, the session ended, the agent exited); a failed read of Herdr is retried at the next check.

Herdr's pane ids belong to a workspace, so moving a pane to another tab or workspace changes it while Claude keeps the `HERDR_PANE_ID` it started with. Herdr's agent list gives each Claude pane its session id (`agent_session.value`), so the hook passes `--session` and the report goes to the pane showing that session, or to `HERDR_PANE_ID` when Herdr shows none; the watch finds the pane the same way. When the `HERDR_PANE_ID` pane shows another Claude session (a nested session the ancestor check missed, or an id reused after a move), nothing is reported.

A session that can't clear its pane (a crash, or a `SessionEnd` that runs after Claude left Herdr's list and finds a moved pane's old id) leaves its label, which the `--agent claude` guard would show again on the next `claude` started there. `taxilane hook session-start` therefore also starts a clear of its pane. Alternative considered: `--ttl-ms`, which would also expire labels that are still right, such as a long `done`.

A nested `claude -p` run by the pane's agent inherits `HERDR_PANE_ID`; its hooks would report over the outer agent's pane. The hook skips the report when its Claude process has another Claude process among its ancestors.

Alternatives considered:
- The desktop app reporting from its agent detection, which a first version did. Three review rounds showed it fights with the hooks: detection keeps one Claude per worktree with the most urgent state of its sessions, the app's dedupe cache doesn't see the hooks' reports, and some reads (refresh on focus, reloads after a commit) bypassed it. With the watch, the hook covers what the app was there for, with the app closed.
- A long-running `taxilane herdr watch` process or a Herdr plugin action. Herdr plugins only run commands on events, and a daemon has to be installed and kept alive; the watch lives only while a transition is pending.

### Sequence and failures
Each report carries a sequence Herdr uses to drop stale reports: the hook event's time, plus one for the watch's report. Every Herdr call has a 5-second limit and a failure is swallowed, so the background process always exits 0.

### Labels live in the core
The CLI needs the texts, so `AgentState` → label in English and Spanish moves into a core text table keyed by `AppLanguage`, read from the language preference. The desktop app keeps its own `agentPhaseName`; a test checks both give the same words for every state, so they can't drift.

### No contract battery for Herdr
The contract batteries under `core/src/test/kotlin/dev/taxilane/contract/` run against real adapters on the CI machine; there is none for Herdr, whose adapter needs a running Herdr server, and this change doesn't add one. `CliHerdrClient` is tested on the exact argv and fixture responses like the rest of its operations, and `FakeHerdrClient` records the reports and plays a sequence of agent listings.

### Herdr app and Orca
Orca already shows Taxilane's state on its board card and comment; unchanged. The Herdr app (`hc`) only has terminal labels (`hc label <t> k=v`) and nothing says its agent list shows them, so it gets no reporter; a follow-up can add one if it gains display metadata.

### File length caps
`TaxilaneCli.kt` has 5 lines below its cap. The new hook command lives in its own file with only a dispatch line and its wiring in `TaxilaneCli.kt`.

## Risks / Trade-offs

- [A prompt answered before the first check keeps `needs you` until the next hook event] → the first check comes 5 seconds after the report; the turn's `Stop` replaces it.
- [A watch keeps a JVM process alive while an agent waits for you or runs a long background shell, such as a dev server] → one per pending transition, it only reads every 5 seconds, ends when anything else is reported to the pane and gives up after 12 hours.
- [A Herdr restart drops all metadata] → the next hook event reports it again.
- [Claude sessions whose hooks aren't installed show nothing] → the docs say the hooks are needed; Herdr's own name and state stay.
- [The visible agent name is longer] → it's the documented way to change the name in Herdr's default layout.

## Migration Plan

Nothing to migrate. Users get the name and labels after updating Taxilane, as long as Claude Code's hooks are installed. Rolling back leaves metadata until the panes close or the agents exit.

## After review: translated states and colours by default

The user found Herdr's own state text in English while the app was in Spanish: when Taxilane gave the pane back to Herdr, Herdr's untranslated `working` and `idle` showed. Instead of clearing, Taxilane now clears only the visible name and sets the five state labels to Herdr's own state, translated (Herdr merges state labels, so all five are sent; it refuses clearing and setting them in one call). Herdr's real state still shows, in the app's language.

Colours had to be transparent: updating Taxilane is enough. Herdr 0.9.5 has no colour in pane metadata and no way for a plugin to add config, so Taxilane writes the layout into Herdr's `config.toml` itself, from the background report:
- Once per user, recorded in `~/.taxilane/herdr-sidebar-colors` (`added`, `skipped` or `rejected`), so deleting the block sticks.
- Never when a non-comment line of the config mentions the sidebar: the user's own layout wins, and the docs show how to add the rules by hand.
- Herdr's `server reload-config` must answer `applied` without diagnostics; otherwise the original file comes back (or is deleted if there was none), Herdr reloads it, and Taxilane doesn't try again.
- The block carries a TOML comment saying Taxilane added it and how to remove it.
Alternative considered: a command or a Settings switch to add it, which isn't transparent.
