## MODIFIED Requirements

### Requirement: Install in a repository
`taxilane hooks install --project` SHALL write the hooks to the `.claude/settings.json` at the top level of the working tree the command runs in instead, with the same merging rules: a linked worktree's own file when run inside a linked worktree, the main checkout's when run inside the main checkout, also from a subfolder. `taxilane hooks uninstall --project` SHALL use the same file.

#### Scenario: Project scope
- **WHEN** the user runs `taxilane hooks install --project --yes` inside a repository
- **THEN** the repository's `.claude/settings.json` gets the hooks and the user settings are untouched

#### Scenario: Project scope from a linked worktree
- **WHEN** the user runs `taxilane hooks install --project --yes` inside a linked worktree of the repository
- **THEN** the worktree's `.claude/settings.json` gets the hooks and the main checkout's is untouched

#### Scenario: Uninstall from a linked worktree
- **WHEN** the user runs `taxilane hooks uninstall --project --yes` inside a linked worktree whose settings have Taxilane's hooks
- **THEN** the hooks are removed from the worktree's `.claude/settings.json` and the main checkout's is untouched

### Requirement: Check the hooks
`taxilane hooks status` SHALL say, for the user settings and for the settings of the working tree it runs in (the `.claude/settings.json` at its top level, a linked worktree's own file inside a linked worktree), whether Taxilane's hooks are installed, outdated or missing, listing the missing or outdated events. Outside a repository it SHALL report the user settings only. `--json` SHALL print the same as a JSON document.

#### Scenario: Missing event
- **WHEN** the user settings have every Taxilane hook but `Notification`
- **THEN** the status says the user settings are outdated and names `Notification`

#### Scenario: Status from a linked worktree
- **WHEN** the main checkout's settings have Taxilane's hooks, the linked worktree's have none, and the user runs `taxilane hooks status` inside the linked worktree
- **THEN** the project scope names the worktree's `.claude/settings.json` and says it is missing
