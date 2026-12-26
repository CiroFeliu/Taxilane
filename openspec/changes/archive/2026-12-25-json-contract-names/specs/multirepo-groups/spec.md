## MODIFIED Requirements

### Requirement: List the multirepos from the command line
`taxilane multirepo list [--json]` SHALL list, from any directory, every multirepo Taxilane knows on this machine, approved or not: its name, its folder, whether it's approved, and each repository with its alias, its path and the id of the registered project whose base repository is that path, or none. Known multirepos that can't be read, or whose declaration breaks a rule, SHALL be listed apart with the reason. Each multirepo SHALL be checked for at most 10 seconds. It SHALL change nothing.

#### Scenario: Group projects by multirepo
- **GIVEN** the approved multirepo `product` in `~/projects/product` declares `app` and `api`, and `app` is registered as a project
- **WHEN** a client runs `taxilane multirepo list --json` in any directory
- **THEN** the output is one JSON object whose `multirepos` holds `{ "name": "product", "path": "~/projects/product" expanded, "approved": true, "repos": [...] }`, where the `app` repository has `alias`, `path` and `projectId` set to the project's id, and `api` has `projectId` `null`

#### Scenario: Unapproved multirepo
- **WHEN** a known multirepo isn't approved on this machine
- **THEN** it's listed with `approved` false, and the text output marks it `not approved`

#### Scenario: Multirepo that can't be read
- **WHEN** a known multirepo's folder can't be reached, or its declaration is missing or invalid
- **THEN** it isn't in `multirepos` but in `unavailableMultirepos`, as `{ path, reason, detail }` with `reason` `folder-unreachable`, `declaration-missing` or `invalid-declaration` and `detail` the problem found in an invalid declaration (`null` otherwise), and the exit code is still 0

#### Scenario: Read that fails
- **WHEN** Git doesn't answer in time while a known multirepo is checked, or its declaration exists but can't be opened
- **THEN** it's in `unavailableMultirepos` with `reason` `read-failed` and `detail` the error, never `invalid-declaration`, the other multirepos are listed as usual, and the exit code is still 0

#### Scenario: No multirepos
- **WHEN** Taxilane knows no multirepo
- **THEN** `--json` prints `{"multirepos": [], "unavailableMultirepos": []}`, the text output says there are no multirepos, and the exit code is 0

#### Scenario: Text output
- **WHEN** the user runs `taxilane multirepo list`
- **THEN** each multirepo is one line with its name and folder, followed by one indented line per repository with its alias, path and `project=<name>` or `no-project`

#### Scenario: Unexpected arguments
- **WHEN** the user runs `taxilane multirepo list` with a positional argument or an option other than `--json`
- **THEN** the command prints its usage and exits with code 2
