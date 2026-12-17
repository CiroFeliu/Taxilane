# Proposal

Issue: #424

## Why

Herdr's agent sidebar is where switching between agents is effortless, but its state is coarser than Taxilane's: Herdr can't tell an agent whose turn ended from one whose turn ended while a background shell still runs, and its idle/done split depends on whether the pane was viewed. To know which agent needs them, users keep Taxilane's desktop window open next to Herdr. Herdr 0.9.5 offers display-only pane metadata, so Taxilane can show its own state where the user already looks.

## What Changes

- Taxilane reports the state Claude Code's hooks record for each Claude session running in a Herdr pane when it says more than Herdr's own (needs you, done, in background, idle) as Herdr pane metadata: the visible agent name (`claude · needs you`) and the state labels Herdr shows in its `state_text` token, which users can place and colour in their sidebar layout.
- The report is display-only: Herdr's own state, waits, notifications and icons are unchanged, and Taxilane never takes lifecycle authority over the pane.
- `taxilane hook agent-state`, when it runs inside a Herdr pane, starts a background report of the state it just recorded to that pane, so Herdr is updated with the desktop app closed and each session's pane gets its own state; on `SessionEnd` it clears the pane's metadata.
- When the agent is working, the report is cleared so Herdr's own state shows, which also covers an interrupted turn. After reporting needs you or in background, the background report follows the pane until the transition no hook fires (a prompt answered or dismissed, a background shell finishing). The pane is found by Claude's session, so moving it doesn't lose it.
- The texts follow the app's language preference.
- The docs show a sidebar layout with value-based colours for the `state_text` token, in English and Spanish.
- Only Claude is reported: for other agents, Taxilane's state comes from Herdr itself, so there is nothing to add. The desktop app doesn't report: its detection keeps one Claude per worktree, so its reports fought with the hooks' (reviewed and dropped in this change).
- Orca keeps its existing board status and comment, which already carry Taxilane's state. The Herdr app runner is left out: its `hc label` terminal labels aren't shown in its agent list, so it has no equivalent.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-integration`: adds reporting Claude's state, as Taxilane knows it, to Herdr's agent sidebar as pane metadata, from the `agent-state` hook.

## Impact

- Core: a new `HerdrClient` operation to report and clear pane metadata, its CLI adapter (`herdr pane report-metadata`) and the in-memory fake; the agent list also reads the agent name Herdr shows; a use case that reports a hook's state and follows the transitions without a hook; localized state texts.
- CLI: a new internal hook subcommand started in the background by `hook agent-state`.
- Desktop app: unchanged, apart from a test that its state texts match the core's.
- Docs: `docs/agents.md` and its Spanish translation, CLI help.
- Requires Herdr 0.9.5 or newer for `pane report-metadata`; older Herdr versions reject the command and the report is skipped silently.
