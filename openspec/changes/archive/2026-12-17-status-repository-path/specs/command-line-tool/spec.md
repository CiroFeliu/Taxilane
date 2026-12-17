## ADDED Requirements

### Requirement: Show the status of a repository given by path
`taxilane status [--json] <path>` SHALL print exactly what `taxilane status [--json]` prints when run in `<path>`, from any working directory. A relative `<path>` SHALL be resolved against the current directory. A `<path>` that doesn't exist, isn't a folder or isn't inside a Git repository SHALL fail with a message naming it on standard error, nothing on standard output and exit code 1.

#### Scenario: Path from another directory
- **WHEN** the user runs `taxilane status --json ~/projects/main-repo` from their home folder
- **THEN** standard output is the same JSON object `taxilane status --json` prints inside `~/projects/main-repo`, and the command exits with code 0

#### Scenario: Text output for a path
- **WHEN** the user runs `taxilane status ~/projects/main-repo` from another directory
- **THEN** it prints one line per worktree of `~/projects/main-repo`, the same lines as running `taxilane status` inside it

#### Scenario: Path inside a linked worktree
- **WHEN** the user runs `taxilane status --json` with the path of a linked worktree of `~/projects/main-repo`, or of a subfolder of it
- **THEN** it prints the status of `~/projects/main-repo`, with `repository` naming its main checkout

#### Scenario: Relative path
- **WHEN** the user runs `taxilane status ../main-repo` from `~/projects/other-repo`
- **THEN** it prints the status of `~/projects/main-repo`

#### Scenario: Multirepo folder as path
- **WHEN** the user runs `taxilane status --json ~/projects/product` from another directory and `~/projects/product` is an approved multirepo folder
- **THEN** it prints the multirepo's groups, the same as running `taxilane status --json` inside `~/projects/product`

#### Scenario: Folder that isn't a repository
- **WHEN** the user runs `taxilane status --json /tmp/notes` and `/tmp/notes` is a folder outside any Git repository
- **THEN** nothing is printed on standard output, standard error says no Git repository was found at `/tmp/notes`, and the command exits with code 1

#### Scenario: Path that doesn't exist
- **WHEN** the user runs `taxilane status ~/projects/missing` and that path doesn't exist or is a file
- **THEN** nothing is printed on standard output, standard error says there is no folder at that path, and the command exits with code 1

#### Scenario: More than one path
- **WHEN** the user runs `taxilane status ~/projects/a ~/projects/b`
- **THEN** it prints that `status` takes at most one path and exits with code 2
