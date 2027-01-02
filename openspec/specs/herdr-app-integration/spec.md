# herdr-app-integration Specification

## Purpose

Lets Taxilane use the Herdr desktop app (herdr-app on herdr-core) as a runner: opening worktrees and agents in its spaces, reading its agents' states and closing its spaces when worktrees are removed.

## Requirements

### Requirement: Detect the Herdr app
Taxilane SHALL treat the Herdr app as installed when both the `herdr-app` and `hc` commands are found, on `PATH` or in `~/.local/bin` (`herdr-app.exe` and `hc.exe` on Windows). Herdr TUI's `herdr` command SHALL NOT count as the Herdr app, nor the Herdr app as Herdr TUI.

#### Scenario: Only the app installed
- **WHEN** `herdr-app` and `hc` are in `~/.local/bin` and `herdr` isn't installed
- **THEN** Herdr app is an installed runner and Herdr isn't

#### Scenario: Core without the app
- **WHEN** `hc` is installed but `herdr-app` isn't
- **THEN** Herdr app isn't an installed runner

### Requirement: Offer "Open in Herdr app"
When the Herdr app is installed, the worktree's detail, its row's context menu, the command palette, the tray and the menu bar SHALL offer an "Open in Herdr app" action, as the primary action when Herdr app is the runner in use and in "Open with…" otherwise.

#### Scenario: Herdr app is the runner in use
- **WHEN** the runner in use is Herdr app and the user selects a worktree
- **THEN** the detail's primary action reads "Open in Herdr app" and ⌘O opens the worktree in the Herdr app

#### Scenario: App not installed
- **WHEN** the Herdr app isn't installed
- **THEN** no "Open in Herdr app" action is shown anywhere

### Requirement: Start the app before opening
When the Herdr app is installed but its window isn't running, opening a worktree in it SHALL start the app and wait up to 30 seconds for it to accept commands before opening the worktree. When it doesn't in time, the open SHALL fail with a message and change nothing. With `--no-focus` it SHALL NOT start the app, as its window would take the focus: the open SHALL fail with exit code 1 and an error that says the app is closed and to open it or leave `--no-focus` out, changing nothing.

#### Scenario: Window closed
- **WHEN** the app's window isn't running and the user opens a worktree in the Herdr app
- **THEN** Taxilane starts the app, waits until it accepts commands and then opens the worktree

#### Scenario: App doesn't start
- **WHEN** the app doesn't accept commands within 30 seconds
- **THEN** the open fails naming the Herdr app, and no worktree, space or terminal is changed

#### Scenario: Window closed without the focus
- **WHEN** the app's window isn't running and the user runs `taxilane open TASK-123 --herdr-app --no-focus`
- **THEN** the app isn't started, standard error says it's closed and what to do, and the command exits with code 1

### Requirement: Focus a live agent
When herdr-core has a live terminal shown in the Herdr app, in the worktree's folder, that reports an agent status, opening the worktree in the Herdr app SHALL focus that agent and SHALL NOT type anything into any terminal nor open a space or tab.

#### Scenario: Agent already running
- **WHEN** the worktree has an agent reporting `idle` in a Herdr app space and the user opens it in the Herdr app
- **THEN** the app focuses that agent and the outcome is "focused"

### Requirement: Open the worktree as a space with its agent
When no live agent runs in the worktree, opening it in the Herdr app SHALL create a focused space in the worktree's folder, named after the worktree, whose first tab runs the agent launch command with every variable `taxilane env` prints for the worktree.

#### Scenario: First open
- **WHEN** the worktree has no Herdr app terminal and the user opens it in the Herdr app
- **THEN** a new focused space opens in the worktree's folder running the agent with the worktree's environment, and the outcome is "opened"

#### Scenario: Space open without an agent
- **WHEN** the worktree already has a Herdr app space but no live agent in it
- **THEN** Taxilane adds a focused tab to that space running the agent, does not create another space, and the outcome is "started agent"

### Requirement: Wait for the agent to start
After starting the agent command in the Herdr app, Taxilane SHALL wait up to 10 seconds for herdr-core to report an agent status in that terminal, or for Claude Code's session registry to show a live session in the worktree's folder. When the time runs out, the open SHALL fail with an error naming the terminal and the agent command.

