## ADDED Requirements

### Requirement: Names and paths with their invisible characters escaped
Every text a command or a hook prints with a multirepo's name, its folder or one of its paths SHALL show each invisible character as its `\u` escape. An error SHALL escape the name or the path it carries and keep the line breaks of the rest of its message. The JSON output SHALL keep the exact values.

#### Scenario: Show a multirepo
- **WHEN** a multirepo without a declared name is in a folder with a U+202E in its name and the user runs `taxilane multirepo show`
- **THEN** the name and the folder are printed with `\u202e`, and `--json` gives them unchanged

#### Scenario: Error that names the multirepo
- **WHEN** a command fails because that multirepo isn't found, isn't approved or isn't valid
- **THEN** the error prints its path with `\u202e`

#### Scenario: Shared variable that can't be resolved
- **WHEN** the shared variables of that multirepo aren't valid and a command needs them
- **THEN** the message prints the path of the declaration with `\u202e`

#### Scenario: Context for an agent
- **WHEN** a session starts in that multirepo's folder
- **THEN** the context names the multirepo and its folder with `\u202e`

#### Scenario: Installation check
- **WHEN** the user runs `taxilane doctor` and that multirepo has a problem
- **THEN** its check and its fix print the name and the folder with `\u202e`

#### Scenario: Worktrees and branch of a group
- **WHEN** the worktrees of a group are inside that multirepo's folder and the user runs `taxilane new`, `status` or `clean`
- **THEN** their paths are printed with `\u202e`

#### Scenario: Line break in the folder's name
- **WHEN** the multirepo's folder has a line break in its name and an error names it
- **THEN** the line break is printed as `\u000a`

#### Scenario: Command for a folder shown escaped
- **WHEN** `taxilane doctor` suggests to trust or forget that multirepo
- **THEN** the command has `<folder>` as its argument, and the text says that `taxilane multirepo list --json` shows the exact folder

#### Scenario: Git error with several lines
- **WHEN** a multirepo command fails with a Git error of several lines
- **THEN** its line breaks are printed as they are

### Requirement: Never write a path that would be rejected
A command that writes a multirepo's declaration SHALL fail, without writing it, when a path it would write has a control or invisible character.

#### Scenario: New multirepo in a folder with an invisible character
- **WHEN** the user runs `taxilane multirepo init` in a folder named `shop` followed by U+3164
- **THEN** the command fails saying to choose the worktrees folder with `--worktrees-root`, and no declaration is written

#### Scenario: Repository with an invisible character in its path
- **WHEN** the user runs `taxilane multirepo add-repo shop <path>` with a path whose last name has a U+3164
- **THEN** the command fails naming the alias, and neither the declaration nor the projects change

## MODIFIED Requirements

### Requirement: Reject an invalid multirepo declaration
Taxilane SHALL reject a `.taxilane-multirepo.json` whose JSON is invalid, whose alias is invalid, whose repository path doesn't exist or isn't a Git repository, whose `worktreesRoot` is missing, whose `defaultRepos` names an unknown alias, whose repository path or `worktreesRoot` contains control or invisible characters, or whose folder is inside a Git repository without being its top level, naming the problem and the file and exiting with code 1.

#### Scenario: Unknown default alias
- **WHEN** `defaultRepos` contains `web`, which isn't a key of `repos`
- **THEN** every command that reads the declaration prints that `web` isn't a declared repository of the file and exits with code 1

#### Scenario: Repository missing
- **WHEN** `repos.api` points to a folder that doesn't exist or isn't a Git repository
- **THEN** the command names the alias, the path and the file, and exits with code 1

#### Scenario: Control characters in a path
- **WHEN** `repos.api` is `"product-api\u001b[2K\r"`
- **THEN** the command says the path of `api` contains control or invisible characters, without printing them raw, and exits with code 1

#### Scenario: Blank letter in a path
- **WHEN** `repos.api` is `product-api` followed by U+3164
- **THEN** the command says the path of `api` contains control or invisible characters and exits with code 1

### Requirement: Multirepo aliases and names
In a multirepo declaration, aliases SHALL use only lowercase letters, digits and hyphens, and a `name` SHALL have at most 80 characters and no control or invisible characters.

#### Scenario: Alias with capital letters
- **WHEN** a declaration has the alias `App`
- **THEN** the declaration is invalid and the problem names the alias

#### Scenario: Name too long
- **WHEN** a declaration's `name` has 81 characters, or a control or invisible character such as U+3164
- **THEN** the declaration is invalid and the problem names the `name`
