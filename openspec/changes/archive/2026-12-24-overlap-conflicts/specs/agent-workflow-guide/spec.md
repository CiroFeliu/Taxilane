# agent-workflow-guide Specification Delta

## MODIFIED Requirements

### Requirement: Rule for overlapping changes
The `worktrees` topic SHALL tell agents to run `taxilane overlap` before opening a pull request and, when it lists files, to tell the person which files and worktrees they share and which of them would conflict. The rule SHALL NOT be in the session-start context.

#### Scenario: Guide
- **WHEN** the user runs `taxilane guide worktrees`
- **THEN** the output says to run `taxilane overlap` before opening a pull request and to tell the person about the files it lists and which would conflict

#### Scenario: Session context
- **WHEN** a Claude Code session starts in a worktree
- **THEN** the context doesn't include the rule about `taxilane overlap`
