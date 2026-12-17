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
