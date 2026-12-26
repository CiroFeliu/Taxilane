# Spec Delta

## ADDED Requirements

### Requirement: A command that ran out of time is described as such
When a command doesn't finish within its time limit, the error SHALL say which program didn't answer and within what time, and suggest trying again. It SHALL NOT say that the program couldn't be started nor suggest installing it.

#### Scenario: Git runs out of time
- **WHEN** a `git` command doesn't finish within 10 seconds and its error is shown
- **THEN** the error says that git didn't answer within that time and suggests trying again in a moment
