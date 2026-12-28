# orca-integration Specification

## Purpose
Connects Taxilane with Orca, the desktop app for running coding agents in worktrees. Taxilane worktrees open in Orca under their repository, with their environment and the project's agent. Worktrees Orca creates are provisioned and released through its repository hooks.

## Requirements

### Requirement: Open a worktree in Orca from the desktop app
When Orca is installed, the worktree's detail, its row's context menu, the command palette, the tray and the menu bar SHALL offer an "Open in Orca" action, as the primary action when Orca is the default runner and in "Open with…" otherwise, that opens the worktree in Orca under its repository. The action SHALL open a focused terminal in the worktree whose shell has the worktree's environment, and SHALL run the project's agent launch command in it.

#### Scenario: Worktree with an environment
- **WHEN** the user opens in Orca a worktree whose repository declares `env` or a provider that adds variables
- **THEN** Orca shows the worktree under its repository with a focused terminal in it, the terminal's shell has every variable `taxilane env` prints for that worktree, and the agent command runs with them

#### Scenario: Worktree without an environment
- **WHEN** the repository declares no environment
- **THEN** the terminal opens in the worktree and runs the agent command, with no extra variables

#### Scenario: Agent command and permissions
- **WHEN** the project's agent launch configuration resolves to `claude`
- **THEN** that command runs, the same one the copied launch command uses, with the session name Taxilane gives Claude sessions, and Orca's own agent launch settings, such as its full-access default, aren't applied

### Requirement: Make the worktree visible in Orca
Before opening a worktree, Taxilane SHALL register its repository with Orca when Orca doesn't know it. When Orca would hide worktrees it didn't create for that repository, Taxilane SHALL set the repository to show them. It SHALL NOT change any other repository's setting.

#### Scenario: Repository unknown to Orca
- **WHEN** the user opens in Orca a worktree of a repository Orca has never registered
- **THEN** Orca registers the repository and lists the worktree under it

#### Scenario: External worktrees hidden
- **WHEN** Orca knows the repository but hides worktrees it didn't create
- **THEN** that repository is set to show them, and the worktree appears in Orca's sidebar

#### Scenario: Already visible
- **WHEN** Orca already shows the repository's external worktrees
- **THEN** no repository setting changes

### Requirement: Reuse the worktree's live agent in Orca
When Orca already has a terminal with a live agent in the worktree, opening it in Orca SHALL focus that terminal, SHALL NOT type anything into any terminal and SHALL NOT open another one. When none of the worktree's terminals has a live agent, it SHALL open a new terminal with the same environment and agent command as a fresh open, and leave the other terminals as they are.

#### Scenario: Agent running
- **WHEN** the user opens in Orca a worktree where Orca reports a `claude` agent in one of its terminals
- **THEN** that terminal is focused and nothing is created or typed

#### Scenario: Agent finished its turn
- **WHEN** the worktree's only agent reports `done`
- **THEN** it counts as live and its terminal is focused

#### Scenario: Terminals without an agent
- **WHEN** the worktree has Orca terminals but none runs an agent
- **THEN** a new terminal runs the agent command with the worktree's environment, and the existing terminals stay open

### Requirement: Start Orca when it isn't running
When Orca is installed but its desktop app isn't running, opening a worktree in Orca SHALL start Orca and wait up to 30 seconds for it to accept commands before opening the worktree. With `--no-focus` it SHALL NOT start Orca, as its window would take the focus: the open SHALL fail with exit code 1 and an error that says Orca is closed and to open it or leave `--no-focus` out, changing nothing.

#### Scenario: Orca closed
- **WHEN** the user opens a worktree in Orca while Orca is closed
- **THEN** Orca starts, and the worktree opens in it with its agent

#### Scenario: Orca doesn't come up
- **WHEN** Orca still doesn't accept commands 30 seconds after being started
- **THEN** the open fails with an error saying Orca didn't start

#### Scenario: Orca closed without the focus
- **WHEN** Orca is closed and the user runs `taxilane open TASK-123 --orca --no-focus`
- **THEN** Orca isn't started, standard error says it's closed and what to do, and the command exits with code 1

### Requirement: Report why a worktree can't be opened in Orca
Opening in Orca SHALL fail with a message, and SHALL NOT change the worktree, when Orca isn't installed or its command fails.

#### Scenario: Orca not installed
- **WHEN** neither the `orca` command nor, on Linux, `orca-ide` can be found
- **THEN** the app shows that Orca isn't installed, with a link to onorca.dev

#### Scenario: Orca command fails
- **WHEN** an `orca` command returns an error
- **THEN** the app shows that the worktree couldn't be opened in Orca, with Orca's error message

### Requirement: Verify the agent started in Orca
After starting the agent command in a new Orca terminal, Taxilane SHALL wait up to 10 seconds for Orca to report an agent in that terminal, or for Claude Code's session registry to show a live session in the workspace's folder that runs in that terminal or has the name given to the new session. When the time runs out, the open SHALL fail with an error naming the terminal and the command, and the terminal SHALL stay open.

#### Scenario: Agent detected
- **WHEN** a new terminal runs `claude` and Orca reports an agent in it two seconds later
- **THEN** the open succeeds

#### Scenario: Agent only in the registry
- **WHEN** a new terminal runs `claude -n main-repo-task-123`, Orca reports no agent in it, and a live session named `main-repo-task-123` appears in the worktree's folder
- **THEN** the open succeeds

#### Scenario: Agent never detected
- **WHEN** neither Orca nor Claude Code's session registry shows the agent 10 seconds after the new terminal started
- **THEN** the open fails with an error naming the terminal and the command, and the terminal stays open

#### Scenario: Agent only focused
- **WHEN** the open only focuses a live agent
- **THEN** nothing is started and nothing is waited for

### Requirement: Open a worktree in Orca from the command line
`taxilane open <target> --orca`, or `taxilane open <target>` without a runner flag when Orca is the runner in use, SHALL open the worktree in Orca exactly as the desktop app's "Open in Orca" does. It SHALL report on standard error, with exit code 1, that Orca isn't installed, that it didn't start, that its command failed, or that the agent didn't start. `--json` SHALL report whether the agent was started in a new terminal or a live one was focused, or left without the focus by `--no-focus`.

#### Scenario: Worktree with an environment
- **WHEN** the user runs `taxilane open TASK-123 --orca` and the repository declares `env`
- **THEN** the terminal's shell has every variable `taxilane env` prints for that worktree, and the agent command runs with them

#### Scenario: Orca in use without a flag
- **WHEN** Orca is the runner in use and the user runs `taxilane open TASK-123`
- **THEN** the worktree opens in Orca as with `taxilane open TASK-123 --orca`

#### Scenario: Orca not installed
- **WHEN** the `orca` command can't be found
- **THEN** the error says Orca isn't installed, names onorca.dev, and the command exits with code 1

#### Scenario: Both targets given
- **WHEN** the user passes both `--herdr` and `--orca`
- **THEN** the command fails with a usage error and opens nothing

### Requirement: Report the Orca outcome in the desktop app
After "Open in Orca", the desktop app SHALL say, in English and Spanish, whether the agent was started in a new terminal or a live agent was focused. It SHALL show an agent that didn't start as an error with the terminal and the command as technical details.

