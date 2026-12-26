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
