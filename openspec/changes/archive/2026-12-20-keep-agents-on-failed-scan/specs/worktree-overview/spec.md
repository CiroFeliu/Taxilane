## ADDED Requirements

### Requirement: Session records survive a failed process scan
A session record SHALL only be discarded as stale when the machine's processes were read and its session's process wasn't among them. When they can't be read, every record SHALL be kept.

#### Scenario: State known again after a failed scan
- **WHEN** Claude runs in a worktree with a record saying blocked, the processes can't be read once, and they can be read afterwards
- **THEN** Claude is shown as blocked again

#### Scenario: Stale record after a scan that works
- **WHEN** the processes are read and the Claude process of a record isn't among them
- **THEN** the record is discarded