#### Scenario: Live agent focused
- **WHEN** "Open in Orca" focuses the worktree's live agent
- **THEN** the confirmation says the running agent was focused

#### Scenario: Agent didn't start
- **WHEN** Orca doesn't report the agent in time
- **THEN** the worktree shows the error with the terminal and the command as technical details

### Requirement: Provision worktrees from Orca's setup script
`taxilane hook orca setup` SHALL provision the worktree at `ORCA_WORKTREE_PATH` like `taxilane provision <path>`, printing each copied file's relative path, so that a repository's `orca.yaml` can run it as its `scripts.setup`.

#### Scenario: Worktree created by Orca
- **WHEN** Orca creates a worktree of a repository whose `orca.yaml` runs `taxilane hook orca setup`
- **THEN** that worktree gets the files declared by `.taxilane.json`, `.worktreeinclude` and the repository's Taxilane project, its ports are reserved, its `envFile` is written, and the command exits with code 0

#### Scenario: Repository without Taxilane configuration
- **WHEN** the repository has no `.taxilane.json`, no `.worktreeinclude` and no Taxilane project
- **THEN** nothing is copied and the command exits with code 0

#### Scenario: Missing variable
- **WHEN** `ORCA_WORKTREE_PATH` isn't set
- **THEN** the command prints an error on standard error and exits with code 2

#### Scenario: Provisioning fails
- **WHEN** provisioning fails, e.g. because `.taxilane.json` is unreadable
- **THEN** the error is printed on standard error, where Orca's setup terminal shows it, and the command exits with code 1

### Requirement: Flag worktrees created from Orca outside the worktrees folder
After provisioning, when the repository has a Taxilane project and the worktree isn't inside the project's worktrees folder, `taxilane hook orca setup` SHALL print a note naming the project's worktrees folder and recommending creating worktrees from Taxilane, and SHALL still exit with code 0.

#### Scenario: Created in Orca's folder
- **WHEN** Orca creates `~/orca/workspaces/main-repo/TASK-7` for a repository whose Taxilane project keeps worktrees in `~/projects`
- **THEN** the worktree is provisioned and the setup terminal shows that it's outside `~/projects` and that new worktrees should be created from Taxilane

#### Scenario: Inside the worktrees folder
- **WHEN** the worktree is inside the project's worktrees folder, or the repository has no Taxilane project
- **THEN** no note is printed

### Requirement: Release a worktree from Orca's archive script
`taxilane hook orca archive` SHALL free what Taxilane holds for the worktree at `ORCA_WORKTREE_PATH` before Orca removes it, the same as `taxilane remove` does: its emulator, its simulator and its idle Gradle daemons. It SHALL NOT remove the worktree or its branch, and it SHALL exit with code 0 even when freeing something fails, so that Orca's removal goes on.

#### Scenario: Worktree with an emulator
- **WHEN** Orca archives a worktree whose emulator Taxilane started
- **THEN** the emulator is stopped, the worktree and its branch are left to Orca, and the command exits with code 0

#### Scenario: Freeing fails
- **WHEN** stopping the worktree's simulator fails
- **THEN** the failure is printed on standard error and the command exits with code 0

#### Scenario: Unknown action
- **WHEN** `taxilane hook orca` runs with an action other than `setup` or `archive`
- **THEN** it prints a usage error and exits with code 2

### Requirement: Close the Orca terminals of a removed worktree
Every Taxilane removal path SHALL close the Orca terminals of each worktree it actually removes, after the removal succeeds: the desktop app's remove action and "Clean up", `taxilane remove`, `taxilane clean --yes` and `taxilane hook worktree-remove`. When Git can't remove the worktree because its folder is locked by a process, Taxilane SHALL close the worktree's Orca terminals and retry the removal once.

#### Scenario: Worktree open in Orca
- **WHEN** the user removes a worktree with Orca terminals
- **THEN** the worktree is removed and its Orca terminals are closed

#### Scenario: Removal fails
- **WHEN** removing a worktree with Orca terminals fails for a reason other than a locked folder
- **THEN** its Orca terminals stay open

#### Scenario: Folder locked by Orca's shells
- **WHEN** the removal fails because the folder is in use and the worktree has Orca terminals
- **THEN** its Orca terminals are closed, the removal is retried once and succeeds

### Requirement: Orca never blocks a removal
A removal SHALL behave as before, with no Orca message, when Orca isn't installed, isn't running or has no terminals in the worktree. Taxilane SHALL NOT start Orca to remove a worktree. When closing the terminals fails, the removal SHALL still succeed and a warning SHALL name the worktree and Orca's error.

#### Scenario: Orca not running
- **WHEN** a worktree is removed while Orca is installed but closed
- **THEN** the removal behaves as before, Orca isn't started and no Orca message is shown

#### Scenario: Closing fails
- **WHEN** the worktree is removed but closing its Orca terminals fails
- **THEN** the removal is reported as done, the desktop app shows a warning with Orca's message, and the command line prints it on standard error without changing the exit code

### Requirement: Warn before closing Orca terminals
Before the user confirms a removal, Taxilane SHALL say which of the worktrees to remove have Orca terminals and that those terminals, and the agents in them, will be closed. Looking this up SHALL NOT delay or block the confirmation.

#### Scenario: Remove dialog
- **WHEN** the user opens the remove dialog of a worktree with Orca terminals
- **THEN** the dialog says its Orca terminals and the agent in them will be closed

#### Scenario: Cleanup dry run
- **WHEN** the user runs `taxilane clean` without `--yes` and a candidate has Orca terminals
- **THEN** the output includes `would close Orca terminals of <path>` for it

#### Scenario: Orca not reachable
- **WHEN** Orca isn't running or can't be reached
- **THEN** the dialog shows no Orca notice and works as before

### Requirement: Reading Orca's agents doesn't slow the list
Reading agents from Orca SHALL run at most once per check for all projects. It SHALL run nothing when Orca isn't installed and SHALL NOT start Orca. After a failed read it SHALL wait at least 30 seconds before trying again, and a failed or slow read SHALL NOT delay showing the rest of the worktrees' state.

#### Scenario: Orca closed
- **WHEN** Orca isn't running during several consecutive checks
- **THEN** Taxilane asks Orca at most once every 30 seconds, never starts it, and shows agents without Orca states meanwhile

### Requirement: Keep Orca's board status in step with the worktree's state
For each non-main worktree Orca lists, Taxilane SHALL set Orca's board status from the worktree's state: `todo` when it's new, `in-progress` when an agent is working or it needs you, `in-review` when it's stopped or inactive, and `completed` when it's merged. A folder missing, the main worktree or a state not read yet SHALL leave the status untouched.

#### Scenario: A new worktree goes to "todo"
- **WHEN** Orca lists a worktree with no commits of its own, no uncommitted changes and no agent running, and its status is `in-progress`
- **THEN** Taxilane sets its board status in Orca to `todo`

#### Scenario: A merged worktree goes to "completed"
- **WHEN** a worktree Orca lists is merged into its base
- **THEN** Taxilane sets its board status in Orca to `completed`

