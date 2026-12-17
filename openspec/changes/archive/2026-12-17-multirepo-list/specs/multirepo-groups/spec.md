## ADDED Requirements

### Requirement: List the multirepos from the command line
`taxilane multirepo list [--json]` SHALL list, from any directory, every multirepo Taxilane knows on this machine, approved or not: its name, its folder, whether it's approved, and each repository with its alias, its path and the id of the registered project whose base repository is that path, or none. Known multirepos that can't be read SHALL be listed apart with the reason. It SHALL change nothing.

#### Scenario: Group projects by multirepo
- **GIVEN** the approved multirepo `product` in `~/projects/product` declares `app` and `api`, and `app` is registered as a project
- **WHEN** a client runs `taxilane multirepo list --json` in any directory
- **THEN** the output is one JSON object whose `multirepos` holds `{ "name": "product", "path": "~/projects/product" expanded, "approved": true, "repos": [...] }`, where the `app` repository has `alias`, `path` and `project` set to the project's id, and `api` has `project` `null`

#### Scenario: Unapproved multirepo
- **WHEN** a known multirepo isn't approved on this machine
- **THEN** it's listed with `approved` false, and the text output marks it `not approved`

#### Scenario: Multirepo that can't be read
- **WHEN** a known multirepo's folder can't be reached, or its declaration is missing or invalid
- **THEN** it isn't in `multirepos` but in `unavailable`, as `{ path, reason, detail }` with `reason` `folder-unreachable`, `declaration-missing` or `invalid-declaration` and `detail` the parser's message for an invalid declaration (`null` otherwise), and the exit code is still 0

#### Scenario: No multirepos
- **WHEN** Taxilane knows no multirepo
- **THEN** `--json` prints `{"multirepos": [], "unavailable": []}`, the text output says there are no multirepos, and the exit code is 0

#### Scenario: Text output
- **WHEN** the user runs `taxilane multirepo list`
- **THEN** each multirepo is one line with its name and folder, followed by one indented line per repository with its alias, path and `project=<name>` or `no-project`

#### Scenario: Unexpected arguments
- **WHEN** the user runs `taxilane multirepo list` with a positional argument or an option other than `--json`
- **THEN** the command prints its usage and exits with code 2

## MODIFIED Requirements

### Requirement: Show a multirepo from the command line
`taxilane multirepo show [--json]` SHALL print the multirepo's name and folder, whether it's approved, its proposed worktrees folder, each repository with its alias, path, project, worktrees folder and base branch, the default repositories, the shared variables of each repository with their templates and the multirepo agent, and say when the declaration holds an `agent` that is ignored. It SHALL also show an unapproved multirepo found in the current folder or a parent.

#### Scenario: Show
- **WHEN** the user runs `taxilane multirepo show --json` in the multirepo folder
- **THEN** the output is one JSON object with `name`, `path`, `approved`, `worktreesRoot`, `repos` (each with `alias`, `path`, `project`, `worktreesFolder` and `base`), `defaultRepos`, `env` (each alias with its variables and templates, empty when there are none) and `agent`

#### Scenario: Ignored declared agent
- **WHEN** the declaration still holds an `agent`
- **THEN** the output says it's ignored and that `taxilane multirepo agent` sets the agent on this machine, and with `--json` includes `ignoredDeclaredAgent: true`

#### Scenario: Unapproved multirepo
- **WHEN** the user runs `taxilane multirepo show` under a declaration that isn't approved
- **THEN** it's shown with `approved` false and a line naming `taxilane multirepo trust`

#### Scenario: Not a multirepo
- **WHEN** the user runs any `taxilane multirepo` subcommand other than `init`, `trust` and `list` where no multirepo applies and no declaration is found in the current folder or a parent
- **THEN** the command says no multirepo was found and exits with code 1

#### Scenario: Shared variables
- **WHEN** the declaration's `env` gives `app` the variable `API_URL`
- **THEN** the text output lists `API_URL` with its template under `app`

