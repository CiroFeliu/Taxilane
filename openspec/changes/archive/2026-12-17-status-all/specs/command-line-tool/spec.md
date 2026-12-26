## ADDED Requirements

### Requirement: Read every registered project's status in one command
`taxilane status --all [--json]` SHALL read, in one process and from any directory, the status of every registered project, in the catalog's order, with the same information as `taxilane status` run inside each one. As text it SHALL print each project's name and repository, then its worktree lines.

#### Scenario: Two registered projects as text
- **WHEN** `~/projects/main-repo` and `~/projects/other-repo` are registered and the user runs `taxilane status --all` from `~/`
- **THEN** standard output has a `main-repo  ~/projects/main-repo` line followed by its worktree lines, a blank line, and the same for `other-repo`, and the command exits with code 0

#### Scenario: One process start for every project
- **WHEN** a client runs `taxilane status --all --json` once
- **THEN** it gets the status of every registered project without starting Taxilane again per repository

#### Scenario: No project registered
- **WHEN** the catalog is empty and the user runs `taxilane status --all`
- **THEN** it prints that no projects are registered and exits with code 0, and with `--json` it prints `{"projects":[]}`

#### Scenario: Combined with a path
- **WHEN** the user runs `taxilane status --all ~/projects/main-repo`
- **THEN** it prints that `--all` can't be used with a path and exits with code 2, with nothing on standard output

#### Scenario: Unreadable catalog
- **WHEN** the projects file isn't valid JSON and the user runs `taxilane status --all`
- **THEN** it fails as the other commands do with an unreadable catalog, naming the file

### Requirement: JSON of every project's status reuses the status document
`taxilane status --all --json` SHALL print one JSON object with a `projects` array, one element per registered project, each with `name` and `id` and the fields of `taxilane status --json` for that repository (`repository`, `mainBranch`, `worktrees`, with every worktree field it documents), plus `error`, `null` when the project was read. The field names are a contract under the same rule as `status --json`: later versions only add fields.

#### Scenario: Each element parses as a status document
- **WHEN** a client runs `taxilane status --all --json` with `main-repo` registered
- **THEN** the element for `main-repo` has `name: "main-repo"`, `error: null`, and `repository`, `mainBranch` and `worktrees` equal to what `taxilane status --json` prints inside `~/projects/main-repo`

### Requirement: A project that can't be read doesn't stop the others
When a registered project's repository folder no longer exists or isn't a Git repository, `taxilane status --all` SHALL still read every other project and exit with code 0. In text it SHALL print the project's line followed by `error: <reason>`; in JSON its element SHALL have `repository` set to the registered path, `mainBranch: null`, an empty `worktrees` array and `error` with the reason.

#### Scenario: A registered repository was deleted
- **WHEN** `~/projects/deleted-repo` and `~/projects/main-repo` are registered, the first folder no longer exists, and the user runs `taxilane status --all --json`
- **THEN** the element for `deleted-repo` has `error` naming the missing folder, `mainBranch: null` and `worktrees: []`, the element for `main-repo` has its worktrees and `error: null`, and the command exits with code 0

### Requirement: Watch the status and print a line when it changes
`taxilane status --watch --json` SHALL keep running and print one flushed JSON line per repository it reads (with `--all`, every registered project): first its current status, then a new line whenever its document differs from the last one printed for it. Each line SHALL be the `status --json` document, or with `--all` one element of `status --all --json`.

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

### Requirement: What the watch re-reads and how often
The watch SHALL check every `--interval <seconds>` (5 by default, a whole number of at least 1). On every check it SHALL re-read running agents and the machine-wide state, and SHALL re-read a repository's worktrees and their statuses only when that repository's watched Git metadata changed since the previous check, or when a minute has passed since it last re-read them, so uncommitted edits that don't touch Git's metadata still show.

#### Scenario: Unstaged edit
- **WHEN** a file is edited without staging it in a worktree of `main-repo`
- **THEN** a line with its new `uncommittedChanges` is printed within a minute and the interval

#### Scenario: Invalid interval
- **WHEN** the user runs `taxilane status --watch --json --interval 0`
- **THEN** it prints that the interval must be a whole number of seconds of at least 1 and exits with code 2

### Requirement: Watch usage and ending
`--watch` SHALL require `--json` and `--interval` SHALL require `--watch`, or the command fails with exit code 2. An interrupted watch SHALL end as any command does, and with exit code 0 when writing a line fails because its standard output was closed. With `--all`, a repository that can't be read SHALL get a line with `error` as in `status --all --json`; without `--all`, the watch SHALL end with the error on standard error and exit code 1.

#### Scenario: Watch without JSON
- **WHEN** the user runs `taxilane status --watch`
- **THEN** it prints that `--watch` needs `--json` and exits with code 2

#### Scenario: Client goes away
- **WHEN** the process reading the watch's output closes the pipe and a repository's status changes afterwards
- **THEN** the watch stops when it tries to print that line and exits with code 0

#### Scenario: Repository deleted while watching all
- **WHEN** the watch runs with `--all` and the folder of `other-repo` is deleted
- **THEN** it prints a line for `other-repo` with `error` naming the missing folder and `worktrees: []`, and keeps watching the others
