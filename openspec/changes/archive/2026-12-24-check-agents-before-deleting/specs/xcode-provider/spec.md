## ADDED Requirements

### Requirement: Delete build folders only after checking the agents
When listing the machine's processes runs out of time, applying the DerivedData quota and deleting the unused Swift build folders SHALL delete nothing and fail saying that running agents couldn't be checked, from the command line, with exit code 1, and from the desktop app. They SHALL NOT fail when there is nothing to delete. When the processes can't be listed for any other reason, they SHALL go on, and the command line SHALL say it on standard error.

#### Scenario: Unused Swift build folders
- **WHEN** the user runs `taxilane xcode clean --swift-build` with a `.build` folder in a worktree, and listing the processes runs out of time
- **THEN** the folder is kept, standard error says that running agents couldn't be checked, and the command exits with code 1

#### Scenario: Quota exceeded
- **WHEN** the user runs `taxilane xcode trim` with the folders over the quota, and listing the processes runs out of time
- **THEN** no folder is released and the command exits with code 1

#### Scenario: Under the quota
- **WHEN** the same happens with the folders under the quota
- **THEN** the usage is reported and the command exits with code 0

#### Scenario: Processes can't be listed
- **WHEN** `ps` isn't available and the user runs `taxilane xcode clean --swift-build`
- **THEN** the unused folders are deleted and standard error says that running agents couldn't be checked
