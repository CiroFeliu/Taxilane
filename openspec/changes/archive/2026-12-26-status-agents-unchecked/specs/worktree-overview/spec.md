## ADDED Requirements

### Requirement: An empty answer about running agents is only trusted when they ended
When `lsof` ends with code 1 without reporting any of the agent processes, the system SHALL count the inspection as failed if one of them, run by the same user, is still running, and as no agent running otherwise.

#### Scenario: Folders not reported for a live agent
- **WHEN** Claude is running, `lsof` ends with code 1 without reporting any process, and Claude is still running afterwards
- **THEN** the inspection counts as failed, instead of as no agent running

#### Scenario: The agents ended meanwhile
- **WHEN** Claude ends after the processes are listed and `lsof` ends with code 1 without reporting any process
- **THEN** the inspection counts as good, with no agent running

#### Scenario: Another user's agent
- **WHEN** the only `claude` process belongs to another user and `lsof` ends with code 1 without reporting it
- **THEN** the inspection counts as good, with no agent running
