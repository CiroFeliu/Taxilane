## ADDED Requirements

### Requirement: A failed process scan keeps the watch's last known agents
When a check of `taxilane status --watch` can't read the machine's processes, the watch SHALL keep the agents found by the last check that could, in the worktrees that still exist, and SHALL NOT print a line because of the failure, whether or not Herdr, the Herdr app or Orca report agents. What those report SHALL still be read and shown on every check, and SHALL be all that is shown when no earlier check could read the processes.

#### Scenario: Failed scan between two that work
- **WHEN** Claude runs in a worktree of `main-repo` outside any runner, and one check can't list the processes between two that can
- **THEN** no line is printed for that check nor for the next one

#### Scenario: Failed scan while a runner reports an agent
- **WHEN** Claude runs in a worktree of `main-repo` outside any runner, Herdr reports Codex in `other-repo`, and one check can't list the processes between two that can
- **THEN** no line is printed for that check nor for the next one

#### Scenario: A runner's agent changes during a failed scan
- **WHEN** a check can't list the processes and Herdr now reports Codex as blocked instead of working
- **THEN** a line is printed with Codex blocked, and the agents outside Herdr are still listed

#### Scenario: Claude in background during a failed scan
- **WHEN** Claude is shown as in background and a check can't list the processes
- **THEN** no line is printed for that check

#### Scenario: The agent ends while its folder can't be read
- **WHEN** Claude ends and the next check lists the processes but can't read the folders they run in
- **THEN** a line is printed without Claude

#### Scenario: The agent ends
- **WHEN** Claude ends and the next check lists the processes
- **THEN** a line is printed without Claude

#### Scenario: The first check fails
- **WHEN** the watch's first check can't list the processes and Herdr reports Codex in `other-repo`
- **THEN** the first lines show Codex, and the agents outside Herdr appear with the first check that lists the processes
