## ADDED Requirements

### Requirement: Remove from the command line only after checking the agents
Without `--force`, `taxilane remove` SHALL refuse a worktree where an agent is running, found by the process scan or reported by Herdr, the Herdr app or Orca. When listing the machine's processes runs out of time, it SHALL remove nothing, say on standard error that running agents couldn't be checked and that `--force` removes the worktree anyway, and exit with code 1. When they can't be listed for any other reason, it SHALL go on and say it on standard error.

#### Scenario: The scan runs out of time
- **WHEN** the user runs `taxilane remove TASK-123` and listing the processes runs out of time
- **THEN** the worktree is kept, standard error says that running agents couldn't be checked, and the command exits with code 1

#### Scenario: Forced
- **WHEN** the user runs `taxilane remove TASK-123 --force` in the same situation
- **THEN** the worktree is removed

#### Scenario: Only a runner reports the agent
- **WHEN** the processes can't be listed and Herdr reports an agent in the worktree
- **THEN** the worktree is kept and standard error names the agent

#### Scenario: Processes can't be listed
- **WHEN** `ps` isn't available and nothing reports an agent in the worktree
- **THEN** the worktree is removed and standard error says that running agents couldn't be checked
