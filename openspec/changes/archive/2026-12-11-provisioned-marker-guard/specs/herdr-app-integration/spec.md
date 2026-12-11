## MODIFIED Requirements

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

#### Scenario: Earlier provisioning failed partway
- **WHEN** a checkout appears in the app's folder whose provisioning by Herdr TUI's hook or `taxilane provision` failed partway before Taxilane checked the checkout
- **THEN** it is provisioned as a new checkout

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
