## ADDED Requirements

### Requirement: Focus the agent asked for
When the desktop app asks to focus a specific Herdr app terminal of a worktree, because the user clicked its agent or the worktree's detected agents point at it, and that terminal is still live in the worktree's folder, opening the worktree in the Herdr app SHALL focus that terminal. Otherwise it SHALL behave as when no terminal is asked for.

#### Scenario: Several agents, one asked for
- **WHEN** Claude and Codex are live in two terminals of the worktree's folder and the desktop app asks to focus Codex's terminal
- **THEN** the app focuses Codex's terminal, not Claude's, and the outcome is "focused"

#### Scenario: Asked-for terminal is gone
- **WHEN** the terminal the desktop app asks for is no longer live in the worktree's folder but another agent is
- **THEN** the app focuses the other live agent and the outcome is "focused"

#### Scenario: Asked-for terminal is gone and no agent is live
- **WHEN** the terminal the desktop app asks for is gone and no agent is live in the worktree's folder
- **THEN** Taxilane opens the worktree with its agent as when nothing was asked for
