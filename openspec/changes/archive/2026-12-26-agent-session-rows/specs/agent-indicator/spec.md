# Spec Delta

## ADDED Requirements

### Requirement: Session names in the tooltip
When several agents run in the same place, each agent's line in the indicator's tooltip SHALL start with its session's name (see `agent-session-rows`) when it has one other than the agent's name. With a single agent the tooltip SHALL NOT name the session.

#### Scenario: Several named sessions
- **WHEN** the Claude sessions `Release notes`, which needs the user, and `Docs`, working, run in Herdr in the same worktree
- **THEN** the row's tooltip lists "Release notes: Claude · needs you · in Herdr — click to focus" and "Docs: Claude · working · in Herdr"

#### Scenario: Multirepo agent with several sessions
- **WHEN** two named Claude sessions run in a multirepo folder
- **THEN** the tooltip of the multirepo view's header names both

#### Scenario: Single session
- **WHEN** only the session `Release notes` runs in a worktree
- **THEN** the tooltip lists "Claude · needs you · in Herdr — click to focus"

## MODIFIED Requirements

### Requirement: Runner an agent runs in
An agent SHALL be taken as running in Herdr when Herdr reports its pane, and in Orca when Orca reports its state or its terminal. Otherwise its runner SHALL be unknown, including when only Claude Code's hooks report it.

#### Scenario: Reported by Herdr
- **WHEN** Herdr reports Claude in one of its panes
- **THEN** Claude runs in Herdr

#### Scenario: Orca terminal in a state Taxilane doesn't know
- **WHEN** Orca reports Claude in one of its terminals with a state Taxilane doesn't know
- **THEN** Claude runs in Orca

#### Scenario: Reported only by Claude Code's hooks
- **WHEN** Claude Code's hooks report Claude as working and neither Herdr nor Orca report it
- **THEN** Claude's runner is unknown
