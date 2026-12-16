# Spec Delta

## ADDED Requirements

### Requirement: Agent state shown in Herdr's agent sidebar
For each agent Taxilane detects in a Herdr pane with a known state, Taxilane SHALL report to that pane, as Herdr display-only metadata, the state's label in the app's language: the visible agent name `<agent> · <label>`, the same label for every Herdr state label, and a `taxilane` token holding the label. The labels SHALL be the ones the desktop app shows for each state.

#### Scenario: Blocked agent shows that it needs you
- **WHEN** Taxilane detects a `claude` agent blocked on a permission prompt in Herdr pane `w1:p1` and the app's language is English
- **THEN** Taxilane reports to pane `w1:p1` the visible agent name `claude · needs you`, the state label `needs you` for `idle`, `working`, `blocked`, `done` and `unknown`, and the token `taxilane` with value `needs you`

#### Scenario: Turn ended with a background shell running
- **WHEN** a `claude` agent in a Herdr pane ended its turn while a background shell it started is still running
- **THEN** the label Taxilane reports for that pane is `in background`, not `done`, whatever Herdr's own state for the pane is

#### Scenario: Labels follow the app's language
- **WHEN** the app's language is Spanish and the agent's turn ended
- **THEN** the visible agent name is `claude · terminado` and the token's value is `terminado`

### Requirement: Herdr metadata is display-only
Taxilane's report SHALL only change presentation: it SHALL NOT report an agent lifecycle state, take lifecycle authority over the pane or change Herdr's waits and notifications. The visible agent name and state labels SHALL apply only while Herdr detects the same agent in the pane.

#### Scenario: Agent exits from its pane
- **WHEN** Taxilane reported `claude · done` to a pane and the `claude` process exits, leaving the shell
- **THEN** Herdr no longer shows the reported agent name or state labels for that pane

### Requirement: The agent-state hook reports to its Herdr pane
When `taxilane hook agent-state` runs inside a Herdr pane (`HERDR_ENV=1` and `HERDR_PANE_ID` set) for a session in a worktree of a repository, Taxilane SHALL start, in the background and without delaying the hook, a report of the agent's state to that pane. For `SessionEnd` it SHALL clear the metadata it reported to that pane instead.

#### Scenario: Stop event inside Herdr with the desktop app closed
- **WHEN** Claude Code fires `Stop` in Herdr pane `w1:p1`, in a worktree of a repository, and the desktop app isn't running
- **THEN** the hook returns at once and, in the background, Taxilane reports the agent's state to pane `w1:p1`

#### Scenario: Session ends
- **WHEN** Claude Code fires `SessionEnd` in Herdr pane `w1:p1`
- **THEN** Taxilane clears the visible agent name, the state labels and the `taxilane` token it reported to pane `w1:p1`

#### Scenario: Hook outside Herdr
- **WHEN** the hook runs without `HERDR_ENV=1` or without `HERDR_PANE_ID`, or in a multirepo folder or outside a repository
- **THEN** Taxilane starts no Herdr report

### Requirement: The desktop app reports state changes to Herdr
On each periodic check that reads agents, the desktop app SHALL report to Herdr the state of each agent it detects in a Herdr pane only when the pane's label differs from the last one it reported, and SHALL clear the metadata of panes it reported to whose agent it no longer detects.

#### Scenario: Background shell finishes without a hook
- **WHEN** the desktop app reported `in background` to a pane and, on a later check, the agent's background shell has finished
- **THEN** the app reports `done` to that pane

#### Scenario: Unchanged state
- **WHEN** two consecutive checks detect the same agent in the same pane with the same state
- **THEN** the app reports to that pane only once

### Requirement: Herdr reporting failures are silent
When Herdr isn't installed, its server isn't running, or it rejects the metadata report (for example a Herdr version without `pane report-metadata`), Taxilane SHALL skip the report without an error, message or non-zero exit code, and the hook and the desktop app SHALL behave as before.

#### Scenario: Herdr not running
- **WHEN** the hook's background report or the app's check tries to report while Herdr's server isn't running
- **THEN** nothing is reported, no error is shown and the hook exits with code 0