#### Scenario: A pushed worktree goes to "in-review"
- **WHEN** a worktree Orca lists has commits of its own, all pushed, nothing uncommitted, isn't merged and has no agent working
- **THEN** Taxilane sets its board status in Orca to `in-review`

#### Scenario: The main worktree is left alone
- **WHEN** Orca lists the repository's main worktree
- **THEN** Taxilane doesn't change its board status, comment or links

### Requirement: Respect a status moved by hand in Orca
Taxilane SHALL write a worktree's board status only when the status that matches its state differs from the one Taxilane last wrote for that worktree, remembered across restarts of the app and the command line. A status moved by hand in Orca SHALL stay until the worktree's state maps to a different status.

#### Scenario: A card moved by hand stays
- **WHEN** Taxilane set a worktree to `in-review`, someone moved it to `todo` in Orca and the worktree's state hasn't changed
- **THEN** the next sync leaves the status at `todo`

#### Scenario: A state change moves the card again
- **WHEN** that worktree is then merged into its base
- **THEN** the next sync sets its status to `completed`

### Requirement: Show Taxilane's summary as the worktree's comment in Orca
For each non-main worktree Orca lists, Taxilane SHALL set Orca's comment to a one-line summary of the worktree's state starting with `Taxilane: `, such as `Taxilane: needs you · 3 uncommitted changes · 2 commits not pushed`. It SHALL write it only when Orca's comment is empty or starts with `Taxilane: `, and only when it differs.

#### Scenario: An empty comment gets the summary
- **WHEN** Orca lists a worktree with an empty comment, 3 uncommitted changes and 2 commits not pushed to its upstream
- **THEN** Taxilane sets its comment to a summary that starts with `Taxilane: needs you` and mentions the 3 uncommitted changes and the 2 commits not pushed

#### Scenario: A comment written in Orca is kept
- **WHEN** a worktree's comment in Orca is "waiting for design review"
- **THEN** Taxilane doesn't change the comment

#### Scenario: An unchanged summary isn't rewritten
- **WHEN** a worktree's comment in Orca already equals Taxilane's summary
- **THEN** Taxilane doesn't send a comment for it

### Requirement: Link the worktree's pull request in Orca
When the GitHub CLI (`gh`) is installed and signed in, and a worktree Orca lists has a branch pushed to an upstream and no pull request linked in Orca, Taxilane SHALL link the most recent pull request whose head is that branch, open, merged or closed. A pull request already linked in Orca SHALL NOT be replaced or cleared.

#### Scenario: A pushed branch with a pull request is linked
- **WHEN** a worktree's branch `feature/login` is pushed, Orca has no pull request linked to it and `gh` finds pull request 42 for that branch
- **THEN** Taxilane links pull request 42 to the worktree in Orca

#### Scenario: An existing link is kept
- **WHEN** Orca already links pull request 7 to the worktree
- **THEN** Taxilane doesn't look the branch up and doesn't change the link

#### Scenario: No GitHub CLI
- **WHEN** `gh` isn't installed, isn't signed in or the repository isn't on GitHub
- **THEN** Taxilane links nothing and still syncs the status and the comment

### Requirement: Link the worktree's issue in Orca
When the last segment of a worktree's branch starts with an issue number (`123-login`, `123`, `issue-123` or `gh-123`), Orca has no issue linked to it and `gh` finds that issue in the repository, Taxilane SHALL link the issue in Orca. An issue already linked SHALL NOT be replaced or cleared.

#### Scenario: A branch named after an issue
- **WHEN** a worktree's branch is `feature/123-login`, Orca has no issue linked and issue 123 exists
- **THEN** Taxilane links issue 123 to the worktree in Orca

#### Scenario: A task id that isn't an issue number
- **WHEN** a worktree's branch is `feature/TASK-123`
- **THEN** Taxilane doesn't link any issue

### Requirement: Keep GitHub lookups rare
Taxilane SHALL look up a worktree's pull request or issue with `gh` at most once every 10 minutes per worktree, counted across the desktop app and every command and hook, and each lookup SHALL have a time limit of 10 seconds per lookup, and SHALL NOT look up a link Orca already has. A failed lookup SHALL be treated as no link.

#### Scenario: Repeated checks
- **WHEN** the desktop app checks its projects every few seconds and a pushed worktree has no pull request
- **THEN** `gh` is asked about that worktree's branch at most once every 10 minutes

#### Scenario: Repeated hooks
- **WHEN** Claude Code's hooks sync a pushed worktree with no pull request on every prompt and every finished turn for an hour
- **THEN** `gh` is asked about that worktree's branch at most six times

### Requirement: When Taxilane syncs a worktree to Orca
Taxilane SHALL sync the worktrees Orca lists on the desktop app's periodic check while Orca is running, the worktree it opens with "Open in Orca" or `taxilane open --orca`, the worktree `taxilane hook orca setup` provisions, the worktree of a Claude Code session after each `taxilane hook agent-state`, and the worktrees `taxilane orca sync` names. Syncing SHALL NOT start Orca, change a repository's visibility in Orca or act on a worktree Orca doesn't list.

#### Scenario: Orca not running
- **WHEN** Orca is installed but its desktop app isn't running during the desktop app's periodic check
- **THEN** Taxilane doesn't start Orca and doesn't sync anything

#### Scenario: Opening from the command line
- **WHEN** `taxilane open TASK-123 --orca` opens a worktree in Orca
- **THEN** the worktree's status, comment and links are synced before the command ends

#### Scenario: A worktree created from Orca
- **WHEN** Orca runs `taxilane hook orca setup` for a worktree it has just created
- **THEN** after provisioning, Taxilane syncs that worktree's status and comment in Orca

### Requirement: A failed sync never fails the action
A sync that fails, because Orca's command fails, answers late or doesn't list the worktree, SHALL NOT fail or delay the action that triggered it beyond the sync's own time limit, and SHALL NOT be reported as an error of that action. The command line SHALL print a one-line warning on standard error; the desktop app SHALL ignore it and retry on its next check.

#### Scenario: Orca rejects the update
- **WHEN** `taxilane open TASK-123 --orca` opens the worktree but `orca worktree set` fails
- **THEN** the command still exits with success and prints a warning naming the worktree on standard error

### Requirement: Read the ports Orca sees each worktree listen on
When Orca is running, the system SHALL read the listening ports Orca ties to a workspace, matched to Taxilane's worktrees by path, each with its port number, the process listening and the address a dev server printed in an Orca terminal when Orca saw one. A port Orca reports more than once for the same worktree SHALL count once. Listeners Orca doesn't tie to a workspace SHALL be ignored.

#### Scenario: Dev server in a worktree
- **WHEN** a Python server listens on 127.0.0.1:8765 from a worktree's folder and printed `http://127.0.0.1:8765` in an Orca terminal
- **THEN** the worktree's observed ports are 8765, by `Python`, at `http://127.0.0.1:8765`

#### Scenario: Port on IPv4 and IPv6
- **WHEN** Orca reports port 5580 twice for the same worktree
- **THEN** the worktree's observed ports list 5580 once

#### Scenario: Worktree shown but not created by Orca
- **WHEN** a worktree created by Taxilane is visible in Orca and a process in its folder listens on port 10004
- **THEN** the worktree's observed ports include 10004

