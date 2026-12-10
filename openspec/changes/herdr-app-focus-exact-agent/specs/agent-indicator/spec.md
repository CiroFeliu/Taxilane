## ADDED Requirements

### Requirement: Focus the exact Herdr app terminal
When the agent an indicator click focuses runs in the Herdr app, the click SHALL focus the terminal that agent runs in, even when other agents run in other terminals of the same worktree. "Open in Herdr app" in the desktop app SHALL likewise focus the terminal of the worktree's detected Herdr app agent that needs the user, else of the first one detected.

#### Scenario: Several agents in the Herdr app
- **WHEN** a worktree runs Claude, working, and Codex, needing the user, in two terminals of the Herdr app
- **THEN** only Codex's line says "click to focus", and clicking the indicator focuses Codex's terminal in the Herdr app

#### Scenario: Open in Herdr app with several agents
- **WHEN** the same worktree is opened with "Open in Herdr app"
- **THEN** Codex's terminal is focused
