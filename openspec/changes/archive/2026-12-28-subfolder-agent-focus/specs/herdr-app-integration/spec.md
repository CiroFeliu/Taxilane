# Spec Delta

## ADDED Requirements

### Requirement: Terminals that belong to a checkout
When opening a worktree or the main checkout in the Herdr app, Taxilane SHALL count as the checkout's the terminals and spaces whose folder is the checkout's or a subfolder of it, except those in a folder that is, or is inside, another checkout nested in it (a folder with a `.git` entry). These SHALL be the same terminals agent detection gives that checkout. The multirepo folder SHALL only count the terminals in exactly that folder.

#### Scenario: Agent in a subfolder of the main checkout
- **WHEN** an agent runs in a Herdr app terminal in `~/projects/main-repo/app`, the main checkout's row shows it and the user clicks it
- **THEN** the app focuses that terminal, the outcome is "focused" and no agent is started

#### Scenario: Agent of a worktree nested in the main checkout
- **WHEN** the only live agent runs in `~/projects/main-repo/.claude/worktrees/x`, a worktree nested in the main checkout, and the user opens the main checkout in the Herdr app
- **THEN** that agent isn't focused, a new space opens in the main checkout's folder and the outcome is "opened"

#### Scenario: Agent in a subfolder of a worktree
- **WHEN** an agent runs in a Herdr app terminal in a subfolder of worktree `TASK-123` and the user opens `TASK-123` in the Herdr app
- **THEN** the app focuses that terminal and the outcome is "focused"

#### Scenario: Agents in the checkout's folder and in a subfolder
- **WHEN** one agent runs in the main checkout's folder and another in a subfolder, and the user opens the main checkout in the Herdr app without asking for a terminal
- **THEN** the app focuses the agent in the checkout's own folder

#### Scenario: Session of an agent in a subfolder
- **WHEN** the only live agent is a Claude session named `main-repo-app` in `~/projects/main-repo/app` and the user runs `taxilane open ~/projects/main-repo --herdr-app --json`
- **THEN** the output reports `session_name` `main-repo-app`
