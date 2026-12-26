## ADDED Requirements

### Requirement: Status says when running agents couldn't be checked
When the machine's processes can't be read, `taxilane status` SHALL say it once on standard error with the reason, as text and with `--json`, for a repository, with `--all` and in a multirepo folder. It SHALL still print the rest of the status and exit with code 0. When they were read, it SHALL say nothing. `--watch` SHALL never print the note.

#### Scenario: Status as text
- **WHEN** the processes can't be listed and the user runs `taxilane status`
- **THEN** the worktree lines are printed on standard output, the note on standard error, and the command exits with code 0

#### Scenario: Every project
- **WHEN** two projects are registered, the processes can't be listed and the user runs `taxilane status --all`
- **THEN** standard error has the note once

#### Scenario: Watching
- **WHEN** the processes can't be listed and a client runs `taxilane status --watch --json`
- **THEN** standard error is empty

### Requirement: Status documents carry why agents couldn't be checked
When the machine's processes can't be read, the document of `taxilane status --json`, also in a multirepo folder, and with `--all` the element of each project that was read, SHALL have `agentsProblem` with the reason. `agents` SHALL still be a list, with only what Herdr, the Herdr app and Orca report. When the processes were read, `agentsProblem` SHALL be absent.

#### Scenario: Listing the processes runs out of time
- **WHEN** Claude works in a worktree outside any runner, `ps` runs out of time and the user runs `taxilane status --json`
- **THEN** the document has `agentsProblem` with the reason and `agents: []` in that worktree

#### Scenario: Every project as JSON
- **WHEN** two projects are registered, the processes can't be listed and the user runs `taxilane status --all --json`
- **THEN** both elements have `agentsProblem`

#### Scenario: Multirepo folder
- **WHEN** the processes can't be listed and the user runs `taxilane status --json` in a multirepo folder
- **THEN** the document with the groups has `agentsProblem`

#### Scenario: No agent running
- **WHEN** the processes are listed and none is an agent
- **THEN** the document has no `agentsProblem`

## MODIFIED Requirements

### Requirement: Watch the status and print a line when it changes
`taxilane status --watch --json` SHALL keep running and print one flushed JSON line per repository it reads (with `--all`, every registered project): first its current status, then a new line whenever its document differs from the last one printed for it. Each line SHALL be the `status --json` document, or with `--all` one element of `status --all --json`, always without `agentsProblem`.

#### Scenario: First lines
- **WHEN** `main-repo` and `other-repo` are registered and a client runs `taxilane status --all --watch --json`
- **THEN** it prints one line for `main-repo` and one for `other-repo`, each equal to its element in `status --all --json`, and keeps running

#### Scenario: A commit in one repository
- **WHEN** the watch is running and a commit is made in a worktree of `main-repo`
- **THEN** by the next check it prints one new line for `main-repo` with the new status, and none for `other-repo`

#### Scenario: Nothing changed
- **WHEN** a check finds every repository's document equal to its last printed line
- **THEN** nothing is printed

#### Scenario: An agent starts
- **WHEN** the watch is running and an agent starts in a worktree of `main-repo` without any Git change
- **THEN** by the next check it prints a new line for `main-repo` listing the agent

#### Scenario: Watching one repository
- **WHEN** the user runs `taxilane status --watch --json` inside `~/projects/main-repo`
- **THEN** each line is the document `taxilane status --json` prints there

### Requirement: Watch a multirepo folder
In a multirepo folder, also when it is given as the path, `taxilane status --watch --json` SHALL print one line for the whole multirepo: the document `status --json` prints there, always without `agentsProblem`, for the repositories declared when the watch started. It SHALL read every repository again when the watched Git metadata of any of them changed. A repository that can't be read SHALL show under `failures` without ending the watch.

#### Scenario: Watching a multirepo folder
- **WHEN** the user runs `taxilane status --watch --json` in an approved multirepo folder, whether or not the folder is a Git repository, or from another directory with that folder as the path
- **THEN** each line is the document `taxilane status --json` prints there, with its `groups`, `ungrouped` and `failures`

#### Scenario: A change in one repository of a multirepo
- **WHEN** the watch runs in a multirepo folder and a commit is made in a worktree of one of its repositories
- **THEN** by the next check it prints one new line with every group
