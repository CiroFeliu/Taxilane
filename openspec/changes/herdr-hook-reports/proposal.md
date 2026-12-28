# Proposal

## Why

Four bugs make the agent state Taxilane reports to Herdr wrong or wasteful (issues #565, #566, #567 and #568): Claude Code's native installation on Linux isn't recognised as the agent's process, compacting a conversation clears the state of a live session, a slow hook of an older event can outrank a newer one, and every repeated `Stop` leaves one more background watch polling for up to twelve hours.

## What Changes

- The Claude Code process is recognised when its executable is named `claude` or `claude.exe`, or is a file of a `claude/versions` folder, which is what Java reports on Linux for the native installation. The same rule decides the agent's process of a hook, whether a hook runs nested in another Claude Code session and whether a registered session is still alive.
- `SessionStart` clears the pane only when a new session starts. A `SessionStart` whose `source` is `compact` continues a live session and leaves the pane alone. Every other source (`startup`, `resume`, `clear`, `fork`), a missing one and one Taxilane doesn't know still clear it.
- The sequence of a report is the time the `agent-state` hook started handling the event, taken before Git, the session file or the notification.
- A watch ends, reporting nothing, when a newer report to the same pane starts watching, also when both show the same state. The newest watch is written to a small file under `~/.taxilane/herdr-watches/`, since Herdr doesn't tell which sequence it last accepted.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-integration`: which `SessionStart` sources clear the pane, when the sequence of a report is taken, a newer report of the same state taking over the watch, and how the Claude Code process is recognised.

## Impact

- `cli`: `CliProcesses.kt` (`claudeAncestorPid`), `TaxilaneCli.kt` (`hookSessionStart`, `hookAgentState`, without growing the file), `HerdrStateHook.kt` (wiring of the watch file).
- `core`: `ClaudeSessionNaming.kt` (`isLiveClaudeProcess`), `HerdrAgentStateReporter.kt`, a new shared rule for Claude's executable, a new class for the watch file and its entry in `TaxilaneFiles`.
- A new folder in the user's data, `~/.taxilane/herdr-watches/`, with one small file per watched pane; older versions ignore it.
- Docs: `docs/architecture/cli.md` and `docs/architecture/infrastructure.md`, with their Spanish translations.
- No change to Herdr's commands, to the hooks Taxilane installs or to their arguments.
