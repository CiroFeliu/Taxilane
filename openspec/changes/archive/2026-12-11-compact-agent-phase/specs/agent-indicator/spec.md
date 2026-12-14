## MODIFIED Requirements

### Requirement: Dot, name and state
An agent SHALL be shown as the agent icon in its state's status color (warning for needs you, info for working, in background and running, success for done, neutral for idle), followed by its name and its state in the interface font, not the monospaced font. The same icon SHALL be used for every agent and every state. In a compact place the indicator SHALL show only the icon, at the same size and in the same color, with the name and state in its tooltip and accessible name.

#### Scenario: Compact row
- **WHEN** the worktree list is narrow and Claude needs the user
- **THEN** the row shows the agent icon in the warning color without Claude's name next to it, and hovering it says Claude needs you

#### Scenario: Same icon for every agent
- **WHEN** Claude is working in one worktree and Codex is done in another
- **THEN** both rows show the same agent icon, Claude's in the info color and Codex's in the success color

#### Scenario: In background in the info color
- **WHEN** Claude runs in background in a worktree
- **THEN** the row shows the agent icon in the info color, as for a working agent

#### Scenario: Icon legible on its surfaces
- **WHEN** the agent icon is shown in any state color on a worktree row, a selected worktree row, the sidebar, a selected sidebar entry or the inspector, in the light or the dark theme
- **THEN** the icon's color has a contrast of at least 3:1 against that surface

## ADDED Requirements

### Requirement: State under the icon in compact rows
In a compact row of the worktree list or of a change, the line under the agent icon SHALL show the state in short text, without the agent's name, followed by +N for the other agents, cut with an ellipsis when it doesn't fit; the longest state SHALL fit whole. A device icon, when there is one, SHALL be shown next to the agent icon. Wide rows SHALL NOT show this line.

#### Scenario: State under the icon
- **WHEN** the worktree list is narrow and Claude needs the user
- **THEN** the row shows "needs you" under the agent icon

#### Scenario: Device next to the agent
- **WHEN** the worktree list is narrow, Claude works in a worktree and its emulator runs
- **THEN** the row shows the emulator icon next to the agent icon and "working" under them

#### Scenario: Several agents
- **WHEN** the worktree list is narrow, Claude needs the user and Codex works in the same worktree
- **THEN** the row shows "needs you" and "+1" under the agent icon

#### Scenario: Longest state
- **WHEN** the worktree list is narrow, the interface is in Spanish and Claude runs in background
- **THEN** the row shows "en segundo plano" whole under the agent icon

#### Scenario: Wide row
- **WHEN** the worktree list is wide and Claude works in a worktree
- **THEN** the row shows the agent icon followed by "Claude · working" and no separate state line

### Requirement: Compact state acts as the icon
Clicking the state under the agent icon SHALL do what clicking the icon does, and assistive technologies SHALL NOT read the state a second time.

#### Scenario: Click the state
- **WHEN** the worktree list is narrow, Claude needs the user in Herdr and the user clicks "needs you" under the icon
- **THEN** Herdr focuses Claude's pane
