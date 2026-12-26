# Spec Delta

## ADDED Requirements

### Requirement: Session names in the Agent section
When several agents run in the worktree, the detail's Agent section SHALL show each one's session name (see `agent-session-rows`) next to its indicator, when it has one other than the agent's name. With a single agent the section SHALL NOT name the session.

#### Scenario: Several sessions
- **WHEN** the Claude sessions `Release notes` and `Docs` run in the selected worktree
- **THEN** the Agent section shows both indicators, one with `Release notes` and the other with `Docs`

#### Scenario: Single session
- **WHEN** one Claude session runs in the selected worktree
- **THEN** the Agent section looks the same as without session names
