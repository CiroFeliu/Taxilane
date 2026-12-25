## ADDED Requirements

### Requirement: The provisioning record fake follows the real store
A battery of provisioning record behaviour SHALL run against the real store on a temporary folder and against its fake, with the same scenarios and the same expected results, including the marks of provisionings in progress.

#### Scenario: Owner still running
- **WHEN** the battery starts provisioning a worktree and its process still runs
- **THEN** both stores say it is in progress and not provisioned

#### Scenario: Owner gone
- **WHEN** the battery starts provisioning a worktree and its process no longer runs
- **THEN** both stores say it isn't provisioned nor in progress
