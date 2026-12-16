# Proposal

Issue: #424

## Why

Herdr's agent sidebar is where switching between agents is effortless, but its state is coarser than Taxilane's: Herdr can't tell an agent whose turn ended from one whose turn ended while a background shell still runs, and its idle/done split depends on whether the pane was viewed. To know which agent needs them, users keep Taxilane's desktop window open next to Herdr. Herdr 0.9.5 offers display-only pane metadata, so Taxilane can show its own state where the user already looks.

## What Changes

- Taxilane reports the state it knows for each agent running in a Herdr pane (needs you, done, in background, working, idle) as Herdr pane metadata: the visible agent name (`claude · needs you`), the state labels Herdr shows in its `state_text` token, and a custom `$taxilane` token users can place and colour in their sidebar layout.
- The report is display-only: Herdr's own state, waits, notifications and icons are unchanged, and Taxilane never takes lifecycle authority over the pane.
- `taxilane hook agent-state`, when it runs inside a Herdr pane, starts a background report for that pane after recording the session's state, so Herdr is updated with the desktop app closed; on `SessionEnd` it clears the pane's metadata.
- The desktop app's periodic check reports the agents it sees in Herdr panes whenever their state changes, and clears panes whose agent is gone, which also covers transitions no hook fires (a background shell finishing).
- The texts follow the app's language preference.
- The docs show a sidebar layout with value-based colours for the `$taxilane` token, in English and Spanish.
- Orca keeps its existing board status and comment, which already carry Taxilane's state. The Herdr app runner is left out: its `hc label` terminal labels aren't shown in its agent list, so it has no equivalent.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-integration`: adds reporting Taxilane's agent state to Herdr's agent sidebar as pane metadata, from the `agent-state` hook and the desktop app's periodic check.

## Impact

- Core: a new `HerdrClient` operation to report and clear pane metadata, its CLI adapter (`herdr pane report-metadata`) and the in-memory fake with its contract scenario; a use case that turns detected agents into pane metadata; localized state texts.
- CLI: a new internal hook subcommand started in the background by `hook agent-state`.
- Desktop app: the periodic runner sync also reports to Herdr.
- Docs: `docs/agents.md` and its Spanish translation, CLI help.
- Requires Herdr 0.9.5 or newer for `pane report-metadata`; older Herdr versions reject the command and the report is skipped silently.