### Requirement: Reading Orca's ports doesn't slow the list
Reading the ports from Orca SHALL run at most once per check for all worktrees. It SHALL run nothing when Orca isn't installed and SHALL NOT start Orca. After a failed read it SHALL wait at least 30 seconds before trying again, and a failed or slow read SHALL NOT delay showing the rest of the worktrees' state.

#### Scenario: Orca not running
- **WHEN** Orca is installed but its app isn't running
- **THEN** no worktree has observed ports, Orca isn't started, and nothing reports an error

#### Scenario: Failed read
- **WHEN** reading the ports from Orca fails
- **THEN** no worktree has observed ports, and Orca isn't asked for them again for at least 30 seconds

### Requirement: Find a live Claude that Orca doesn't report
When none of a workspace's Orca terminals reports an agent, opening it in Orca SHALL look in Claude Code's session registry for a live session in the workspace's folder whose process runs in one of those terminals. It SHALL focus that terminal and report `focused` with the session's name, and SHALL NOT start another agent. It SHALL prefer the session with the expected name, then the most recently started one.

#### Scenario: Orca lost track of the agent
- **WHEN** the user opens in Orca a worktree whose terminal runs a live Claude session named `main-repo-task-123`, but Orca reports no agent in any of its terminals
- **THEN** that terminal is focused, the result is `focused` with `session_name` `main-repo-task-123`, and no terminal is created

#### Scenario: Session outside Orca
- **WHEN** a live Claude session runs in the worktree's folder but not in any of the worktree's Orca terminals, for example in another terminal app
- **THEN** a new Orca terminal runs the agent command as in a fresh open

#### Scenario: Terminal unknown
- **WHEN** the terminal a live session runs in can't be determined, for example because the system doesn't expose another process's environment
- **THEN** a new Orca terminal runs the agent command as in a fresh open

#### Scenario: Multirepo agent
- **WHEN** the user opens the multirepo agent in Orca and its folder's terminal runs a live Claude session that Orca doesn't report
- **THEN** that terminal is focused and no other agent is started

### Requirement: Show a started emulator in Orca's emulator view
When Taxilane starts a worktree's emulator, from the command line or the desktop app, and that worktree is open in a running Orca with at least one terminal, Taxilane SHALL show the emulator in the worktree's emulator view in Orca, with that emulator selected, unless the worktree's iOS simulator is running too and the running Orca is older than 1.4.305. It SHALL do so whether the start launched the emulator or found it already running.

#### Scenario: Worktree open in Orca
- **WHEN** the user runs `taxilane emulator start` in a worktree that Orca lists with a terminal, and its emulator `emulator-5556` boots
- **THEN** the worktree's emulator view in Orca shows `emulator-5556` with live video

#### Scenario: Already running
- **WHEN** the worktree's emulator is already running and the user starts it again
- **THEN** Orca's emulator view shows it again, reusing the view it already had, without a second one

#### Scenario: Started from the desktop app
- **WHEN** the user starts a worktree's emulator from its detail or from the machine view's Android emulators, and Orca lists that worktree
- **THEN** the emulator is shown in that worktree's emulator view in Orca

#### Scenario: Started from the desktop app while the simulator runs
- **WHEN** the user starts from the desktop app the emulator of a worktree that Orca 1.4.305 lists with a terminal and whose simulator is booted
- **THEN** the emulator is shown in Orca and the simulator stays booted

#### Scenario: Another worktree is active in Orca
- **WHEN** the emulator starts while Orca shows a different worktree
- **THEN** the emulator is shown in its own worktree's view and Orca keeps showing the worktree it was showing

### Requirement: Showing the emulator in Orca never gets in the way
Showing an emulator in Orca SHALL be best effort: Taxilane SHALL NOT start Orca for it, SHALL NOT try when Orca isn't installed, isn't running or doesn't list the worktree, and a failure to show it SHALL NOT fail the emulator's start or the open, nor change the emulator.

#### Scenario: Orca closed
- **WHEN** the user starts a worktree's emulator while Orca is installed but not running
- **THEN** the emulator starts, Orca isn't started and no Orca command is run besides its status

#### Scenario: Worktree not in Orca
- **WHEN** Orca is running but doesn't list the worktree
- **THEN** the emulator starts and nothing is shown in Orca

#### Scenario: Orca rejects it
- **WHEN** Orca's command to show the emulator fails
- **THEN** the start still succeeds and the emulator keeps running

### Requirement: Report whether the emulator was shown in Orca
`taxilane emulator start` SHALL say on standard error, after the start, when the emulator was shown in Orca, when showing it was skipped because the worktree's simulator is running too, and when showing it failed, with Orca's message, and say nothing about Orca when the worktree isn't open in it. Its standard output SHALL stay unchanged. With `--json`, the start SHALL report `orcaView` as `shown`, `not-open`, `skipped`, `no-terminals` or `failed`.

#### Scenario: Shown
- **WHEN** the start shows `emulator-5556` in Orca
- **THEN** standard error says it's shown in Orca's emulator view, and standard output is the same as without Orca

#### Scenario: Failed
- **WHEN** Orca's command to show the emulator fails with a message
- **THEN** standard error says the emulator couldn't be shown in Orca, with that message, and the command exits with code 0

#### Scenario: JSON
- **WHEN** the user runs `taxilane emulator start --json` and the worktree isn't open in Orca
- **THEN** the JSON has `"orcaView": "not-open"`

### Requirement: Show the running emulator when opening a worktree in Orca
Opening a worktree in Orca, from the command line, the desktop app or a group, SHALL show the worktree's running emulator or booted simulator in its emulator view, when its repository declares that device's provider, after the agent's terminal is started or focused and without taking the focus from it. When both run it SHALL show the emulator, or neither when the running Orca is older than 1.4.305. It SHALL NOT start a stopped device, and failing to show one SHALL NOT fail the open.

#### Scenario: Emulator running
- **WHEN** the user opens in Orca a worktree whose emulator `emulator-5556` is running
- **THEN** Orca's emulator view of the worktree shows `emulator-5556`, and the agent's terminal is the one in front

#### Scenario: Simulator booted
- **WHEN** the user opens in Orca a worktree whose simulator is booted
- **THEN** Orca's emulator view of the worktree shows that simulator, and the agent's terminal is the one in front

#### Scenario: Emulator stopped
- **WHEN** the worktree's emulator and simulator aren't running or were never acquired
- **THEN** the worktree opens as before and no device is started or shown

#### Scenario: Reported by the command line
- **WHEN** `taxilane open TASK-123 --orca --json` shows `emulator-5556`
- **THEN** the JSON has `"emulator": "emulator-5556"`, `"simulator": null` and `"devicesSkipped": false`; `emulator` or `simulator` is `null` when that device wasn't shown

#### Scenario: Worktree without tabs
- **WHEN** the user runs `taxilane open TASK-123 --orca` for a worktree that has no tabs in Orca and whose simulator is booted
- **THEN** the worktree has the agent's terminal in front and a tab with that simulator

#### Scenario: Live agent
- **WHEN** the user opens in Orca a worktree with a live agent and its emulator running
- **THEN** the agent's terminal is focused, and the emulator is then shown in the worktree's emulator view without coming to the front

