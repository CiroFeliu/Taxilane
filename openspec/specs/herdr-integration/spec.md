# herdr-integration Specification

## Purpose
Connects Taxilane with Herdr, the terminal multiplexer for AI agents: Taxilane worktrees open in Herdr grouped under their repository with their environment and agent, and worktrees created from Herdr by mistake are still provisioned and flagged.

## Requirements

### Requirement: Open a worktree in Herdr from the desktop app
When Herdr is installed, the worktree's detail, its row's context menu, the command palette, the tray and the menu bar SHALL offer an "Open in Herdr" action, as the primary action when Herdr is the default runner and in "Open with…" otherwise, that opens the worktree in Herdr as a worktree of its repository, grouped under the repository's space, focused, with a single pane in the worktree whose shell has the worktree's environment, and runs the project's agent launch command in that pane.

#### Scenario: Worktree with an environment
- **WHEN** the user opens in Herdr a worktree whose repository declares `env` or a provider that adds variables (e.g. the emulator provider)
- **THEN** a focused Herdr workspace opens in the worktree under the repository's space, its shell has every variable `taxilane env` prints for that worktree (e.g. `PORT`, `ANDROID_SERIAL`), and the agent command runs in it with those variables

#### Scenario: Worktree without an environment
- **WHEN** the repository declares no environment
- **THEN** the workspace opens in the worktree under the repository's space and runs the agent command, with no extra variables

#### Scenario: Agent command
- **WHEN** the project's agent launch configuration resolves to `claude`, or to `headroom wrap claude` with Headroom turned on
- **THEN** that is the command run in the workspace, the same one the copied launch command uses

### Requirement: Reuse the worktree's Herdr workspace
When Herdr already has the worktree open, the "Open in Herdr" action SHALL NOT open another workspace and SHALL NOT close any existing pane, except a pane whose shell lost its folder, which it replaces. When a pane of that workspace has a live agent (Herdr reports an agent status other than `unknown`), it SHALL focus that agent's pane and SHALL NOT type anything into any pane.

#### Scenario: Already open
- **WHEN** the user opens in Herdr a worktree Herdr already has open and one of its panes runs `claude`
- **THEN** that agent's pane is focused, no workspace or pane is created and nothing is typed into its panes

#### Scenario: Already open without an agent
- **WHEN** the user opens in Herdr a worktree Herdr already has open with a single pane in the worktree, after quitting the agent that ran in it, and that pane's shell is back at its prompt
- **THEN** no workspace or pane is created and the agent launch command runs in that pane

#### Scenario: Pane running a program
- **WHEN** the workspace's only pane has no live agent but runs a program in the foreground, e.g. a dev server
- **THEN** a new pane opens in that workspace in the worktree with every variable `taxilane env` prints for it, the agent launch command runs in the new pane, and the existing pane is kept

#### Scenario: Several panes
- **WHEN** the workspace has two or more panes and none has a live agent
- **THEN** a new pane opens in that workspace in the worktree with every variable `taxilane env` prints for it, the agent launch command runs in the new pane, and the existing panes are kept

#### Scenario: Pane in another folder
- **WHEN** the workspace's only pane has no live agent and its shell is in a folder other than the worktree
- **THEN** a new pane opens in that workspace in the worktree with the worktree's environment and runs the agent launch command, and the existing pane is kept

#### Scenario: Processes unknown
- **WHEN** Herdr can't report what runs in the workspace's only pane, e.g. because its version lacks that information
- **THEN** a new pane opens in that workspace as when the pane runs a program, and the open doesn't fail because of it

#### Scenario: Agent finished its turn
- **WHEN** the only agent of the open workspace reports `done` or `idle`
- **THEN** it counts as a live agent and its pane is focused

#### Scenario: Pane whose shell lost its folder
- **WHEN** the workspace's only pane is idle in the worktree but Herdr lists its shell without a current directory
- **THEN** a new pane opens in the worktree, the stale pane is closed and the agent launch command runs in the new pane

### Requirement: Report why a worktree can't be opened in Herdr
The "Open in Herdr" action SHALL show a message instead of failing silently when Herdr isn't installed or its command fails, and SHALL NOT change the worktree in either case.

#### Scenario: Herdr not installed
- **WHEN** the `herdr` command can't be found
- **THEN** the app shows that Herdr isn't installed, with a link to herdr.dev

#### Scenario: Herdr not running or failing
- **WHEN** the `herdr` command exits with an error, e.g. because no Herdr server is running
- **THEN** the app shows that the worktree couldn't be opened in Herdr, with Herdr's error message

### Requirement: Ship a Herdr plugin for worktrees created from Herdr
The repository SHALL ship a Herdr plugin manifest in `integrations/herdr/`, installable with `herdr plugin install CiroFeliu/Taxilane/integrations/herdr`, that declares support for macOS, Linux and Windows and runs `taxilane hook herdr` on Herdr's `worktree.created` and `worktree.removed` events, passing it as an argument list without a shell.

#### Scenario: Plugin installed
- **WHEN** the user installs the plugin and Herdr creates a worktree (from its UI, `herdr worktree create` or its socket API)
- **THEN** Herdr runs `taxilane hook herdr` with the event in its environment

#### Scenario: Worktree removed from Herdr
- **WHEN** the plugin is installed and Herdr removes a worktree (from its UI, `herdr worktree remove` or its socket API)
- **THEN** Herdr runs `taxilane hook herdr` with the `worktree.removed` event in its environment

#### Scenario: Manifest accepted by Herdr
- **WHEN** the manifest is linked with `herdr plugin link integrations/herdr`
- **THEN** Herdr links it without errors or warnings and lists its `worktree.created` and `worktree.removed` hooks

### Requirement: Provision worktrees for Herdr's worktree.created event
`taxilane hook herdr` SHALL read the event name from `HERDR_PLUGIN_EVENT` and its JSON from `HERDR_PLUGIN_EVENT_JSON` and, for `worktree.created`, provision the worktree at the event's `data.worktree.path` like `taxilane provision <path>`, printing each copied file's relative path.

#### Scenario: Worktree created by Herdr
- **WHEN** the hook runs with `HERDR_PLUGIN_EVENT=worktree.created` and an event whose `data.worktree.path` is a linked worktree of a repository
- **THEN** that worktree gets the files declared by `.taxilane.json`, `.worktreeinclude` and the repository's Taxilane project, its ports are reserved, its `envFile` is written, and the command exits with code 0

#### Scenario: Repository without Taxilane configuration
- **WHEN** the worktree's repository has no `.taxilane.json`, no `.worktreeinclude` and no Taxilane project
- **THEN** nothing is copied and the command exits with code 0

