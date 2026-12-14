## ADDED Requirements

### Requirement: Read the Herdr app's worktrees folder
Taxilane SHALL take the Herdr app's worktrees folder from `worktrees.directory` in the app's `settings.json`, inside `HERDR_APP_HOME` or `~/.config/herdr-app` when it isn't set, expanding a leading `~`, and SHALL use `~/.herdr/worktrees` when the file is missing, can't be parsed or doesn't set it. Herdr TUI's `config.toml` SHALL NOT change the app's folder.

#### Scenario: Folder set in the app
- **WHEN** the app's `settings.json` has `"worktrees": {"directory": "~/Developer/worktrees"}`
- **THEN** the app's worktrees folder is `~/Developer/worktrees` under the user's home

#### Scenario: Settings without the folder
- **WHEN** the app's `settings.json` is missing, isn't valid JSON or has no `worktrees.directory`
- **THEN** the app's worktrees folder is `~/.herdr/worktrees`

### Requirement: Provision the worktrees the Herdr app creates
While Taxilane's desktop app runs and the Herdr app is installed, Taxilane SHALL check the app's worktrees folder at least once a minute. A new checkout of a repository with a Taxilane project that Taxilane hasn't provisioned before SHALL be provisioned as `taxilane provision` does, skipping what an unapproved repository declares, without running any `herdr-app` or `hc` command.

#### Scenario: New worktree in the app
- **WHEN** the user creates `feature/login` of a repository with a Taxilane project with the app's "New worktree" while Taxilane's desktop app runs
- **THEN** within a minute the checkout gets the files declared by `.taxilane.json`, `.worktreeinclude` and the project, its ports are reserved and its `envFile` is written

#### Scenario: Repository without a Taxilane project
- **WHEN** a checkout appears in the app's folder for a repository Taxilane has no project for
- **THEN** nothing is copied and the checkout isn't checked again

#### Scenario: Already provisioned by Taxilane
- **WHEN** a checkout appears in the app's folder that Herdr TUI's hook, `taxilane new` or `taxilane provision` already provisioned
- **THEN** it isn't provisioned again and its post-creation commands don't run twice

#### Scenario: Created while Taxilane was closed
- **WHEN** the app creates a checkout while Taxilane's desktop app isn't running
- **THEN** it is provisioned after Taxilane's desktop app next starts

#### Scenario: First start
- **WHEN** Taxilane's desktop app checks the app's folder for the first time on this machine
- **THEN** it records the checkouts already there without provisioning them

#### Scenario: Provisioning fails
- **WHEN** provisioning a checkout the app created fails
- **THEN** the failure is written to the diagnostics log, the worktree's Provisioning section shows what's missing as for any worktree, and it isn't retried automatically

#### Scenario: App not installed
- **WHEN** the Herdr app isn't installed
- **THEN** Taxilane doesn't check its worktrees folder

### Requirement: Delete the merged branch of worktrees the Herdr app removes
When a checkout Taxilane saw in the Herdr app's worktrees folder is gone, and Taxilane didn't remove it, Taxilane SHALL delete its branch only if its repository has a Taxilane project and the branch is merged into the project's main branch, keeping it otherwise, as `taxilane hook herdr` does for Herdr's `worktree.removed`.

#### Scenario: Merged branch
- **WHEN** the user removes a checkout on `feature/login` with the app's "Remove worktree" and `feature/login` is merged into the main branch
- **THEN** Taxilane deletes `feature/login`

#### Scenario: Unmerged branch
- **WHEN** the removed checkout's branch has commits that aren't merged into the main branch
- **THEN** the branch is kept and the diagnostics log says why

#### Scenario: Removed by Taxilane
- **WHEN** the user removes a worktree in the app's folder from Taxilane, from the desktop app or the command line, and chooses to keep its branch
- **THEN** the branch is kept

#### Scenario: Detached or without a project
- **WHEN** the removed checkout had no branch, or its repository has no Taxilane project
- **THEN** no branch is deleted

#### Scenario: Removed while Taxilane was closed
- **WHEN** the app removes a checkout while Taxilane's desktop app isn't running
- **THEN** its merged branch is deleted after Taxilane's desktop app next starts

## MODIFIED Requirements

### Requirement: Open groups and the multirepo agent
Opening a multirepo group in the Herdr app SHALL open each of its worktrees as `Open in Herdr app` does for one worktree, reporting each worktree's result, and opening the multirepo agent SHALL do the same in the multirepo folder. `taxilane open --herdr-app --json` for the multirepo agent SHALL report `opened`, true unless the agent was only focused, as `--herdr` does.

#### Scenario: Group of two
- **WHEN** the user opens a group with an API and an app worktree in the Herdr app
- **THEN** each worktree gets its own space with its agent, and a failure in one is reported without stopping the other

#### Scenario: Multirepo agent focused
- **WHEN** the user runs `taxilane open --herdr-app --json` in a multirepo folder whose agent already runs in the app
- **THEN** the output has `"opened": false` and `"herdr_app": "focused"`
