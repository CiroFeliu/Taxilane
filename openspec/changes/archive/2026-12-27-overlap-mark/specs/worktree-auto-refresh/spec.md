# worktree-auto-refresh Specification Delta

## ADDED Requirements

### Requirement: Read overlaps only after a change
The system SHALL read a project's overlaps on the first check after its worktree list first loads, and after that only when its statuses or its list were read again since the last time. Overlaps SHALL be read only for the projects of the shown view that aren't busy, and never while the window is minimized, in the tray or the app is hidden.

#### Scenario: Nothing changes
- **WHEN** a shown project's overlaps were read and nothing in it is read again for ten minutes
- **THEN** no Git command runs to compare its worktrees in that time

#### Scenario: Commit in a worktree
- **WHEN** a commit in `feature/TASK-1` changes a file `feature/TASK-2` also changes, and the interval has passed
- **THEN** both rows show the mark without the user reloading

#### Scenario: Edit without staging
- **WHEN** a file is edited without staging it and the window regains focus
- **THEN** the overlaps are read again along with the statuses, once the interval allows it

#### Scenario: Reading doesn't trigger itself
- **WHEN** a project's overlaps are read and nothing else touches the repository
- **THEN** the next checks find its Git metadata unchanged and don't read them again

### Requirement: Limited cost of reading overlaps
The system SHALL read the overlaps of one project at a time, and SHALL wait after a read, before the next one of the same project, the summaries interval of the refresh cadence or ten times what the last read took up to ten minutes, whichever is longer. "Reload" SHALL make them due at the next check. Reading SHALL NOT block the interface nor delay the agent, status and device checks, and the last marks SHALL stay on screen meanwhile.

#### Scenario: Agents committing continuously
- **WHEN** the profile is Balanced and the worktrees of a shown project get a commit every 5 seconds for two minutes
- **THEN** its overlaps are read at most once every 30 seconds, and the last commit's are read after the commits stop

#### Scenario: Large repository
- **WHEN** a read takes 12 seconds
- **THEN** the next one of that project starts at least 120 seconds after it ends

#### Scenario: Several projects
- **WHEN** "All worktrees" shows three projects whose overlaps are due
- **THEN** they are read one after another, and agents keep being detected at every check

#### Scenario: Reload
- **WHEN** the user presses "Reload" 5 seconds after a read
- **THEN** the overlaps are read again at the next check

#### Scenario: The machine sleeps during a read
- **WHEN** the laptop sleeps for eight hours in the middle of a read
- **THEN** the next read of that project waits ten minutes at most

### Requirement: A read of overlaps gives way
Removing or cleaning up worktrees of a project SHALL first end the read of its overlaps in progress, which SHALL be due again afterwards. Quitting the app SHALL end the read in progress and leave none of its temporary files.

#### Scenario: Removing during a read
- **WHEN** the user removes a worktree while its project's overlaps are being read
- **THEN** the read ends before the folder is removed

#### Scenario: Quitting during a read
- **WHEN** the user quits the app while overlaps are being read
- **THEN** no `taxilane-overlap` folder is left in the temporary directory
