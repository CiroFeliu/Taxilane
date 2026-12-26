# Spec Delta

## ADDED Requirements

### Requirement: Reason of an unavailable status in the Status section
When the selected worktree's status can't be read, the detail's Status section SHALL say that it is unavailable and why, in the selected language.

#### Scenario: Git runs out of time
- **WHEN** the selected worktree's status couldn't be read because Git ran out of time
- **THEN** the Status section says that the status is unavailable and that Git didn't answer in time