#### Scenario: Other event
- **WHEN** the hook runs with an event other than `worktree.created` and `worktree.removed`
- **THEN** it does nothing and exits with code 0

#### Scenario: Missing or invalid event
- **WHEN** `HERDR_PLUGIN_EVENT` or `HERDR_PLUGIN_EVENT_JSON` is missing, the JSON is invalid or it has no `data.worktree.path`
- **THEN** the command prints an error on standard error and exits with code 2

#### Scenario: Provisioning fails
- **WHEN** provisioning fails, e.g. because `.taxilane.json` is unreadable or the path isn't a worktree of its repository
- **THEN** the error is printed on standard error, where Herdr's plugin log keeps it, and the command exits with code 1

### Requirement: Flag worktrees created from Herdr outside the worktrees folder
After provisioning, when the repository has a Taxilane project and the worktree isn't inside the project's worktrees folder, `taxilane hook herdr` SHALL show a Herdr notification naming the worktree and the project's worktrees folder and recommending creating worktrees from Taxilane, and SHALL still exit with code 0.

#### Scenario: Created in Herdr's folder
- **WHEN** Herdr creates `~/.herdr/worktrees/main-repo/feature-task-7` for a repository whose Taxilane project keeps worktrees in `~/projects`
- **THEN** the worktree is provisioned and Herdr shows a notification saying it's outside `~/projects` and that new worktrees should be created from Taxilane

#### Scenario: Inside the worktrees folder or without a project
- **WHEN** the worktree is inside the project's worktrees folder, or the repository has no Taxilane project
- **THEN** no notification is shown

#### Scenario: Notification fails
- **WHEN** Herdr can't show the notification
- **THEN** the failure is noted on standard error and the command still exits with code 0