### Requirement: Stopping the emulator needs nothing from Orca
Stopping or releasing a worktree's emulator SHALL NOT run any Orca command. Orca's stream of that emulator ends when the emulator exits, and starting the emulator again SHALL show it live in the same view.

#### Scenario: Stop while shown
- **WHEN** the user stops a worktree emulator that Orca shows
- **THEN** the emulator exits and no Orca command runs

#### Scenario: Start again
- **WHEN** the user starts that emulator again while the worktree is open in Orca
- **THEN** Orca's emulator view shows it live again

### Requirement: Show a started simulator in Orca's emulator view
When Taxilane starts a worktree's iOS simulator, from the command line or the desktop app, and that worktree is open in a running Orca with at least one terminal, Taxilane SHALL show the simulator in the worktree's emulator view in Orca, with that simulator selected. It SHALL do so whether the start booted the simulator or found it already booted. It SHALL be best effort, as for the emulator: it never starts Orca, and a failure never fails the start nor changes the simulator.

#### Scenario: Worktree open in Orca
- **WHEN** the user runs `taxilane simulator start` in a worktree that Orca lists with a terminal, and its simulator boots
- **THEN** the worktree's emulator view in Orca shows that simulator with live video

#### Scenario: Already booted
- **WHEN** the worktree's simulator is already booted and the user starts it again
- **THEN** Orca's emulator view shows it again, without a second view

#### Scenario: Started from the desktop app
- **WHEN** the user starts a worktree's simulator from its detail or from the machine view's iOS simulators, and Orca lists that worktree
- **THEN** the simulator is shown in that worktree's emulator view in Orca

#### Scenario: Orca closed
- **WHEN** the user starts a worktree's simulator while Orca is installed but not running
- **THEN** the simulator boots, Orca isn't started and no Orca command is run besides its status

#### Scenario: Orca rejects it
- **WHEN** Orca's command to show the simulator fails
- **THEN** the start still succeeds and the simulator stays booted

### Requirement: Leave a held physical device in Orca's view when the simulator starts
When the running Orca is older than 1.4.305 and Taxilane starts the simulator of a worktree that holds a connected Android physical device, from the command line or the desktop app, it SHALL NOT show the simulator in Orca, as when the worktree's emulator is running.

#### Scenario: Phone held
- **WHEN** the user starts, from the command line or the desktop app, the simulator of a worktree that Orca 1.4.304 lists and that holds the connected Pixel 8
- **THEN** the simulator boots and Orca's emulator view is left as it was

### Requirement: Report whether the simulator was shown in Orca
`taxilane simulator start` SHALL say on standard error, after the start, when the simulator was shown in Orca, when showing it was skipped because the worktree's emulator is running too or it holds a connected Android physical device, and when showing it failed, with Orca's message, and say nothing about Orca when the worktree isn't open in it. Its standard output SHALL stay unchanged. With `--json`, the start SHALL report `orcaView` as `shown`, `not-open`, `skipped`, `no-terminals` or `failed`.

#### Scenario: Shown
- **WHEN** the start shows the simulator in Orca
- **THEN** standard error says its UDID is shown in Orca's emulator view, and standard output is the same as without Orca

#### Scenario: Failed
- **WHEN** Orca's command to show the simulator fails with a message
- **THEN** standard error says the simulator couldn't be shown in Orca, with that message, and the command exits with code 0

#### Scenario: JSON
- **WHEN** the user runs `taxilane simulator start --json` and the worktree isn't open in Orca
- **THEN** the JSON has `"orcaView": "not-open"`

#### Scenario: Phone held on an older Orca
- **WHEN** the user runs `taxilane simulator start --json` in a worktree that Orca 1.4.304 lists and that holds the connected Pixel 8
- **THEN** standard error says the simulator wasn't shown because the worktree's emulator is running too or it holds a physical device, and that Orca 1.4.305 or newer shows it, and the JSON has `"orcaView": "skipped"`

#### Scenario: Phone held
- **WHEN** the user runs `taxilane simulator start --json` in a worktree that Orca 1.4.305 lists with a terminal and that holds the connected Pixel 8
- **THEN** standard error says the simulator is shown in Orca's emulator view, and the JSON has `"orcaView": "shown"`

### Requirement: Show one device when a worktree has its simulator and another device
Orca shows one device per worktree, and versions older than 1.4.305 shut down the simulator it replaces. When a worktree's simulator is booted beside a running emulator or a held Android physical device, Taxilane SHALL show one of them on Orca 1.4.305 or newer: the one just started or acquired, or, when opening, the physical device, else the emulator. On an older Orca, or when its version can't be read, it SHALL show neither, and the command line SHALL say why.

#### Scenario: Emulator started while the simulator runs
- **WHEN** the user runs `taxilane emulator start` in a worktree that Orca 1.4.305 lists with a terminal and whose simulator is booted
- **THEN** the emulator starts and is shown in Orca, the simulator stays booted, standard error says the emulator is shown, and `--json` reports `"orcaView": "shown"`

#### Scenario: Simulator started while the emulator runs
- **WHEN** the user runs `taxilane simulator start` in a worktree that Orca 1.4.305 lists with a terminal and whose emulator is running
- **THEN** the simulator boots and is shown in Orca, the emulator keeps running, and `--json` reports `"orcaView": "shown"`

#### Scenario: Simulator started while a phone is held
- **WHEN** the user starts, from the command line or the desktop app, the simulator of a worktree that Orca 1.4.305 lists with a terminal and that holds the connected Pixel 8
- **THEN** the simulator boots and is shown in Orca, and the Pixel 8 stays connected and held

#### Scenario: Opened with both running
- **WHEN** the user opens in Orca 1.4.305 a worktree whose emulator `emulator-5556` and simulator are both running
- **THEN** the worktree opens, its emulator view shows `emulator-5556`, the simulator stays booted, nothing is said about devices that weren't shown, and `taxilane open TASK-123 --orca --json` has `"emulator": "emulator-5556"`, `"simulator": null` and `"devicesSkipped": false`

#### Scenario: Opened with the simulator, the emulator and a phone
- **WHEN** the user opens in Orca 1.4.305 a worktree whose emulator and simulator are running and which holds the connected Pixel 8
- **THEN** its emulator view shows the Pixel 8, and the emulator and the simulator keep running

#### Scenario: Emulator started on an older Orca
- **WHEN** the user runs `taxilane emulator start` in a worktree that Orca 1.4.304 lists and whose simulator is booted
- **THEN** the emulator starts, nothing is shown in Orca, the simulator stays booted, standard error says the emulator wasn't shown because the worktree's simulator is running too and this Orca would shut it down, and that Orca 1.4.305 or newer shows it, and `--json` reports `"orcaView": "skipped"`

#### Scenario: Simulator started on an older Orca
- **WHEN** the user runs `taxilane simulator start` in a worktree that Orca 1.4.304 lists and whose emulator is running
- **THEN** the simulator boots, nothing is shown in Orca, standard error says the simulator wasn't shown and why, and `--json` reports `"orcaView": "skipped"`

#### Scenario: Opened on an older Orca
- **WHEN** the user opens in Orca 1.4.304 a worktree whose emulator and simulator are both running
- **THEN** the worktree opens, no device is shown in its emulator view, the command line says why, and `taxilane open TASK-123 --orca --json` has `"emulator": null`, `"simulator": null` and `"devicesSkipped": true`

