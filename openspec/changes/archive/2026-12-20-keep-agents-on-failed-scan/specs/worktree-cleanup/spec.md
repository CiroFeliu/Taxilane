## ADDED Requirements

### Requirement: Clean up from the command line only after checking the agents
When listing the machine's processes runs out of time, `taxilane clean` SHALL select and remove nothing, say on standard error that running agents couldn't be checked and exit with code 1, with or without `--yes`. When they can't be listed for any other reason, it SHALL go on and say it on standard error. Both SHALL apply in a repository and in a multirepo folder, also when Herdr, the Herdr app or Orca report agents.

#### Scenario: The scan runs out of time
- **WHEN** the user runs `taxilane clean --yes` with a merged worktree, and listing the processes runs out of time
- **THEN** nothing is removed, standard error says that running agents couldn't be checked, and the command exits with code 1

#### Scenario: The scan runs out of time while a runner reports an agent
- **WHEN** the same happens while Herdr reports an agent in another worktree
- **THEN** nothing is removed and the command exits with code 1

#### Scenario: Multirepo folder
- **WHEN** the user runs `taxilane clean --yes` in a multirepo folder with a merged group, and listing the processes runs out of time
- **THEN** no worktree is removed and the command exits with code 1

#### Scenario: Processes can't be listed while a runner reports an agent
- **WHEN** `ps` isn't available, Herdr reports an agent in one merged worktree and the user runs `taxilane clean`
- **THEN** that worktree is kept, the other merged ones are listed, and standard error says that agents outside the runners couldn't be checked
