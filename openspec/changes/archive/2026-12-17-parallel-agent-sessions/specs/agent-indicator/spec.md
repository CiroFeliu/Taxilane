## MODIFIED Requirements

### Requirement: Several agents
When several agents run in the same place, the most urgent one SHALL be shown (needs you, then done, working, in background, running and idle), followed by a "+N" count of the others. Each session of the same agent SHALL count as one agent.

#### Scenario: Two agents
- **WHEN** Codex is working and Claude needs the user in the same worktree
- **THEN** the indicator shows "Claude · needs you" with "+1"

#### Scenario: Done before in background
- **WHEN** Codex is done and Claude runs in background in the same worktree
- **THEN** the indicator shows "Codex · done" with "+1"

#### Scenario: Several sessions of the same agent
- **WHEN** six Claude sessions run in the same worktree, one blocked and five working
- **THEN** the indicator shows "Claude · needs you" with "+5", and its tooltip has a line for each session