#### Scenario: Version unknown
- **WHEN** Orca's status gives no version, or can't be read when the worktree opens, and the worktree's emulator and simulator are both running
- **THEN** neither device is shown, as on an older Orca

#### Scenario: Only one device running
- **WHEN** a worktree whose repository declares both providers has only its simulator booted
- **THEN** the simulator is shown in Orca as if the repository declared only the simulator provider, on any Orca version

### Requirement: Stopping the simulator needs nothing from Orca
Stopping or releasing a worktree's simulator SHALL NOT run any Orca command. Orca's stream of that simulator ends when the simulator shuts down, and starting the simulator again SHALL show it live in the same view.

#### Scenario: Stop while shown
- **WHEN** the user stops a worktree simulator that Orca shows
- **THEN** the simulator shuts down and no Orca command runs

#### Scenario: Start again
- **WHEN** the user starts that simulator again while the worktree is open in Orca
- **THEN** Orca's emulator view shows it live again

### Requirement: Show an acquired Android physical device in Orca's emulator view
When a worktree acquires an Android physical device that is connected, and the worktree is open in a running Orca with at least one terminal, Taxilane SHALL show that device in the worktree's emulator view in Orca, with it selected, unless the worktree's iOS simulator is booted and the running Orca is older than 1.4.305. It SHALL be best effort, as for the emulator: it never starts Orca, and a failure never fails the acquisition nor changes the device.

#### Scenario: Worktree open in Orca
- **WHEN** an agent runs `taxilane device acquire --android` in a worktree that Orca lists with a terminal, and gets the Pixel 8
- **THEN** the worktree's emulator view in Orca shows the Pixel 8 with live video

#### Scenario: Simulator booted
- **WHEN** the worktree's simulator is booted, Orca 1.4.305 lists the worktree with a terminal and it acquires the Pixel 8
- **THEN** the Pixel 8 is shown in Orca, the simulator stays booted, and `--json` reports `"orcaView": "shown"`

#### Scenario: Simulator booted on an older Orca
- **WHEN** the worktree's simulator is booted, Orca 1.4.304 lists the worktree and it acquires the Pixel 8
- **THEN** nothing is shown in Orca, the simulator stays booted, standard error says the Pixel 8 wasn't shown because the worktree's simulator is booted and this Orca would shut it down, and that Orca 1.4.305 or newer shows it, and `--json` reports `"orcaView": "skipped"`

#### Scenario: Orca closed
- **WHEN** the worktree acquires the Pixel 8 while Orca isn't running
- **THEN** the acquisition succeeds and no Orca command runs besides its status

### Requirement: Report whether the physical device was shown in Orca
`taxilane device acquire` SHALL say on standard error when the device was shown in Orca, when it was skipped because the worktree's simulator is booted, when it isn't shown because Orca can't show an iOS physical device, and when showing it failed, with Orca's message. Its standard output SHALL stay unchanged. With `--json`, it SHALL report `orcaView` as `shown`, `not-open`, `skipped`, `unsupported`, `no-terminals` or `failed`.

#### Scenario: iOS device
- **WHEN** a worktree open in Orca acquires an iPhone
- **THEN** standard error says Orca can't show a physical iPhone, and `--json` reports `"orcaView": "unsupported"`

#### Scenario: Failed
- **WHEN** Orca's command to show the Pixel 8 fails with a message
- **THEN** standard error says the device couldn't be shown in Orca, with that message, and the command exits with code 0

### Requirement: Show the held physical device when opening a worktree in Orca
Opening a worktree in Orca SHALL show the connected Android physical device the worktree holds in its emulator view, in place of its running emulator and of its booted simulator, unless its simulator is booted and the running Orca is older than 1.4.305. It SHALL NOT acquire a device, and failing to show it SHALL NOT fail the open. `taxilane open --orca --json` SHALL report it as `physicalDevice`, `null` when none was shown.

#### Scenario: Holds the Pixel 8
- **WHEN** the user opens in Orca a worktree that holds the connected Pixel 8 and whose emulator is stopped
- **THEN** Orca's emulator view shows the Pixel 8 and `--json` has `"physicalDevice"` with its serial

#### Scenario: Pixel 8 and emulator both running
- **WHEN** the worktree holds the connected Pixel 8 and its emulator runs
- **THEN** the Pixel 8 is shown, the emulator keeps running, and `--json` has `"emulator": null`

#### Scenario: Opened from the desktop app
- **WHEN** the user picks "Open in Orca" in the desktop app on a worktree that holds the connected Pixel 8 and whose emulator runs
- **THEN** Orca's emulator view shows the Pixel 8, as when the worktree is opened from the command line

#### Scenario: Opened from the desktop app with the simulator booted
- **WHEN** the user opens in Orca 1.4.305, from the desktop app or the command line, a worktree that holds the connected Pixel 8 and whose simulator is booted
- **THEN** Orca's emulator view shows the Pixel 8, the simulator stays booted, and `--json` has `"physicalDevice"` with its serial, `"simulator": null` and `"devicesSkipped": false`

#### Scenario: Simulator booted on an older Orca
- **WHEN** the user picks "Open in Orca" in the desktop app, with Orca 1.4.304, on a worktree that holds the connected Pixel 8 and whose simulator is booted
- **THEN** the worktree opens, neither device is shown in Orca's emulator view and the simulator stays booted, as when the worktree is opened from the command line

### Requirement: Show each member's held physical device when opening a group in Orca
Opening a multirepo group in Orca, from the command line or the desktop app, SHALL show in each member's worktree the connected Android physical device that worktree holds, as opening that worktree alone does. `taxilane open <id> --orca --json` in the multirepo folder SHALL report it as `physicalDevice` in the member's entry, `null` when none was shown.

#### Scenario: One member holds a phone
- **WHEN** the user opens in Orca a group with `app` and `api`, and only `app`'s worktree holds the connected Pixel 8
- **THEN** Orca's emulator view of `app`'s worktree shows the Pixel 8, and `api`'s shows no device

#### Scenario: Reported as JSON
- **WHEN** the user opens that group with `taxilane open TASK-123 --orca --json`
- **THEN** `app`'s entry has `"physicalDevice"` with the Pixel 8's serial and `api`'s has `"physicalDevice": null`

#### Scenario: Phone and emulator
- **WHEN** `app`'s worktree holds the connected Pixel 8 and its emulator runs
- **THEN** the Pixel 8 is shown, the emulator keeps running, and `app`'s entry has `"emulator": null`

#### Scenario: Phone and booted simulator
- **WHEN** `app`'s worktree holds the connected Pixel 8, its simulator is booted and the running Orca is 1.4.305
- **THEN** the Pixel 8 is shown in `app`'s worktree, the simulator stays booted, and its entry has `"physicalDevice"` with the Pixel 8's serial and `"devicesSkipped": false`

#### Scenario: Phone and booted simulator on an older Orca
- **WHEN** `app`'s worktree holds the connected Pixel 8, its simulator is booted and the running Orca is 1.4.304
- **THEN** `app`'s worktree opens with neither device shown, the simulator stays booted, and its entry has `"devicesSkipped": true`