#### Scenario: Agent never reports
- **WHEN** the agent started in the new terminal reports no status within 10 seconds and no live Claude session appears
- **THEN** the open fails naming the terminal's address and the agent command, and the terminal is left open for the user to read

### Requirement: Open from the command line
`taxilane open <target> --herdr-app`, or `taxilane open <target>` without a runner flag when Herdr app is the runner in use, SHALL open the worktree in the Herdr app exactly as the desktop app's "Open in Herdr app" does, print one line saying what happened, and with `--json` report `path`, `branch`, `herdr_app` (`opened`, `started-agent`, `focused` or `already-open`), `terminal`, `agent` and `session_name`. `--herdr`, `--orca` and `--herdr-app` SHALL be mutually exclusive.

#### Scenario: JSON output
- **WHEN** the user runs `taxilane open TASK-123 --herdr-app --json` on a worktree without a Herdr app space
- **THEN** the output reports `"herdr_app": "opened"` with the new terminal's address in `terminal`

#### Scenario: Two runner flags
- **WHEN** the user runs `taxilane open TASK-123 --herdr --herdr-app`
- **THEN** the command fails with a usage error (exit code 2) and opens nothing

### Requirement: Report failures on the command line
`taxilane open --herdr-app`, and `taxilane open` when Herdr app is the runner in use, SHALL report on standard error, with exit code 1, that the Herdr app isn't installed, that it didn't start, that its command failed, or that the agent didn't start.

#### Scenario: Not installed
- **WHEN** the user runs `taxilane open TASK-123 --herdr-app` and the Herdr app isn't installed
- **THEN** standard error says the Herdr app isn't installed and the exit code is 1

### Requirement: Open another session
`taxilane open <target> --herdr-app --new` SHALL start another agent session in a new focused tab of the worktree's Herdr app space, creating the space when there's none, even when a live agent already runs there. It SHALL name the session distinctly from live Claude sessions, appending `-2`, `-3`… as with Herdr, and report the terminal and session name.

#### Scenario: Second session
- **WHEN** the worktree's space has a live agent and the user runs `taxilane open TASK-123 --herdr-app --new`
- **THEN** a new focused tab in that space runs the agent with session name `TASK-123-2`, and the output names its terminal

### Requirement: Open groups and the multirepo agent
Opening a multirepo group in the Herdr app SHALL open each of its worktrees as `Open in Herdr app` does for one worktree, reporting each worktree's result, and opening the multirepo agent SHALL do the same in the multirepo folder. `taxilane open --herdr-app --json` for the multirepo agent SHALL report `opened`, true unless the agent was only focused, as `--herdr` does.

#### Scenario: Group of two
- **WHEN** the user opens a group with an API and an app worktree in the Herdr app
- **THEN** each worktree gets its own space with its agent, and a failure in one is reported without stopping the other

#### Scenario: Multirepo agent focused
- **WHEN** the user runs `taxilane open --herdr-app --json` in a multirepo folder whose agent already runs in the app
- **THEN** the output has `"opened": false` and `"herdr_app": "focused"`

### Requirement: Tell the outcome in the desktop app
After "Open in Herdr app", the desktop app SHALL say, in English and Spanish, whether the worktree was opened with its agent, its agent was started in its open space, or its live agent was focused, and SHALL show an agent that didn't start as an error naming the terminal.

#### Scenario: Focused
- **WHEN** "Open in Herdr app" focuses a live agent
- **THEN** the app says the agent was focused in the Herdr app

### Requirement: Read agent states from herdr-core
Taxilane SHALL read the Herdr app's agents from herdr-core at most once per check for all projects, matching terminals to worktrees by folder and mapping `working`, `blocked`, `done`, `idle` and `error` to the worktree's agent state. It SHALL NOT start herdr-core or the app to read them, and after a failed read SHALL wait at least 30 seconds before trying again.

#### Scenario: Agent needs you
- **WHEN** a Herdr app agent in a worktree reports `blocked`
- **THEN** the worktree shows "Waiting for you" with Herdr app as its runner

#### Scenario: Core not running
- **WHEN** herdr-core isn't running
- **THEN** no herdr-core command that would start it runs, and the worktrees show no Herdr app agents

#### Scenario: Read fails
- **WHEN** reading the agents fails
- **THEN** the rest of the worktree list is shown without delay and no read is tried again for 30 seconds