### Requirement: Close the Herdr workspace of a removed worktree
Every Taxilane removal path (the desktop app's remove action and "Clean up", `taxilane remove`, `taxilane clean --yes` and `taxilane hook worktree-remove`) SHALL close the Herdr workspace of each worktree it actually removes, looking the workspace up before removing and closing it only after the removal succeeds.

#### Scenario: Worktree open in Herdr
- **WHEN** the user removes a worktree that Herdr has open
- **THEN** the worktree is removed and its Herdr workspace is closed

#### Scenario: Cleanup with several worktrees open in Herdr
- **WHEN** `taxilane clean --yes` or the desktop "Clean up" removes two worktrees open in Herdr and prunes a missing one that Herdr also has open
- **THEN** the three Herdr workspaces are closed

#### Scenario: Removal fails
- **WHEN** removing a worktree open in Herdr fails, e.g. because it has uncommitted changes and isn't forced
- **THEN** its Herdr workspace stays open

#### Scenario: Claude Code removes the worktree
- **WHEN** `taxilane hook worktree-remove` removes a worktree that Herdr has open
- **THEN** its Herdr workspace is closed

#### Scenario: Folder locked by Herdr's shells
- **WHEN** removing a worktree that Herdr has open fails because the folder can't be deleted (permission denied, busy or used by another process)
- **THEN** its Herdr workspace is closed, the removal is retried once and succeeds, and the workspace isn't closed a second time

#### Scenario: Panes in another workspace
- **WHEN** the removal is blocked by the folder being locked and a Herdr pane outside the worktree's workspace, such as one in the repository's workspace, has its directory inside the worktree
- **THEN** that pane is closed individually before the retry and the other panes of its workspace stay open

#### Scenario: Locked without Herdr
- **WHEN** the folder is locked but Herdr isn't installed, isn't running or has nothing open in the worktree
- **THEN** nothing is closed and the removal fails with the folder-in-use error

#### Scenario: Another failure
- **WHEN** the removal fails for a reason other than a locked folder
- **THEN** no Herdr workspace or pane is closed

### Requirement: Herdr never blocks a removal
A removal SHALL behave as before when Herdr isn't installed, isn't running or doesn't have the worktree open, with no Herdr message; when closing the workspace fails, the removal SHALL still succeed and a warning SHALL name the worktree and Herdr's error.

#### Scenario: Herdr not available
- **WHEN** a worktree is removed while Herdr isn't installed, its server isn't running or it doesn't have the worktree open
- **THEN** the removal behaves as before and no Herdr message is shown

#### Scenario: Closing fails
- **WHEN** the worktree is removed but `herdr workspace close` fails
- **THEN** the removal is reported as done, the desktop app shows a warning with Herdr's message, and the command line prints it on standard error without changing the exit code

### Requirement: Warn before closing Herdr workspaces
Before the user confirms a removal, Taxilane SHALL say which of the worktrees to remove are open in Herdr and that their workspace, and the agent running there, will be closed. The lookup SHALL NOT delay or block the confirmation.

#### Scenario: Remove dialog
- **WHEN** the user opens the remove dialog of a worktree that Herdr has open
- **THEN** the dialog says that its Herdr workspace and the agent in it will be closed

#### Scenario: Cleanup dialog
- **WHEN** the user opens the "Clean up" dialog and one of the listed worktrees is open in Herdr
- **THEN** that worktree is marked as open in Herdr, with the same notice

#### Scenario: Worktree not open in Herdr
- **WHEN** the worktree isn't open in Herdr, or Herdr can't be reached
- **THEN** the dialog shows no Herdr notice and works as before

#### Scenario: Cleanup dry run
- **WHEN** the user runs `taxilane clean` without `--yes` and a candidate is open in Herdr
- **THEN** the output includes `would close Herdr workspace of <path>` for it

### Requirement: Delete the branch of worktrees removed from Herdr
For Herdr's `worktree.removed` event, `taxilane hook herdr` SHALL read the removed worktree's `data.worktree.path` and `data.worktree.branch`, find its repository from `data.workspace.worktree.repo_root` or else from the Taxilane project whose worktrees folder contains the path, and, when that repository has a Taxilane project, delete the branch only if it is merged into the project's main branch, keeping it otherwise.

#### Scenario: Merged branch
- **WHEN** Herdr removes a worktree of a repository with a Taxilane project and its branch is merged into the main branch
- **THEN** the branch is deleted and the command exits with code 0

#### Scenario: Unmerged branch
- **WHEN** the removed worktree's branch has commits that aren't merged into the main branch, even if it is merged into its upstream
- **THEN** the branch is kept, a note saying so goes to standard error, and the command exits with code 0

#### Scenario: Repository without a Taxilane project
- **WHEN** the removed worktree's repository has no Taxilane project
- **THEN** no branch is deleted and the command exits with code 0

#### Scenario: Detached worktree
- **WHEN** the event has no `data.worktree.branch`
- **THEN** nothing is deleted and the command exits with code 0

#### Scenario: Repository can't be found
- **WHEN** the event has no `data.workspace.worktree.repo_root` and no Taxilane project's worktrees folder contains the path
- **THEN** a note goes to standard error and the command exits with code 0

#### Scenario: Missing path
- **WHEN** the `worktree.removed` event has no `data.worktree.path`
- **THEN** the command prints an error on standard error and exits with code 2

#### Scenario: Removal started from Taxilane
- **WHEN** Taxilane removes a worktree and closes its Herdr workspace
- **THEN** Herdr emits no `worktree.removed` event and the hook doesn't run

### Requirement: Focus the worktree's agent in Herdr
When Herdr reports an agent in a worktree, the worktree's "Open in Herdr" action SHALL focus that agent's pane instead of opening or focusing the workspace, and SHALL NOT type anything into it.

#### Scenario: Agent pane focused
- **WHEN** Herdr reports a blocked `claude` agent in a worktree and the user activates "Open in Herdr"
- **THEN** Herdr focuses that agent's pane

### Requirement: Reading Herdr's agents doesn't slow the list
Reading agents from Herdr SHALL run at most once per check for all projects, SHALL run nothing when Herdr isn't installed, and after a failed read SHALL wait at least 30 seconds before trying again. A failed or slow read SHALL NOT delay showing the rest of the worktrees' state.

#### Scenario: Server stopped
- **WHEN** Herdr's server isn't running during several consecutive checks
- **THEN** Taxilane runs `herdr` at most once every 30 seconds and shows agents without states meanwhile

### Requirement: Open a worktree in Herdr from the command line
`taxilane open <target> --herdr`, or `taxilane open <target>` without a runner flag when Herdr is the runner in use, SHALL open the worktree in Herdr with the same workspace, environment and agent command as the desktop app's "Open in Herdr", SHALL reuse an existing workspace as that action does (focusing a live agent, or starting one in the workspace's idle pane or in a new pane when there's none).

#### Scenario: Worktree with an environment
- **WHEN** the user runs `taxilane open TASK-123 --herdr` and the repository declares `env`
- **THEN** the workspace's shell has every variable `taxilane env` prints for that worktree and the agent command runs with them

#### Scenario: Herdr in use without a flag
- **WHEN** Herdr is the runner in use and the user runs `taxilane open TASK-123`
- **THEN** the worktree opens in Herdr as with `taxilane open TASK-123 --herdr`

#### Scenario: Herdr not installed
- **WHEN** the `herdr` command can't be found
- **THEN** the error says Herdr isn't installed, names herdr.dev, and the command exits with code 1

#### Scenario: Workspace left without an agent
- **WHEN** the user runs `taxilane new TASK-123`, then `taxilane open TASK-123 --herdr`, quits the agent inside its pane, and runs `taxilane open TASK-123 --herdr` again
- **THEN** the second run starts the agent again in that same pane, the workspace still has a single pane, and the output names that pane

### Requirement: Verify the agent started in Herdr
Every time Taxilane types an agent launch command into a Herdr pane, it SHALL wait up to 10 seconds for Herdr to report an agent status other than `unknown` in that pane. When the time runs out, the open SHALL fail with an error naming the pane and the agent command, and the pane SHALL be left open. When the pane's recent output says the current directory no longer exists, the error SHALL say the pane's shell lost its folder and suggest running `cd` to it.

#### Scenario: Agent detected
- **WHEN** a fresh open types `claude` into pane `w1:p1` and Herdr reports `idle` for it two seconds later
- **THEN** the open succeeds

#### Scenario: Agent never detected
- **WHEN** Herdr still reports `unknown` for the pane 10 seconds after the command was typed
- **THEN** the open fails with an error saying the agent didn't start in that pane, naming the command, and the pane stays open

#### Scenario: Already open with an agent
- **WHEN** the open only focuses a live agent
- **THEN** nothing is typed and nothing is waited for

#### Scenario: Shell lost its folder
- **WHEN** the agent isn't detected in time and the pane's recent output contains "The current directory no longer exists"
- **THEN** the error says the shell of that pane lost the worktree's folder and suggests `cd '<worktree>'`, in the command line and, in English and Spanish, in the desktop app

### Requirement: Report the Herdr outcome in the desktop app
The desktop app SHALL tell apart, after "Open in Herdr", that the worktree was opened with its agent, that its agent was started in its already open workspace, and that its live agent was focused, in English and Spanish, and SHALL show an agent that didn't start as an error naming the pane and the command.

#### Scenario: Agent started in an open workspace
- **WHEN** "Open in Herdr" starts the agent in the worktree's already open workspace
- **THEN** the confirmation says the agent was started in the existing workspace, not that it was already open

#### Scenario: Agent didn't start
- **WHEN** Herdr doesn't detect the agent in time
- **THEN** the worktree shows the error with the pane and the command as technical details

### Requirement: Start the agent in the open workspace's idle pane
When the worktree's open Herdr workspace has no live agent and a single pane, in the worktree, whose shell Herdr reports at its prompt with no other process in the foreground, the "Open in Herdr" action SHALL run the agent launch command in that pane.

#### Scenario: Idle pane reused
- **WHEN** the user opens in Herdr a worktree Herdr already has open with a single pane in the worktree, after quitting the agent that ran in it, and that pane's shell is back at its prompt
- **THEN** no workspace or pane is created and the agent launch command runs in that pane

### Requirement: Add a pane to the open workspace
When the worktree's open Herdr workspace has no live agent and no idle pane to reuse, the "Open in Herdr" action SHALL add a pane to that workspace in the worktree, with the same environment and agent launch command as a fresh open.

#### Scenario: Program in the foreground
- **WHEN** the workspace's only pane has no live agent but runs a program in the foreground, e.g. a dev server
- **THEN** a new pane opens in that workspace in the worktree with every variable `taxilane env` prints for it, the agent launch command runs in the new pane, and the existing pane is kept

#### Scenario: Two or more panes
- **WHEN** the workspace has two or more panes and none has a live agent
- **THEN** a new pane opens in that workspace in the worktree with every variable `taxilane env` prints for it, the agent launch command runs in the new pane, and the existing panes are kept

#### Scenario: Only pane in another folder
- **WHEN** the workspace's only pane has no live agent and its shell is in a folder other than the worktree
- **THEN** a new pane opens in that workspace in the worktree with the worktree's environment and runs the agent launch command, and the existing pane is kept

#### Scenario: Pane processes unknown
- **WHEN** Herdr can't report what runs in the workspace's only pane, e.g. because its version lacks that information
- **THEN** a new pane opens in that workspace as when the pane runs a program, and the open doesn't fail because of it

### Requirement: Close Herdr's shells that lock a worktree's folder
When Git can't complete a removal because the worktree's folder is locked by a process (for example, on Windows, a shell Herdr has open in it), Taxilane SHALL close the worktree's Herdr workspace and every Herdr pane whose directory is inside the worktree, and retry the removal once. It SHALL NOT close anything for any other failure.

#### Scenario: Locked by Herdr's shells
- **WHEN** removing a worktree that Herdr has open fails because the folder can't be deleted (permission denied, busy or used by another process)
- **THEN** its Herdr workspace is closed, the removal is retried once and succeeds, and the workspace isn't closed a second time

#### Scenario: Pane of another workspace inside the worktree
- **WHEN** the removal is blocked by the folder being locked and a Herdr pane outside the worktree's workspace, such as one in the repository's workspace, has its directory inside the worktree
- **THEN** that pane is closed individually before the retry and the other panes of its workspace stay open

#### Scenario: Failure other than a locked folder
- **WHEN** the removal fails for a reason other than a locked folder
- **THEN** no Herdr workspace or pane is closed

### Requirement: Report why opening in Herdr failed
`taxilane open --herdr`, and `taxilane open` when Herdr is the runner in use, SHALL report on standard error, with exit code 1, that Herdr isn't installed, that its command failed, or that the agent didn't start.

#### Scenario: Not installed
- **WHEN** the `herdr` command can't be found
- **THEN** the error says Herdr isn't installed, names herdr.dev, and the command exits with code 1

#### Scenario: Herdr's command fails
- **WHEN** the `herdr` command that opens the workspace exits with an error
- **THEN** the error says Herdr's command failed and the command exits with code 1

#### Scenario: Agent didn't start
- **WHEN** the workspace opens but the agent doesn't start in it
- **THEN** the error says the agent didn't start and the command exits with code 1

### Requirement: Change into the folder before starting the agent
Every agent launch command Taxilane types into a Herdr pane SHALL first change into the folder the agent is opened for, by its absolute path, quoted for the pane's shell, and SHALL run the agent only if that succeeds: `cd -- '<folder>' && <command>` on macOS and Linux, and `Set-Location -LiteralPath '<folder>' -ErrorAction Stop; <command>` on Windows. This SHALL apply to worktrees, group members and the multirepo agent, from the command line and the desktop app.

#### Scenario: Shell whose folder was remounted
- **WHEN** the worktree's idle pane was created before the volume holding the worktrees was mounted again, and the user runs `taxilane open TASK-123 --herdr`
- **THEN** the command typed into the pane is `cd -- '<worktree>' && claude -n <name>`, the shell finds the worktree again and the agent starts

#### Scenario: Path with spaces and quotes
- **WHEN** the worktree's path is `/home/dev/projects/it's a TASK-123`
- **THEN** the typed command starts with `cd -- '/home/dev/projects/it'\''s a TASK-123' && ` on macOS and Linux, and with `Set-Location -LiteralPath '/home/dev/projects/it''s a TASK-123' -ErrorAction Stop; ` on Windows

### Requirement: Replace a pane whose shell lost its folder
Before reusing the worktree's idle pane, Taxilane SHALL read its shell's current directory from `herdr pane process-info`. When Herdr lists the shell without one, or in a folder other than the worktree, Taxilane SHALL add a pane in the worktree as when the pane runs a program, close the stale pane and run the agent in the new pane. When Herdr doesn't list the shell's process, it SHALL reuse the pane as before.

#### Scenario: Shell without a current directory
- **WHEN** Herdr lists the idle pane's shell without `cwd`, e.g. because the worktree's folder was deleted and recreated at the same path
- **THEN** a new pane opens in that workspace in the worktree with every variable `taxilane env` prints for it, the stale pane is closed and the agent launch command runs in the new pane

#### Scenario: Shell in another folder
- **WHEN** Herdr lists the idle pane's shell with a `cwd` other than the worktree
- **THEN** a new pane opens in the worktree, the stale pane is closed and the agent launch command runs in the new pane

#### Scenario: Shell process not listed
- **WHEN** Herdr's process information doesn't list the pane's shell among its foreground processes
- **THEN** the agent launch command runs in that pane and no pane is created or closed

### Requirement: Open another agent session in Herdr from the command line
`taxilane open <target> --herdr --new` SHALL start another agent session for the target instead of focusing a live one. When Herdr already has the target's workspace open, it SHALL create a new focused tab in that workspace, in the target's folder and with every variable `taxilane env` prints for it, and start the agent there, keeping the existing tabs and panes. Otherwise it SHALL open the workspace as without `--new`.

#### Scenario: Workspace open with a live agent
- **WHEN** Herdr has the worktree of TASK-123 open with a live agent in pane `w1:p1` and the user runs `taxilane open TASK-123 --herdr --new`
- **THEN** a new tab opens in that workspace in the worktree's folder with the worktree's environment, the agent launch command runs in its pane, pane `w1:p1` keeps its agent, and the output names the new pane

#### Scenario: Workspace not open
- **WHEN** Herdr doesn't have the worktree of TASK-123 open and the user runs `taxilane open TASK-123 --herdr --new`
- **THEN** the worktree opens in Herdr as with `taxilane open TASK-123 --herdr`

#### Scenario: Main checkout
- **WHEN** Herdr has the repository's main checkout open with a live agent and the user runs `taxilane open <main checkout path> --herdr --new`
- **THEN** a new tab opens in that workspace in the main checkout and the agent starts in it

#### Scenario: Another agent
- **WHEN** the user runs `taxilane open TASK-123 --herdr --new --agent codex` and the project declares an agent named Codex
- **THEN** the new tab runs Codex's launch command

#### Scenario: Agent not detected in the new tab
- **WHEN** Herdr doesn't report the agent in the new tab's pane within 10 seconds
- **THEN** the command fails with exit code 1 naming that pane and the command, and the tab is left open

### Requirement: Report another Herdr session for messaging
`taxilane open --herdr --new` SHALL name the new session distinctly from live Claude sessions, appending `-2`, `-3`… when a live session already has the name it would give, and SHALL report the new pane and the session name, on its line and in `--json` (`"herdr": "started-agent"`, `pane_id`, `agent`, `session_name`).

#### Scenario: Second Claude session in the main checkout
- **WHEN** a live Claude session named `main-repo` runs in the main checkout's workspace and the user runs `taxilane open <main checkout path> --herdr --new --json`
- **THEN** the agent command runs with `-n main-repo-2` and the JSON has `"herdr": "started-agent"`, the new tab's `pane_id` and `"session_name": "main-repo-2"`

### Requirement: Another session only for a single target
`taxilane open --new` SHALL be refused with a usage error (exit code 2) in a multirepo folder, both for a group and for the multirepo agent, and SHALL open nothing.

#### Scenario: Group target
- **WHEN** the user runs `taxilane open TASK-123 --herdr --new` in a multirepo folder
- **THEN** the command fails with a usage error saying `--new` opens a single repository's checkout, and opens nothing

### Requirement: The plugin manifest describes the Taxilane it ships with
The Herdr plugin manifest's `version` SHALL be the Taxilane version it ships with, as a plain `X.Y.Z` version, and its `description` SHALL name only what `taxilane hook herdr` does to the worktrees Herdr creates and removes.

#### Scenario: Version in step with Taxilane
- **WHEN** Taxilane `1.3.0` is released
- **THEN** the manifest on the default branch declares `version = "1.3.0"`

#### Scenario: Description without promises
- **WHEN** the plugin card shows the manifest's description
- **THEN** it lists only what the hook provides: local files, secrets, reserved ports, environment file, a Docker Compose project of the worktree's own and capped build daemons on creation, and deleting the merged branch on removal

### Requirement: Claude's state shown in Herdr's agent sidebar
For each Claude Code session whose hooks run in a Herdr pane, Taxilane SHALL report to that pane, as Herdr display-only metadata, the label of the state the hooks recorded, in the app's language: the visible agent name `claude · <label>` and the same label for every Herdr state label. The labels SHALL be the ones the desktop app shows for each state. A turn that ended while a background shell Claude started still runs, or while the shells can't be listed, SHALL show as in background.

#### Scenario: Blocked agent shows that it needs you
- **WHEN** Claude Code's `Notification` hook fires for a permission prompt in Herdr pane `w1:p1` and the app's language is English
- **THEN** Taxilane reports to pane `w1:p1` the visible agent name `claude · needs you` and the state label `needs you` for `idle`, `working`, `blocked`, `done` and `unknown`

#### Scenario: Turn ended with a background shell running
- **WHEN** Claude Code's `Stop` hook fires in a Herdr pane while a background shell that Claude started is still running
- **THEN** the label Taxilane reports for that pane is `in background`, whatever Herdr's own state for the pane is

#### Scenario: Turn ended
- **WHEN** Claude Code's `Stop` hook fires in a Herdr pane without a background shell or subagent running, and Herdr shows the pane as `idle` because it was viewed
- **THEN** the label Taxilane reports for that pane is `done`

#### Scenario: Labels follow the app's language
- **WHEN** the app's language is Spanish and the agent's turn ended
- **THEN** the visible agent name is `claude · terminado` and its state label is `terminado`

### Requirement: A working agent shows Herdr's own state
When the hooks record that the agent is working, Taxilane SHALL clear the visible agent name it reported and set each Herdr state label to that state's label in the app's language, so Herdr's own name and state show, translated, including when the turn is interrupted, which fires no hook.

#### Scenario: Prompt submitted, then interrupted
- **WHEN** Claude Code's `UserPromptSubmit` hook fires in a Herdr pane where Taxilane reported `claude · done`, and the user later interrupts the turn
- **THEN** Herdr shows its own agent name and, with the app in Spanish, its own state as `trabajando` and then `inactivo`

### Requirement: Herdr's sidebar colours Taxilane's states
The first time the background report runs, Taxilane SHALL add to the `config.toml` Herdr reads a sidebar layout that shows the `state_text` token coloured by Taxilane's labels in every language, and reload Herdr's config. It SHALL do it once per user, SHALL NOT touch a config that already lays out the sidebar, and SHALL restore the file when Herdr doesn't apply the layout cleanly.

#### Scenario: Update without configuring anything
- **WHEN** a user whose Herdr config doesn't mention the sidebar updates Taxilane and a Claude session reports its first state
- **THEN** Herdr's config gains the coloured layout, Herdr reloads it, and the sidebar shows `te necesita` in amber, `terminado` in green and `en segundo plano` in blue

#### Scenario: Which config Herdr reads
- **WHEN** the first state is reported
- **THEN** the layout goes to the file in `HERDR_CONFIG_PATH`, else `$XDG_CONFIG_HOME/herdr/`, else `%APPDATA%\herdr\` on Windows, else `~/.config/herdr/`

#### Scenario: Config under XDG_CONFIG_HOME
- **WHEN** `XDG_CONFIG_HOME` is set and the first state is reported
- **THEN** the layout is added to `$XDG_CONFIG_HOME/herdr/config.toml` and no other `config.toml` is created

#### Scenario: The user removed the layout
- **WHEN** Taxilane added the layout once and the user deleted it
- **THEN** Taxilane doesn't add it again

#### Scenario: Own sidebar layout
- **WHEN** Herdr's config already has a `[ui.sidebar.agents]` section
- **THEN** Taxilane leaves the config unchanged

#### Scenario: Herdr rejects the layout
- **WHEN** Herdr applies the config as it was but answers the reload with the layout with diagnostics or without applying it
- **THEN** Taxilane restores the config as it was and doesn't try again

### Requirement: Herdr metadata is display-only
Taxilane's report SHALL only change presentation: it SHALL NOT report an agent lifecycle state, take lifecycle authority over the pane or change Herdr's waits and notifications. Everything it reports SHALL apply only while Herdr detects Claude in the pane.

#### Scenario: Agent exits from its pane
- **WHEN** Taxilane reported `claude · done` to a pane and the `claude` process exits, leaving the shell
- **THEN** Herdr no longer shows the reported agent name or state labels for that pane

### Requirement: The agent-state hook reports to its Herdr pane
When `taxilane hook agent-state` runs inside a Herdr pane (`HERDR_ENV=1` and `HERDR_PANE_ID` set) for a session in a worktree of a repository, Taxilane SHALL start, in the background and without delaying the hook, the report of the state the hook recorded to that pane, and for `SessionEnd` the clear of what it reported there. It SHALL report nothing when the hook's Claude process was started by another Claude process, which inherited the pane.

#### Scenario: Stop event inside Herdr with the desktop app closed
- **WHEN** Claude Code fires `Stop` in Herdr pane `w1:p1`, in a worktree of a repository, and the desktop app isn't running
- **THEN** the hook returns at once and, in the background, Taxilane reports `claude · done` to pane `w1:p1`

#### Scenario: Two sessions in one worktree
- **WHEN** two Claude sessions run in the same worktree in Herdr panes `w1:p1` and `w1:p2`, and the one in `w1:p2` stops while the other is blocked
- **THEN** the hook reports `claude · done` to pane `w1:p2` and leaves pane `w1:p1` alone

#### Scenario: Session ends
- **WHEN** Claude Code fires `SessionEnd` in Herdr pane `w1:p1`
- **THEN** Taxilane clears the visible agent name and the state labels it reported to pane `w1:p1`

#### Scenario: Nested Claude session
- **WHEN** the agent in pane `w1:p1` runs `claude -p` from a tool call and that session's hooks fire
- **THEN** Taxilane reports nothing to pane `w1:p1` for them

#### Scenario: Hook outside Herdr
- **WHEN** the hook runs without `HERDR_ENV=1` or without `HERDR_PANE_ID`, or in a multirepo folder or outside a repository
- **THEN** Taxilane starts no Herdr report

### Requirement: The report follows the session's pane
Taxilane SHALL send each report to the pane where Herdr shows the hook's Claude session, and to `HERDR_PANE_ID` when Herdr doesn't show it, unless Herdr shows another Claude session in that pane, in which case it SHALL report nothing.

#### Scenario: Pane moved to another workspace
- **WHEN** the user moved the pane of a Claude session from `w1:p1` to another workspace, where it is `w2:p3`, and the session stops
- **THEN** Taxilane reports `claude · done` to pane `w2:p3`

#### Scenario: The pane shows another session
- **WHEN** a hook fires for a session Herdr doesn't show, and the pane in its `HERDR_PANE_ID` shows another Claude session
- **THEN** Taxilane reports nothing to that pane

### Requirement: A new session starts clean
When Claude Code's `SessionStart` hook runs inside a Herdr pane for a session that starts, Taxilane SHALL start, in the background, the clear of what it reported to that pane, so a label an earlier session left doesn't show on the new one. A `source` of `compact` continues a live session, and Taxilane SHALL leave the pane as it is. Any other `source` (`startup`, `resume`, `clear`, `fork`, an unknown one) or none SHALL count as a session that starts.

#### Scenario: Claude started again in a pane
- **WHEN** a session crashed in pane `w1:p1` leaving `claude · done`, and the user starts `claude` there again
- **THEN** Taxilane clears the pane when the new session starts

#### Scenario: Conversation cleared
- **WHEN** a session shows `claude · done` in pane `w1:p1` and the user runs `/clear`, so `SessionStart` arrives with `source` `clear`
- **THEN** Taxilane clears the pane

#### Scenario: Conversation compacted
- **WHEN** an agent works in pane `w1:p1` and its conversation is compacted, so `SessionStart` arrives with `source` `compact`
- **THEN** Taxilane starts no clear and the pane keeps what it showed

### Requirement: Transitions without a hook are followed
After reporting `needs you` or `in background`, the background report SHALL watch the pane every 5 seconds for at most 12 hours, and stop once the pane shows something else than what it reported. After `needs you`, it SHALL go back to Herdr's own state, as for a working agent, once Herdr shows the agent neither blocked nor, before Herdr saw it blocked, working. After `in background`, with no subagent left running, it SHALL report `done` once a process listing shows the background shells ended.

#### Scenario: Permission granted
- **WHEN** Taxilane reported `claude · needs you` to a pane, Herdr saw the agent blocked, and the user answers the permission prompt, so Herdr sees it working
- **THEN** within about 5 seconds Taxilane goes back to Herdr's own name and state, which shows working

#### Scenario: Prompt dismissed
- **WHEN** Taxilane reported `claude · needs you` to a pane and the user presses Esc, so Herdr shows the agent idle
- **THEN** within about 5 seconds Taxilane goes back to Herdr's own name and state, which shows idle

#### Scenario: Dialog Herdr doesn't see as blocked
- **WHEN** Taxilane reported `claude · needs you` for a notification that isn't a permission prompt while Herdr still shows the agent working
- **THEN** the label stays until Herdr shows a change or a later hook event reports

#### Scenario: Background shell finishes
- **WHEN** Taxilane reported `claude · in background` to a pane and Claude's background shell finishes
- **THEN** Taxilane reports `claude · done` to that pane within about 5 seconds

#### Scenario: Process listing fails
- **WHEN** listing the processes fails while Taxilane watches a pane in background
- **THEN** the label stays `in background` and the next listing decides

#### Scenario: A later hook takes over
- **WHEN** a later hook event reports another state to the pane, or the agent exits, while a report is being watched
- **THEN** the earlier watch stops and reports nothing

### Requirement: Stale Herdr reports are dropped
Each report and clear Taxilane sends to a Herdr pane SHALL carry a sequence Herdr uses to drop older reports from Taxilane: the time Taxilane's hook started handling the event, taken before any other work of the hook, plus one for the state a watch reports after it.

#### Scenario: A slow report arrives after the session ended
- **WHEN** the background report for a `Stop` reaches Herdr after the clear for the `SessionEnd` that followed it
- **THEN** Herdr ignores the report and the pane stays cleared

#### Scenario: A slow hook of an older event
- **WHEN** the hook of a `Stop` takes 5 seconds, and 2 seconds in a `UserPromptSubmit` arrives whose hook reports at once
- **THEN** the report of the `Stop` carries a lower sequence than the one of the `UserPromptSubmit`, and Herdr keeps the agent working

### Requirement: Herdr reporting failures are silent
When Herdr isn't installed, its server isn't running, it rejects the metadata report (for example a Herdr version without `pane report-metadata`) or doesn't answer within 5 seconds, Taxilane SHALL skip the report without an error, message or non-zero exit code, and the hook SHALL behave as before.

#### Scenario: Herdr not running
- **WHEN** the hook's background report tries to report while Herdr's server isn't running
- **THEN** nothing is reported, no error is shown and the background process exits with code 0

### Requirement: Open in Herdr without taking the focus
`taxilane open <target> --no-focus`, when it opens in Herdr, SHALL open the worktree and start its agent as without the option, but SHALL leave Herdr's focus in the pane that had it, from the start of the command to its end. This SHALL hold when the workspace is new, when it's open without a live agent, when it's open with one, and with `--new`. Without `--no-focus` the command SHALL take the focus as before.

#### Scenario: Worktree not open
- **WHEN** the person's focus is in pane `w1:p1` and an agent runs `taxilane open TASK-123 --herdr --no-focus` on a worktree Herdr doesn't have open
- **THEN** the workspace opens with the worktree's environment, the agent starts in it, the output says `opened` with its pane, and the focus is still in `w1:p1`

#### Scenario: Open without an agent
- **WHEN** Herdr has the worktree open without a live agent and the user runs `taxilane open TASK-123 --herdr --no-focus`
- **THEN** the agent starts in the workspace's idle pane, or in a new pane when there's none to reuse, and the focus doesn't move

#### Scenario: Another session
- **WHEN** Herdr has the worktree open with a live agent and the user runs `taxilane open TASK-123 --herdr --new --no-focus`
- **THEN** a new tab opens in that workspace, the agent starts in it, and the focus doesn't move

#### Scenario: Herdr in use without a runner flag
- **WHEN** Herdr is the runner in use and the user runs `taxilane open TASK-123 --no-focus`
- **THEN** the worktree opens in Herdr as with `taxilane open TASK-123 --herdr --no-focus`

#### Scenario: Without the option
- **WHEN** the user runs `taxilane open TASK-123 --herdr`
- **THEN** the focus goes to the worktree's agent, as before

### Requirement: Report a live agent left without the focus
When the worktree's open workspace has a live agent, `taxilane open --herdr --no-focus` without `--new` SHALL focus nothing, type nothing and create nothing. It SHALL report the pane, the agent and the session name it would have focused, with the outcome `already-open` in `--json` and a line that says the agent is already running, and SHALL exit with code 0.

#### Scenario: Live agent
- **WHEN** Herdr has the worktree open with a live agent in pane `w1:p3` and the user runs `taxilane open TASK-123 --herdr --no-focus --json`
- **THEN** the output has `"herdr": "already-open"` and `"pane_id": "w1:p3"`, and the focus doesn't move

#### Scenario: Live agent with the focus wanted
- **WHEN** the same worktree is opened with `taxilane open TASK-123 --herdr --json`
- **THEN** pane `w1:p3` is focused and the output has `"herdr": "focused"`

### Requirement: Never type into the person's pane without the focus
With `--no-focus`, Taxilane SHALL NOT run the agent command in a pane that has Herdr's focus, nor close it. When the workspace's idle pane is the one with the focus, it SHALL add a pane to that workspace in the worktree, with the worktree's environment, and start the agent there.

#### Scenario: The person is in the idle pane
- **WHEN** the worktree's workspace has a single idle pane, that pane has the focus, and an agent runs `taxilane open TASK-123 --herdr --no-focus` from another pane
- **THEN** a new pane opens in the workspace with the agent, nothing is typed into the focused pane, and it keeps the focus

#### Scenario: The person is elsewhere
- **WHEN** the workspace's single idle pane doesn't have the focus
- **THEN** the agent starts in that pane and no pane is created

### Requirement: The sidebar colours never damage Herdr's config
When adding the sidebar layout, Taxilane SHALL keep a linked config a link, SHALL leave alone a config it can't read or write, SHALL detect a config it can't write before asking Herdr to reload and record it once in the diagnostics log, and SHALL try again at a later report, without leaving the layout in the config, when Herdr doesn't answer the reload.

#### Scenario: Linked config
- **WHEN** Herdr's `config.toml` is a symbolic link into a dotfiles repository
- **THEN** the layout is added to the file in that repository and `config.toml` is still a link to it

#### Scenario: Herdr doesn't answer the reload
- **WHEN** the reload command fails or times out
- **THEN** the config ends as it was, and Taxilane tries again at the next report

#### Scenario: Config edited meanwhile
- **WHEN** the user saves a change to the config while the layout waits for a reload that ends up failing
- **THEN** Taxilane removes only its layout and the user's change stays

#### Scenario: Interrupted report
- **WHEN** the config holds Taxilane's layout because an earlier report was interrupted before it finished
- **THEN** the next report keeps the layout if Herdr applies it and removes it if Herdr rejects it

#### Scenario: Another session reports meanwhile
- **WHEN** a second session reports while the layout is waiting for a reload that ends up failing
- **THEN** Taxilane still tries again at the next report

#### Scenario: Config that can't be read
- **WHEN** Herdr's `config.toml` exists but can't be read, or is a link whose target is gone
- **THEN** Taxilane leaves it as it is

#### Scenario: Config that can't be written
- **WHEN** Herdr's `config.toml` can be read but not written, such as a link to a file managed by Nix, and several states are reported
- **THEN** Taxilane leaves it as it is, records it once in the diagnostics log and doesn't ask Herdr to reload in any of the reports

#### Scenario: Config that becomes writable
- **WHEN** a config Taxilane recorded as impossible to write can be written at a later report
- **THEN** that report adds the layout

#### Scenario: Write that fails for a moment
- **WHEN** the config can be written but the write fails, such as a file held open by an editor
- **THEN** Taxilane leaves it as it is and tries again at the next report

### Requirement: A resolved permission prompt stops needing you
After reporting `needs you` for a permission prompt, the background report SHALL also go back to Herdr's own state, as for a working agent, once Herdr shows the agent working in two consecutive checks, even if Herdr never showed it blocked. A failed read of Herdr SHALL NOT count as a check. For any other notification, working before blocked SHALL NOT end the label.

#### Scenario: Prompt resolved between two checks
- **WHEN** Taxilane reported `claude · needs you` for a permission prompt that was resolved before any check saw the agent blocked, and Herdr shows it working in two consecutive checks
- **THEN** Taxilane goes back to Herdr's own name and state, about 10 seconds after the report

#### Scenario: Herdr is late to see the prompt
- **WHEN** Taxilane reported `claude · needs you` for a permission prompt, and Herdr shows the agent working in one check and blocked in the next
- **THEN** the label stays until the prompt is answered or dismissed

#### Scenario: Question dialog while Herdr says working
- **WHEN** Taxilane reported `claude · needs you` for a notification that isn't a permission prompt, and Herdr keeps showing the agent working
- **THEN** the label stays

### Requirement: A turn waiting for a subagent is in background
When Claude Code's `Stop` hook lists a running subagent among its background tasks, Taxilane SHALL report `in background` to the session's pane. It SHALL report `done` only once the background shells ended and Herdr showed the agent idle or done in two consecutive checks. An idle notification SHALL NOT replace `in background`. When the hook lists no background tasks or doesn't say, only the background shells SHALL decide.

#### Scenario: Turn ends with a subagent running
- **WHEN** a Claude turn ends while a subagent it started runs in the background, with no background shell
- **THEN** Taxilane reports `claude · in background`, and the label stays while Herdr shows the agent working

#### Scenario: Subagent reports back
- **WHEN** the subagent finishes and Claude starts a turn with its report
- **THEN** the hook of that turn takes over and the pane shows Herdr's own working state

#### Scenario: Subagent stopped without a new turn
- **WHEN** the user stops the subagent, no turn follows and Herdr shows the agent idle in two consecutive checks
- **THEN** Taxilane reports `claude · done`

#### Scenario: Shell ends before the subagent
- **WHEN** a turn ended with a background shell and a subagent, the shell ends and Herdr still shows the agent working
- **THEN** the label stays `in background`

#### Scenario: Idle notification while the subagent runs
- **WHEN** a pane shows `claude · in background` and Claude Code notifies that the session is idle
- **THEN** the label stays `in background`

#### Scenario: Claude Code without the list
- **WHEN** the `Stop` hook's input has no background tasks
- **THEN** Taxilane reports `in background` or `done` from the background shells, as before

### Requirement: An unrelated error doesn't cost the sidebar colours
Taxilane SHALL give its sidebar layout up for good only when Herdr doesn't reject the config without it. When Herdr rejects the config for another reason, Taxilane SHALL leave it without the layout and try again at a later report.

#### Scenario: Config Herdr already rejects
- **WHEN** Herdr rejects the config for an unrelated error before Taxilane adds the layout
- **THEN** Taxilane leaves the config as it is, and adds the layout at the first report after the user fixes the error

#### Scenario: Unrelated error during the trial
- **WHEN** Herdr rejects the config with the layout and still rejects it once Taxilane removed the layout
- **THEN** Taxilane doesn't give the colours up, and adds the layout at the first report after the user fixes the error

### Requirement: Reading Herdr's tab titles doesn't slow the list
The desktop app SHALL read the titles of Herdr's tabs at most once per check, and only when a place with several agents has one in Herdr. After a failed read it SHALL keep the titles it knew and wait at least 30 seconds before trying again. The command line SHALL NOT read them.

#### Scenario: One session per worktree
- **WHEN** Herdr reports agents in five worktrees, one in each
- **THEN** the app doesn't ask Herdr for its tabs

#### Scenario: Tabs can't be read
- **WHEN** reading the tabs fails while two Claude sessions run in a worktree
- **THEN** both are shown with their states and their Claude session names, and the tabs aren't asked for again for 30 seconds

#### Scenario: Renamed tab
- **WHEN** the user renames a session's tab in Herdr
- **THEN** its line shows the new title after the next check

### Requirement: A newer report takes over the watch
When a report of a session starts a watch while an earlier report of the same session is still watching its pane, the earlier watch SHALL stop within about 5 seconds and report nothing, also when both reports show the same state and when the pane moved in between. For a session Herdr doesn't name, the pane stands for it. Only the newest watch SHALL go on listing processes and SHALL report the state that follows.

#### Scenario: A second Stop with the shell still running
- **WHEN** a `Stop` reported `claude · in background` to a pane, and another `Stop` of the same session arrives while the background shell still runs
- **THEN** the second report shows `claude · in background` with its own sequence, the first watch stops, and once the shell finishes Taxilane reports `claude · done` once, with the second report's sequence plus one

#### Scenario: The pane moved between two Stops
- **WHEN** a `Stop` reported `claude · in background` to pane `w1:p1`, the pane is moved and becomes `w2:p1`, and another `Stop` of the same session arrives while the shell still runs
- **THEN** the first watch stops and only the second one reports `claude · done` to `w2:p1`

#### Scenario: The watch file can't be read or written
- **WHEN** Taxilane can't read or write the file that names the newest watch of a session
- **THEN** each watch goes on as if no newer one existed, and the hook reports as before

### Requirement: The Claude Code process is recognised by its executable
Taxilane SHALL take a process for Claude Code when its executable is named `claude` or `claude.exe`, or when it is a file of a folder `versions` inside a folder `claude`, which is how Claude Code's native installation is reported on Linux (`~/.local/share/claude/versions/<version>`). The same rule SHALL decide which process a hook's session belongs to, whether a hook runs nested in another Claude Code session, and whether a registered Claude session is still alive.

#### Scenario: Native installation on Linux
- **WHEN** a hook runs under a Claude Code process whose executable reads `/home/dev/.local/share/claude/versions/2.1.50`
- **THEN** Taxilane finds that process as the session's, so its background shells are followed and `in background` is shown while they run

#### Scenario: Windows executable
- **WHEN** a hook runs under a process whose executable is `C:\Users\dev\.local\bin\claude.exe`
- **THEN** Taxilane finds that process as the session's

#### Scenario: Another program
- **WHEN** a hook runs under a shell started by `/usr/bin/zsh` with no Claude Code process above it
- **THEN** Taxilane finds no Claude Code process and reports without one

### Requirement: A turn whose shells can't be listed is done
When listing the processes fails as a turn ends with no subagent running, Taxilane SHALL report `done`, since nothing says a background shell runs. A listing that fails later, while a pane is watched in background, SHALL keep the label, as before.

#### Scenario: No process listing on the machine
- **WHEN** a `Stop` arrives on a machine where the processes can't be listed, such as Windows
- **THEN** Taxilane reports `claude · done` and starts no watch

### Requirement: A failed Herdr command hides the environment's values
When a Herdr command that passes a worktree's environment fails, Taxilane SHALL report it with every variable shown as its name followed by `=<hidden>` and SHALL remove the variables' values from the explanation of the failure, whatever the values look like and whatever the kind of failure. The values SHALL NOT reach the error's message, its technical details, the diagnostics log, the diagnostic report or the command line's output.

#### Scenario: The command can't start
- **WHEN** the system refuses to start the command that splits a pane with `DATABASE_URL=postgres://app:made-up-password@db.example.test:5432/app`
- **THEN** the error's command shows `--env DATABASE_URL=<hidden>` and neither the error nor the diagnostic report contains any part of the value

#### Scenario: The command times out
- **WHEN** the command that creates a tab with `API_TOKEN=made-up-token-value-1234` doesn't answer in time
- **THEN** the error says the command didn't finish in time, shows `--env API_TOKEN=<hidden>` and doesn't contain `made-up-token-value-1234`

#### Scenario: Herdr repeats a value in its answer
- **WHEN** Herdr exits with an error whose message quotes `API_TOKEN=made-up-token-value-1234`
- **THEN** the error's explanation shows `API_TOKEN=<hidden>` in its place

#### Scenario: Unexpected answer
- **WHEN** Herdr answers the command that splits a pane without the new pane's id
- **THEN** the error's command shows the variables' names with `<hidden>` instead of their values

#### Scenario: A value is part of a path or a name Herdr mentions
- **WHEN** Herdr exits with an error whose message is `Couldn't read /srv/private/config: no workspace for main-repo` and the environment holds a variable whose value is `/` and another whose value is `-`
- **THEN** the error's explanation is `Couldn't read <hidden>: no workspace for <hidden>`, without any piece of the path or of the name

#### Scenario: Another option's value reads like the environment option
- **WHEN** the command that creates a workspace labelled `--env` fails
- **THEN** the error's command shows `--label --env` and the argument after it unchanged

#### Scenario: Failure printed by the command line
- **WHEN** `taxilane open TASK-123 --herdr` fails because Herdr's command timed out
- **THEN** the message on standard error names the variables but none of their values

#### Scenario: Command without environment
- **WHEN** a Herdr command that passes no environment fails
- **THEN** the error keeps the command and Herdr's explanation as they were