#### Scenario: Opened from the desktop app
- **WHEN** the user picks "Open all in Orca" in the desktop app on that group
- **THEN** Orca shows the same devices as when the group is opened from the command line

#### Scenario: A member fails to open
- **WHEN** `api`'s worktree fails to open in Orca
- **THEN** its entry has `"physicalDevice": null`

### Requirement: Sync Orca's board from Claude Code's hooks
After `taxilane hook agent-state` records a Claude Code session's state, when the session runs in a non-main worktree of a repository and Orca is installed, Taxilane SHALL sync that worktree's board status, comment and links in Orca in a separate process, and the hook SHALL return without waiting for it. A sync that fails SHALL NOT change the hook's output or exit code.

#### Scenario: The agent finishes its turn with the desktop app closed
- **WHEN** Orca is running, Taxilane's desktop app isn't, and Claude Code's Stop hook fires in worktree TASK-123 after its agent pushed the branch
- **THEN** the hook exits right away and, shortly after, TASK-123's card in Orca shows the status, comment and pull request link for its new state

### Requirement: No sync from hooks where there's no card
`taxilane hook agent-state` SHALL NOT start a sync for the main worktree, a multirepo folder, a directory outside a repository, or when Orca isn't installed.

#### Scenario: Orca isn't installed
- **WHEN** Claude Code's UserPromptSubmit hook fires in a worktree and Orca isn't installed
- **THEN** the hook records the session's state and starts no sync

#### Scenario: Main worktree
- **WHEN** Claude Code's Stop hook fires in a repository's main worktree
- **THEN** the hook starts no sync

### Requirement: Sync Orca's board from the command line
`taxilane orca sync [<target>]` SHALL sync the board status, comment and links of the worktree the target names, or of every worktree of the current project without a target, by the same rules as the desktop app, without the desktop app running. When Orca isn't installed or isn't running, it SHALL NOT start Orca.

#### Scenario: Catching up after a merge on GitHub
- **WHEN** worktree TASK-123's pull request was merged on GitHub, Orca is running and its card shows `in-review`
- **THEN** `taxilane orca sync TASK-123` moves the card to `completed`, prints `updated <path> in Orca` and exits with `0`

#### Scenario: Every worktree of the project
- **WHEN** `taxilane orca sync` runs in a project with three worktrees, one of them already in step in Orca and one not listed by Orca
- **THEN** it updates only the remaining worktree and prints one line for it

### Requirement: What `taxilane orca sync` reports
`taxilane orca sync` SHALL print `updated <path> in Orca` for each worktree whose card it changed and a one-line warning on standard error for each one it couldn't update, and SHALL say on standard error when Orca isn't running. It SHALL exit with `1` when Orca isn't running, the recorded bases can't be read or any update failed, and `0` otherwise. With `--json`, it SHALL print whether Orca is running, the worktrees updated and the failures.

#### Scenario: Orca not running
- **WHEN** `taxilane orca sync` runs while Orca's desktop app isn't running
- **THEN** it doesn't start Orca, prints that Orca isn't running on standard error and exits with `1`

#### Scenario: Recorded bases can't be read
- **WHEN** `taxilane orca sync` runs while Orca is running and the repository's recorded bases can't be read
- **THEN** it updates no card, prints the reason on standard error and exits with `1`

### Requirement: Concurrent syncs keep what each remembers
Syncs that run at the same time SHALL keep every board status and lookup time each of them remembers.

#### Scenario: Two sessions sync at once
- **WHEN** the hooks of two sessions in worktrees TASK-1 and TASK-2 sync at the same time and each writes a board status
- **THEN** Taxilane remembers the status it wrote for both worktrees

### Requirement: Open another agent session in Orca from the command line
`taxilane open <target> --orca --new` SHALL start the agent in a new focused terminal of the target's workspace with every variable `taxilane env` prints for it, even when one of its terminals already runs a live agent, and SHALL keep the existing terminals. It SHALL name the session distinctly from live Claude sessions and report the new terminal and the session name, on its line and in `--json` (`"orca": "started-agent"`, `terminal`, `agent`, `session_name`).

#### Scenario: Live agent in the worktree
- **WHEN** one of the worktree's Orca terminals runs a live Claude session named `main-repo-task-123` and the user runs `taxilane open TASK-123 --orca --new --json`
- **THEN** a new terminal runs the agent command with `-n main-repo-task-123-2`, the existing terminal keeps its agent, and the JSON has `"orca": "started-agent"`, the new terminal and `"session_name": "main-repo-task-123-2"`

#### Scenario: No live agent
- **WHEN** none of the worktree's Orca terminals runs a live agent and the user runs `taxilane open TASK-123 --orca --new`
- **THEN** the worktree opens in Orca as with `taxilane open TASK-123 --orca`

### Requirement: Open in Orca without taking the focus
`taxilane open <target> --no-focus`, when it opens in Orca, SHALL open the worktree and start its agent as without the option, but Orca SHALL keep showing the workspace and tab it showed and its window SHALL NOT be raised. This SHALL hold for a worktree without a live agent and with `--new`. Without `--no-focus` the command SHALL take the focus as before.

#### Scenario: Worktree without an agent
- **WHEN** Orca shows another worktree and an agent runs `taxilane open TASK-123 --orca --no-focus`
- **THEN** a background terminal of TASK-123 runs the agent with the worktree's environment, the output says `opened` with its terminal, and Orca still shows the other worktree

#### Scenario: Another session
- **WHEN** a terminal of the worktree runs a live agent and the user runs `taxilane open TASK-123 --orca --new --no-focus`
- **THEN** the agent starts in a new background terminal and the tab shown doesn't change

#### Scenario: Without the option
- **WHEN** the user runs `taxilane open TASK-123 --orca`
- **THEN** Orca comes to the front with the agent's terminal, as before

### Requirement: Report a live agent in Orca left without the focus
When one of the worktree's Orca terminals runs a live agent, `taxilane open --orca --no-focus` without `--new` SHALL switch to no terminal, type nothing, create nothing and not raise Orca's window. It SHALL report the terminal, the agent and the session name it would have focused, with the outcome `already-open` in `--json` and a line that says the agent is already running, and SHALL exit with code 0.

#### Scenario: Live agent
- **WHEN** terminal `term_1` of the worktree runs a live agent and the user runs `taxilane open TASK-123 --orca --no-focus --json`
- **THEN** the output has `"orca": "already-open"` and `"terminal": "term_1"`, and Orca shows what it showed

### Requirement: Attach the worktree's device without taking the focus
With `--no-focus`, when opening in Orca starts an agent, it SHALL attach the device it would show in the worktree's emulator view, and report it, without bringing the emulator's tab to the front. When it only reports a live agent it SHALL attach no device.

#### Scenario: Emulator running
- **WHEN** the worktree has no live agent, its emulator `emulator-5556` is running and the user runs `taxilane open TASK-123 --orca --no-focus --json`
- **THEN** the worktree has a background tab in Orca with `emulator-5556`, even if it had no tabs before, the JSON has `"emulator": "emulator-5556"`, and the tab shown doesn't change