### Requirement: Close the space when a worktree is removed
Every Taxilane removal path (the desktop app's remove action and "Clean up", `taxilane remove`, `taxilane clean --yes` and `taxilane hook worktree-remove`) SHALL close the Herdr app spaces of each worktree it actually removes, looking them up before removing, and end the herdr-core terminals in it when the window isn't running.

#### Scenario: Space open
- **WHEN** the user removes a worktree that has a Herdr app space
- **THEN** after the removal succeeds, the space and the agents in it are closed

### Requirement: Removal without the app stays the same
A removal SHALL behave as before, with no Herdr app message, when the Herdr app isn't installed, herdr-core isn't running or has no terminal in the worktree. Taxilane SHALL NOT start the app or herdr-core to remove a worktree. When closing fails, the removal SHALL still succeed and a warning SHALL name the worktree and the error.

#### Scenario: Closing fails
- **WHEN** closing the worktree's space fails
- **THEN** the worktree is removed and a warning names the worktree and the Herdr app's error

### Requirement: Warn before removing
Before the user confirms a removal, Taxilane SHALL say which of the worktrees to remove have Herdr app terminals and that those, with their agents, will be closed. The lookup SHALL NOT delay or block the confirmation.

#### Scenario: Cleanup dialog
- **WHEN** the user opens "Clean up" with a merged worktree that has a Herdr app agent
- **THEN** the dialog says that worktree's Herdr app space and agent will be closed

### Requirement: Focus the agent asked for
When the desktop app asks to focus a specific Herdr app terminal of a worktree, because the user clicked its agent or the worktree's detected agents point at it, and that terminal is still live in the worktree's folder, opening the worktree in the Herdr app SHALL focus that terminal. Otherwise it SHALL behave as when no terminal is asked for.

#### Scenario: Several agents, one asked for
- **WHEN** Claude and Codex are live in two terminals of the worktree's folder and the desktop app asks to focus Codex's terminal
- **THEN** the app focuses Codex's terminal, not Claude's, and the outcome is "focused"

#### Scenario: Asked-for terminal is gone
- **WHEN** the terminal the desktop app asks for is no longer live in the worktree's folder but another agent is
- **THEN** the app focuses the other live agent and the outcome is "focused"

#### Scenario: Asked-for terminal is gone and no agent is live
- **WHEN** the terminal the desktop app asks for is gone and no agent is live in the worktree's folder
- **THEN** Taxilane opens the worktree with its agent as when nothing was asked for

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

### Requirement: Delete the merged branch of worktrees the Herdr app removes
When the setting "Delete merged branches of worktrees removed in the Herdr app" is on, and a checkout Taxilane saw in the Herdr app's worktrees folder is gone, and Taxilane didn't remove it, Taxilane SHALL delete its branch only if its repository has a Taxilane project and the branch is merged into the project's main branch, keeping it otherwise, as `taxilane hook herdr` does for Herdr's `worktree.removed`. The setting SHALL be off by default.

#### Scenario: Where the setting lives
- **WHEN** the Herdr app is installed and the user opens the desktop app's Settings
- **THEN** the setting is under Tools, unchecked until the user checks it, and saved in `~/.taxilane/settings.json`

#### Scenario: Setting off
- **WHEN** the setting is off and the user removes a checkout with the app's "Remove worktree"
- **THEN** no branch is deleted and Taxilane stops tracking the checkout

#### Scenario: Merged branch
- **WHEN** the setting is on, the user removes a checkout on `feature/login` with the app's "Remove worktree" and `feature/login` is merged into the main branch
- **THEN** Taxilane deletes `feature/login`

#### Scenario: Unmerged branch
- **WHEN** the setting is on and the removed checkout's branch has commits that aren't merged into the main branch
- **THEN** the branch is kept and the diagnostics log says why

#### Scenario: Removed by Taxilane
- **WHEN** the user removes a worktree in the app's folder from Taxilane, from the desktop app or the command line, and chooses to keep its branch
- **THEN** the branch is kept

#### Scenario: Detached or without a project
- **WHEN** the removed checkout had no branch, or its repository has no Taxilane project
- **THEN** no branch is deleted

#### Scenario: Removed while Taxilane was closed
- **WHEN** the setting is on and the app removes a checkout while Taxilane's desktop app isn't running
- **THEN** its merged branch is deleted after Taxilane's desktop app next starts

### Requirement: Never mistake a removal by Taxilane for one by the Herdr app
Taxilane SHALL recognise its own removal of a checkout in the Herdr app's worktrees folder until a check of the folder sees the checkout gone, whatever time passed, and by its real path, including a checkout it hasn't finished provisioning. When the removal can't be recorded, it SHALL go ahead, and Taxilane SHALL say so in the desktop app's diagnostics log or, from the command line, on standard error. A checkout inside a repository folder Taxilane can't list SHALL NOT count as removed.

#### Scenario: Removed by Taxilane long before the next check
- **WHEN** the user removes a worktree in the app's folder from the command line, keeping its branch, and opens Taxilane's desktop app days later
- **THEN** the branch is kept

#### Scenario: Folder reached through a symlink
- **WHEN** the app's worktrees folder is a symlink and the user removes one of its worktrees from Taxilane through the symlinked path, keeping its branch
- **THEN** the branch is kept

#### Scenario: Unreadable repository folder
- **WHEN** a repository folder inside the app's worktrees folder can't be listed
- **THEN** none of its checkouts counts as removed and they're checked again once the folder can be read

#### Scenario: Removed while it is being provisioned
- **WHEN** the user removes from Taxilane, keeping its branch, a checkout the current check is still provisioning, and the setting to delete merged branches is on
- **THEN** the branch is kept

#### Scenario: Removal that can't be recorded
- **WHEN** the user removes a worktree in the app's folder and the record of Taxilane's removals can't be written
- **THEN** the worktree is removed and the failure is reported with its reason

#### Scenario: Removal outside the app's folder
- **WHEN** the record can't be written while removing a worktree outside the app's folder, or without the Herdr app installed
- **THEN** the worktree is removed and nothing is reported

### Requirement: Complete the provisionings that were interrupted
A check of the Herdr app's worktrees folder SHALL provision a new checkout whose provisioning was interrupted. It SHALL leave for a later check one that another running Taxilane process is still provisioning.

#### Scenario: Provisioning interrupted
- **WHEN** Taxilane is quit or killed while it provisions a checkout the app created, for example during `npm install`
- **THEN** the checkout is provisioned after Taxilane's desktop app next starts

#### Scenario: Another Taxilane process is provisioning it
- **WHEN** a check finds a new checkout that `taxilane provision` is still provisioning
- **THEN** the check leaves it alone, and a later one completes it only if that process ended without finishing

### Requirement: Open in the Herdr app without taking the focus
`taxilane open <target> --no-focus`, when it opens in the Herdr app, SHALL open the worktree and start its agent as without the option, but the app SHALL keep the space, tab and keyboard focus it had. This SHALL hold for a worktree without a space, one with a space and no live agent, and with `--new`. When the app shows no space, the new one MAY be shown. Without `--no-focus` the command SHALL take the focus as before.

#### Scenario: Worktree without a space
- **WHEN** the app shows another space and an agent runs `taxilane open TASK-123 --herdr-app --no-focus`
- **THEN** a space for TASK-123 opens running the agent with the worktree's environment, the output says `opened` with its terminal, and the app still shows the other space

#### Scenario: Another session
- **WHEN** the worktree's space has a live agent and the user runs `taxilane open TASK-123 --herdr-app --new --no-focus`
- **THEN** the agent starts in a new tab of that space, and neither the space shown nor that space's selected tab changes

#### Scenario: Without the option
- **WHEN** the user runs `taxilane open TASK-123 --herdr-app`
- **THEN** the app shows the worktree's agent, as before

### Requirement: Report a live agent in the Herdr app left without the focus
When the worktree has a live agent in the Herdr app, `taxilane open --herdr-app --no-focus` without `--new` SHALL focus nothing, type nothing and create nothing. It SHALL report the terminal, the agent and the session name it would have focused, with the outcome `already-open` in `--json` and a line that says the agent is already running, and SHALL exit with code 0.

#### Scenario: Live agent
- **WHEN** terminal `t7` of the worktree runs a live agent and the user runs `taxilane open TASK-123 --herdr-app --no-focus --json`
- **THEN** the output has `"herdr_app": "already-open"` and `"terminal": "t7"`, and the app shows what it showed

### Requirement: Errors of the Herdr app integration hide the environment's values
When opening a worktree in the Herdr app fails because the app's command fails or the agent doesn't start in time, Taxilane SHALL report the agent's command line with `<hidden>` in place of every variable's value, in its POSIX and PowerShell forms, and SHALL remove the values from its explanation, with the whole path or name that holds one. The values SHALL NOT reach the error's message, its technical details, the diagnostics log, the diagnostic report or the command line's output.

#### Scenario: The command times out
- **WHEN** the command that opens a space with `API_TOKEN=made-up-token-value-1234` doesn't answer in time
- **THEN** the error says the command didn't finish in time, shows `env 'API_TOKEN=<hidden>' claude` inside `--argv` and doesn't contain `made-up-token-value-1234`

#### Scenario: The app repeats the command in its answer
- **WHEN** the Herdr app answers the command that opens a tab with an error that quotes its `--argv`, with `DATABASE_URL=postgres://app:made-up-password@db.example.test:5432/app` escaped as JSON
- **THEN** the error's explanation shows `<hidden>` in place of the value and neither the error nor the diagnostic report contains any part of it

#### Scenario: Unexpected answer
- **WHEN** the Herdr app answers the command that opens a space without the new terminal
- **THEN** the error's command shows the variables' names with `<hidden>` instead of their values

#### Scenario: The agent doesn't start
- **WHEN** the agent started with `API_TOKEN=made-up-token-value-1234` reports nothing within the wait
- **THEN** the error names the terminal and the command `env 'API_TOKEN=<hidden>' claude`

#### Scenario: PowerShell
- **WHEN** the same failures happen on Windows with a value that contains a quote
- **THEN** the command shows `$env:API_TOKEN = '<hidden>'` and no part of the value, doubled quotes included

#### Scenario: Failure printed by the command line
- **WHEN** `taxilane open TASK-123 --herdr-app` fails because the app's command timed out
- **THEN** the message on standard error names the variables but none of their values

#### Scenario: Very short value
- **WHEN** a variable's value is `/` or `80` and the Herdr app's explanation of the failure names `/srv/app` and port `8080`
- **THEN** the explanation shows `<hidden>` in place of the whole path and the whole number

#### Scenario: Worktree without environment
- **WHEN** opening a worktree that declares no environment fails
- **THEN** the error keeps the command and the app's explanation as they were

### Requirement: Terminals that belong to a checkout
When opening a worktree or the main checkout in the Herdr app, Taxilane SHALL count as the checkout's the terminals and spaces whose folder is the checkout's or a subfolder of it, except those in a folder that is, or is inside, another checkout nested in it (a folder with a `.git` entry). These SHALL be the same terminals agent detection gives that checkout. The multirepo folder SHALL only count the terminals in exactly that folder.

#### Scenario: Agent in a subfolder of the main checkout
- **WHEN** an agent runs in a Herdr app terminal in `~/projects/main-repo/app`, the main checkout's row shows it and the user clicks it
- **THEN** the app focuses that terminal, the outcome is "focused" and no agent is started

#### Scenario: Agent of a worktree nested in the main checkout
- **WHEN** the only live agent runs in `~/projects/main-repo/.claude/worktrees/x`, a worktree nested in the main checkout, and the user opens the main checkout in the Herdr app
- **THEN** that agent isn't focused, a new space opens in the main checkout's folder and the outcome is "opened"

#### Scenario: Agent in a subfolder of a worktree
- **WHEN** an agent runs in a Herdr app terminal in a subfolder of worktree `TASK-123` and the user opens `TASK-123` in the Herdr app
- **THEN** the app focuses that terminal and the outcome is "focused"

#### Scenario: Agents in the checkout's folder and in a subfolder
- **WHEN** one agent runs in the main checkout's folder and another in a subfolder, and the user opens the main checkout in the Herdr app without asking for a terminal
- **THEN** the app focuses the agent in the checkout's own folder

#### Scenario: Session of an agent in a subfolder
- **WHEN** the only live agent is a Claude session named `main-repo-app` in `~/projects/main-repo/app` and the user runs `taxilane open ~/projects/main-repo --herdr-app --json`
- **THEN** the output reports `session_name` `main-repo-app`
