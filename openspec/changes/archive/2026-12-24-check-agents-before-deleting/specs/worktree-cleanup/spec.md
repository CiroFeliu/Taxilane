## ADDED Requirements

### Requirement: Clean up in the desktop app only after checking the agents
The desktop app's cleanup SHALL check the running agents right before removing. When listing the machine's processes runs out of time, it SHALL remove nothing and show that running agents couldn't be checked. When they can't be listed for any other reason, it SHALL keep every worktree where the last listing that worked found an agent, go on with the others and show that running agents couldn't be checked. Both SHALL apply also when Herdr, the Herdr app or Orca report agents.

#### Scenario: The scan runs out of time
- **WHEN** the user confirms the cleanup of a merged worktree and listing the processes runs out of time
- **THEN** nothing is removed and the app says that running agents couldn't be checked

#### Scenario: Several projects
- **WHEN** the user confirms the cleanup of a multirepo group and the scan of one of its repositories runs out of time
- **THEN** no worktree of the group is removed

#### Scenario: The scan fails while a runner reports an agent
- **WHEN** an agent outside the runners was working in a merged worktree, and the scan before the cleanup fails while Herdr reports an agent in another one
- **THEN** both worktrees are kept and the app says that running agents couldn't be checked

#### Scenario: An earlier check already failed
- **WHEN** the scan that worked found an agent in a merged worktree, and every later check fails
- **THEN** the cleanup confirmation lists that worktree as kept, and it isn't removed

#### Scenario: The scan works again
- **WHEN** a later scan works and finds no agent in that worktree
- **THEN** the worktree can be cleaned up

#### Scenario: No agent was known
- **WHEN** the processes can't be listed on the machine and no agent was ever found in a merged worktree
- **THEN** the worktree is removed and the app says that running agents couldn't be checked