#### Scenario: Live agent
- **WHEN** the worktree has a live agent and its emulator running, and the user runs `taxilane open TASK-123 --orca --no-focus --json`
- **THEN** the output has `"orca": "already-open"` and `"emulator": null`, and the device Orca shows for the worktree doesn't change

### Requirement: Reading Orca's terminal titles doesn't slow the list
The desktop app SHALL read the titles of a worktree's Orca terminals at most once per check, and only for worktrees where several agents run and Orca reports one. After a failed read it SHALL keep the titles it knew and wait at least 30 seconds before trying again. The command line SHALL NOT read them.

#### Scenario: Several sessions in Orca
- **WHEN** Orca reports two Claude agents in one worktree and one in another
- **THEN** the app reads the terminals of the first worktree only

#### Scenario: Terminals can't be read
- **WHEN** reading them fails
- **THEN** the sessions are shown with their states, without a name that could be another session's

### Requirement: Focus one Orca terminal
Focusing a session that runs in Orca from its line SHALL show the terminal Orca reports that session in and bring Orca's window forward, without starting an agent or typing anything. When that terminal no longer exists, it SHALL fail saying so and SHALL NOT show another one.

#### Scenario: Second terminal
- **WHEN** Orca reports agents in two terminals of a worktree and the user focuses the second one's session
- **THEN** Orca switches to the second terminal

#### Scenario: Closed terminal
- **WHEN** the session's terminal was closed after the last check
- **THEN** the worktree shows an error saying the session's terminal is no longer open in Orca

### Requirement: Don't claim a device is shown in a worktree without terminals in Orca
Orca only adds the emulator's tab to a worktree that already has a tab. So, when `taxilane emulator start`, `taxilane simulator start` or `taxilane device acquire` would show a device in a worktree that Orca lists without any terminal, Taxilane SHALL attach it all the same, SHALL say on standard error that it may not be shown and what to do, instead of saying that it's shown, and SHALL report `"orcaView": "no-terminals"` with `--json`. The exit code and standard output SHALL stay unchanged.

#### Scenario: Simulator
- **WHEN** the user runs `taxilane simulator start --json` in a worktree that Orca lists without any terminal
- **THEN** the simulator is attached to the worktree in Orca, standard error says it may not be in Orca's emulator view and to open a terminal there and run the command again, the JSON has `"orcaView": "no-terminals"`, and the command exits with code 0

#### Scenario: Emulator
- **WHEN** the user runs `taxilane emulator start --json` in a worktree that Orca lists without any terminal
- **THEN** standard error says the emulator may not be in Orca's emulator view, and the JSON has `"orcaView": "no-terminals"`

#### Scenario: Android physical device
- **WHEN** an agent runs `taxilane device acquire --android --json` in a worktree that Orca lists without any terminal
- **THEN** standard error says the device may not be in Orca's emulator view, and the JSON has `"orcaView": "no-terminals"`

#### Scenario: Run again with a terminal
- **WHEN** the user opens a terminal in that worktree in Orca and runs the start again
- **THEN** the device is shown in the worktree's emulator view and reported as `shown`

### Requirement: Say why opening in Orca showed no device
When opening a worktree in Orca shows none of its devices, because the running Orca is older than 1.4.305 and its simulator is booted beside a running emulator or a held Android physical device, the command line and the desktop app SHALL say that its devices weren't shown, why, and that Orca 1.4.305 or newer shows one of them. The text SHALL be true for either device, SHALL NOT claim that Orca's view is empty, and the app's SHALL be in the app's language.

#### Scenario: Opened with the simulator booted and a phone held
- **WHEN** the user runs `taxilane open TASK-123 --orca`, with Orca 1.4.304, for a worktree whose simulator is booted, whose emulator is stopped and which holds the connected Pixel 8
- **THEN** the worktree opens, no device is shown, and standard error says its devices weren't shown because its simulator is booted alongside a running emulator or a held physical device, that an Orca older than 1.4.305 would shut the simulator down to show another device, and that Orca 1.4.305 or newer shows one of them

#### Scenario: Opened from the desktop app
- **WHEN** the user picks "Open in Orca" in the desktop app, with Orca 1.4.304, on a worktree whose simulator is booted and whose emulator runs, or which holds the connected Pixel 8
- **THEN** the message that says the worktree opened also says, in the app's language, that its devices weren't shown and why

#### Scenario: Group opened from the desktop app
- **WHEN** the user picks "Open all in Orca" on a group where only `app` had its devices skipped
- **THEN** the notice says that the devices of `app` weren't shown and why, and doesn't name the other repositories

#### Scenario: New change that opens in Orca
- **WHEN** "New change" opens its worktrees in Orca and `app`, which already existed, had its devices skipped
- **THEN** the dialog says so next to `app`

#### Scenario: Opened without skipped devices
- **WHEN** the user opens in Orca a worktree with at most its simulator booted, or with no simulator booted, or with two devices on Orca 1.4.305 or newer
- **THEN** neither the command line nor the app mentions devices that weren't shown

### Requirement: Errors of the Orca integration hide the environment's values
When opening a worktree in Orca fails because Orca's command fails or the agent doesn't start in time, Taxilane SHALL report the agent's command line with `<hidden>` in place of every variable's value, in its POSIX and PowerShell forms, and SHALL remove the values of four characters or more from the explanation of the failure. The values SHALL NOT reach the error's message, its technical details, the diagnostics log, the diagnostic report or the command line's output.

#### Scenario: The command times out
- **WHEN** the command that creates the terminal with `API_TOKEN=made-up-token-value-1234` doesn't answer in time
- **THEN** the error says the command didn't finish in time, shows `--command env 'API_TOKEN=<hidden>' claude` and doesn't contain `made-up-token-value-1234`

#### Scenario: Orca repeats the command in its answer
- **WHEN** Orca exits with an error whose message quotes the command line with `DATABASE_URL=postgres://app:made-up-password@db.example.test:5432/app`
- **THEN** the error's explanation shows `<hidden>` in place of the value and neither the error nor the diagnostic report contains any part of it

#### Scenario: Unexpected answer
- **WHEN** Orca answers the command that creates the terminal without the terminal
- **THEN** the error's command shows the variables' names with `<hidden>` instead of their values

#### Scenario: The agent doesn't start
- **WHEN** the agent started with `API_TOKEN=made-up-token-value-1234` isn't detected within the wait
- **THEN** the error names the terminal and the command `env 'API_TOKEN=<hidden>' claude`

#### Scenario: PowerShell
- **WHEN** the same failures happen on Windows with a value that contains a quote
- **THEN** the command shows `$env:API_TOKEN = '<hidden>'` and no part of the value, doubled quotes included

#### Scenario: Failure printed by the command line
- **WHEN** `taxilane open TASK-123 --orca` fails because Orca's command timed out
- **THEN** the message on standard error names the variables but none of their values

#### Scenario: Very short value
- **WHEN** a variable's value has fewer than four characters, such as `/` or `80`, and Orca's explanation of the failure contains those characters
- **THEN** the explanation is kept as Orca wrote it, and the command still shows the variable with `<hidden>`

#### Scenario: Worktree without environment
- **WHEN** opening a worktree that declares no environment fails
- **THEN** the error keeps the command and Orca's explanation as they were
