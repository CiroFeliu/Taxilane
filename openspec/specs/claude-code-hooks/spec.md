# claude-code-hooks Specification

## Purpose
Lets the user set up every Taxilane hook for Claude Code with one action, keep them current across versions and remove them, without editing settings files by hand.

## Requirements

### Requirement: Install the hooks
`taxilane hooks install` SHALL add Taxilane's hooks for `WorktreeCreate`, `WorktreeRemove`, `SessionStart`, `UserPromptSubmit`, `Notification`, `Stop`, `SessionEnd` and `PreToolUse` to Claude Code's user settings file, creating it when missing. It SHALL keep every other setting and hook, show what it will add, and ask before writing unless `--yes` is given.

#### Scenario: Settings with other hooks
- **WHEN** the user settings already have a `Stop` hook running `say done` and the user confirms
- **THEN** the file keeps `say done` and the other settings, and gains Taxilane's hooks

#### Scenario: No settings file
- **WHEN** Claude Code's user settings file doesn't exist and the user runs `taxilane hooks install --yes`
- **THEN** the file is created with Taxilane's hooks

#### Scenario: Declined
- **WHEN** the user answers no to the confirmation
- **THEN** nothing is written and the command exits with code 0

#### Scenario: Desktop turn hook filtered
- **WHEN** the user runs `taxilane hooks install --yes`
- **THEN** the `PreToolUse` event has an entry that runs `taxilane hook desktop-turn` for the `Bash` tool, only when the command matches `*computer *`

#### Scenario: Desktop turn hook for Claude's computer use
- **WHEN** the user runs `taxilane hooks install --yes`
- **THEN** the `PreToolUse` event has a second entry that runs `taxilane hook desktop-turn`, whose matcher selects `mcp__computer-use__left_click` and `mcp__remote-devices__computer_type` and not `mcp__computer-use__screenshot`

### Requirement: Installing is idempotent and updates old hooks
A hook SHALL be recognized as Taxilane's when its command starts with `taxilane hook `, or with `shogun hook ` for hooks installed under the ShogunAi name. Installing again SHALL NOT duplicate them, and SHALL replace Taxilane hooks that differ from the current version's, in their command, their tool matcher or their filter, ShogunAi hooks included, and add the ones missing.

#### Scenario: Installed twice
- **WHEN** the user runs `taxilane hooks install --yes` twice
- **THEN** each Taxilane hook appears once

#### Scenario: Older installation
- **WHEN** the settings have Taxilane's `SessionStart` hook from an older version but no `Stop` hook
- **THEN** installing adds the `Stop` hook and leaves a single `SessionStart` hook

#### Scenario: Installation without the desktop turn hook
- **WHEN** the settings have every Taxilane hook of the previous version and no `PreToolUse` hook
- **THEN** `taxilane hooks status` says they are outdated naming `PreToolUse`, and installing adds it

#### Scenario: Filter changed by hand
- **WHEN** Taxilane's `PreToolUse` hook has no filter
- **THEN** the hooks read as outdated and installing restores the filter, keeping a single `PreToolUse` hook from Taxilane

#### Scenario: Hooks installed under ShogunAi
- **WHEN** the settings have every hook with commands starting with `shogun hook `
- **THEN** `taxilane hooks status` says they are outdated, and installing replaces each with its `taxilane hook` command, leaving no `shogun hook` command and no duplicate

#### Scenario: Uninstalling hooks from ShogunAi
- **WHEN** the settings have hooks with commands starting with `shogun hook ` and the user runs `taxilane hooks uninstall --yes`
- **THEN** those hooks are removed too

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

### Requirement: Invalid settings are never overwritten
When the target settings file isn't valid JSON, installing and uninstalling SHALL NOT write it, and SHALL report the file and the problem with exit code 1.

#### Scenario: Broken JSON
- **WHEN** the user settings file has a syntax error
- **THEN** `taxilane hooks install --yes` prints the file's path and the error on standard error, exits with 1 and the file is unchanged

### Requirement: Uninstall the hooks
`taxilane hooks uninstall` SHALL remove every Taxilane hook from the target settings file, keeping everything else, and remove an event's entry when it becomes empty.

#### Scenario: Uninstall
- **WHEN** the settings have Taxilane's hooks and a user `Stop` hook, and the user runs `taxilane hooks uninstall --yes`
- **THEN** only the user `Stop` hook remains

### Requirement: Check the hooks
`taxilane hooks status` SHALL say, for the user settings and for the settings of the working tree it runs in (the `.claude/settings.json` at its top level, a linked worktree's own file inside a linked worktree), whether Taxilane's hooks are installed, outdated or missing, listing the missing or outdated events. Outside a repository it SHALL report the user settings only. `--json` SHALL print the same as a JSON document.

#### Scenario: Missing event
- **WHEN** the user settings have every Taxilane hook but `Notification`
- **THEN** the status says the user settings are outdated and names `Notification`

#### Scenario: Status from a linked worktree
- **WHEN** the main checkout's settings have Taxilane's hooks, the linked worktree's have none, and the user runs `taxilane hooks status` inside the linked worktree
- **THEN** the project scope names the worktree's `.claude/settings.json` and says it is missing

### Requirement: Hooks in the desktop app
The app's Settings SHALL show whether the hooks are installed, outdated or missing in the user settings, with a prominent "Install" or "Update" action that shows what will change and writes it after confirmation, and a "Remove" action when they are installed. Next to that action it SHALL show whether the command-line tool is available, which the hooks need, with the action to install it. "Install" and "Update" SHALL be disabled while the tool is missing, saying why.

#### Scenario: Install from Settings
- **WHEN** the tool is available, the hooks are missing and the user activates "Install" and confirms
- **THEN** the hooks are written to the user settings and the section shows them as installed

#### Scenario: Outdated after an upgrade
- **WHEN** the app was upgraded and its hooks include an event the installed ones lack
- **THEN** Settings shows the hooks as outdated with an "Update" action

#### Scenario: Tool missing
- **WHEN** the tool is missing
- **THEN** Settings shows "Install" disabled, states that the hooks need the command-line tool and offers "Install command-line tool"

#### Scenario: Tool installed first
- **WHEN** the user installs the command-line tool from Settings
- **THEN** "Install" for the hooks becomes enabled without restarting the app

#### Scenario: Tool installed but not on PATH yet
- **WHEN** the app installed the tool but its folder isn't on `PATH` for the running processes
- **THEN** "Install" stays disabled and the section says to restart the terminal or Claude Code after the change

### Requirement: Suggest the hooks once
When the worktree view shows a Claude agent without a known state and the user settings lack the agent state hooks, the app SHALL show a prominent notice suggesting to install them, with a primary "Install" action and "Dismiss". When the command-line tool is missing, the notice SHALL name it as a prerequisite and its action SHALL install the tool first. The notice SHALL NOT be shown until the tool's status is read. Dismissing it SHALL be remembered across restarts.

#### Scenario: Dismissed
- **WHEN** the user dismisses the notice and restarts the app
- **THEN** the notice isn't shown again, and Settings still offers the installation

#### Scenario: Notice with the tool missing
- **WHEN** the notice is shown and the command-line tool is missing
- **THEN** it says the hooks need the command-line tool and its primary action installs the tool before the hooks

#### Scenario: Notice while the tool is being checked
- **WHEN** the hooks are missing and the tool's status hasn't answered yet
- **THEN** the notice isn't shown until it answers

### Requirement: Agent activity renews the device lease
When a hook reports that a worktree's agent is working, the system SHALL renew the worktree's leases on the emulator and the simulator it holds. Hooks reporting any other state SHALL NOT renew them, and a worktree that holds no device SHALL be left unchanged.

#### Scenario: Prompt submitted
- **WHEN** the `UserPromptSubmit` hook fires in a worktree that holds an emulator
- **THEN** the emulator's lease is renewed

#### Scenario: Agent stops
- **WHEN** the `Stop` hook fires
- **THEN** the leases are not renewed and run out at their current expiry

#### Scenario: No device held
- **WHEN** the `UserPromptSubmit` hook fires in a worktree that holds no emulator or simulator
- **THEN** nothing is acquired or recorded

### Requirement: Several Taxilane hooks for one event
When Taxilane installs more than one hook for an event, installing, checking and uninstalling SHALL treat each of them on its own, by its command, tool matcher and filter: a missing one SHALL be added, a different one replaced, and none duplicated.

#### Scenario: Previous version's PreToolUse hook
- **WHEN** the settings have only the `Bash` desktop-turn hook from the previous version
- **THEN** `taxilane hooks status` says the hooks are outdated naming `PreToolUse`, and installing adds the computer-use hook and keeps a single `Bash` one

#### Scenario: Installed twice
- **WHEN** the user runs `taxilane hooks install --yes` twice
- **THEN** `PreToolUse` has exactly two Taxilane hooks

#### Scenario: Uninstall
- **WHEN** the user runs `taxilane hooks uninstall --yes`
- **THEN** both Taxilane `PreToolUse` hooks are removed and the other hooks of the event are kept

### Requirement: Install the desktop-turn hooks
`taxilane hooks install` SHALL give the `PreToolUse` event two hooks that run `taxilane hook desktop-turn`: one only for shell commands that mention `computer`, and one only for the computer-use tools that act on the desktop.

#### Scenario: Shell hook
- **WHEN** the user runs `taxilane hooks install --yes`
- **THEN** the `PreToolUse` event has an entry that runs `taxilane hook desktop-turn` for the `Bash` tool, only when the command matches `*computer *`

#### Scenario: Computer-use hook
- **WHEN** the user runs `taxilane hooks install --yes`
- **THEN** the `PreToolUse` event has a second entry that runs `taxilane hook desktop-turn`, whose matcher selects `mcp__computer-use__left_click` and `mcp__remote-devices__computer_type` and not `mcp__computer-use__screenshot`

### Requirement: Install the build-turn hooks
`taxilane hooks install` SHALL give the `PreToolUse` event hooks that run `taxilane hook build-turn` for the `Bash` tool, only for commands that mention `gradle`, `mvn`, `xcodebuild` or `swift `, so other shell commands don't start `taxilane`.

#### Scenario: Install
- **WHEN** the user runs `taxilane hooks install --yes`
- **THEN** the `PreToolUse` event has entries that run `taxilane hook build-turn` for the `Bash` tool, with the conditions `Bash(*gradle*)`, `Bash(*mvn*)`, `Bash(*xcodebuild*)` and `Bash(*swift *)`

#### Scenario: Update from the previous version
- **WHEN** the settings have every Taxilane hook of the previous version and the user runs `taxilane hooks status`
- **THEN** the hooks are reported as outdated, and `taxilane hooks install --yes` adds the build-turn hooks and keeps the desktop-turn ones

### Requirement: Writing keeps the settings' formatting
Whenever the system writes a Claude Code settings file to install, uninstall or migrate hooks, every setting and every hook event it doesn't change SHALL keep its exact text, and the events it adds or changes SHALL be written with the indentation the file already uses. The file's final newline, or its absence, SHALL be kept. A file that doesn't exist yet SHALL be written with two-space indentation and a final newline.

#### Scenario: Four-space settings
- **WHEN** a repository's `.claude/settings.json` is indented with four spaces, has a `permissions` block written on one line and ShogunAi hooks, and the user runs `taxilane migrate --yes`
- **THEN** the `permissions` line is unchanged, and the only changed lines are the hook entries the migration renamed or added, indented with four spaces

#### Scenario: Installing one missing event
- **WHEN** the settings have every Taxilane hook but `Notification` and the user runs `taxilane hooks install --yes`
- **THEN** the diff of the file only adds the `Notification` entry

### Requirement: Each status in Settings is shown when it's read
Settings SHALL show the hooks' status as soon as it is read, without waiting for the command-line tool's. Until the tool's status is first read, the section SHALL say that the tool is being checked, and "Install" and "Update" for the hooks SHALL be disabled.

#### Scenario: Tool status answers slowly
- **WHEN** the hooks are missing and the tool's status hasn't answered yet
- **THEN** Settings shows the hooks as missing with "Install" disabled, says that the command-line tool is being checked, and doesn't ask to install the tool

#### Scenario: Tool status arrives
- **WHEN** the tool's status answers that the tool is available after the hooks were shown as missing
- **THEN** the section shows the tool as available and "Install" becomes enabled

#### Scenario: Removing while the tool is being checked
- **WHEN** the hooks are installed and the tool's status hasn't answered yet
- **THEN** "Remove" is enabled

#### Scenario: Reading again
- **WHEN** Settings is opened again after both statuses were read
- **THEN** the last statuses read stay shown until the new ones arrive

#### Scenario: Tool status can't be read
- **WHEN** reading the tool's status fails, for example because PowerShell times out
- **THEN** Settings stays open with the hooks' status, shows the error with an action to try again, and keeps the tool's last status if there was one

### Requirement: Suggest repairing the command the installed hooks run
When Taxilane's hooks are in the user settings, current or outdated, and the command-line tool the app installed is broken or incomplete with no other the hooks can run, the app SHALL show a notice saying that the hooks can't run, with the action that repairs the tool and "Dismiss", in place of the one that suggests installing the hooks. It SHALL NOT depend on the agents detected, on their state, nor on the user having dismissed that other notice.

#### Scenario: Updated on Windows from a version without the shell script
- **WHEN** the hooks and the app's `taxilane.cmd` are installed without the `taxilane` shell script and the app starts with no agent detected
- **THEN** the notice offers to repair the tool, without an "Install" action for the hooks

#### Scenario: Agent with a known state
- **WHEN** the installed hooks can't run and Herdr reports the state of every Claude agent
- **THEN** the notice offers to repair the tool

#### Scenario: Installation notice dismissed earlier
- **WHEN** the user once dismissed the notice that suggests installing the hooks, installed them later, and the tool is now incomplete
- **THEN** the notice offers to repair the tool

#### Scenario: Outdated hooks
- **WHEN** the settings have hooks from an earlier version of Taxilane and the tool is incomplete
- **THEN** the notice offers to repair the tool

#### Scenario: No hooks
- **WHEN** the tool is broken and the user settings have none of Taxilane's hooks
- **THEN** the repair notice isn't shown

#### Scenario: Another command on the PATH
- **WHEN** the app's command is incomplete and the hooks find another `taxilane` they can run on the `PATH`
- **THEN** the repair notice isn't shown, and Settings still offers the repair

#### Scenario: Repaired
- **WHEN** the user repairs the tool from the notice
- **THEN** the notice goes away

### Requirement: Dismiss the repair suggestion on its own
Dismissing the notice that suggests repairing the tool SHALL be remembered across restarts until the tool no longer needs repair, and SHALL NOT dismiss the notice that suggests installing the hooks.

#### Scenario: Dismissed
- **WHEN** the user dismisses the repair notice and restarts the app with the tool still incomplete
- **THEN** the notice isn't shown, and Settings still offers the repair

#### Scenario: Broken again after a repair
- **WHEN** the user dismissed the repair notice, the tool was repaired later and a new failure breaks it
- **THEN** the notice offers to repair it again

### Requirement: The SessionEnd hook has time to finish
`taxilane hooks install` SHALL write Taxilane's `SessionEnd` hook with a time limit of 10 seconds, so Claude Code doesn't cancel it after its default of 1.5 seconds. A `SessionEnd` hook of Taxilane's without a time limit, or with a shorter one, SHALL read as outdated, and installing SHALL give it the 10 seconds, keeping the hook's other fields. A longer time limit SHALL be kept: the hook reads as installed, and installing keeps that limit when it rewrites the hook for another reason.

#### Scenario: Install
- **WHEN** the user runs `taxilane hooks install --yes`
- **THEN** the `SessionEnd` entry that runs `taxilane hook agent-state` has `"timeout": 10`

#### Scenario: Installed by an earlier version
- **WHEN** the settings have every Taxilane hook and the `SessionEnd` one has no time limit
- **THEN** `taxilane hooks status` says the hooks are outdated naming `SessionEnd`, and installing adds the time limit, leaving a single `SessionEnd` hook from Taxilane and the other events unchanged

#### Scenario: Hook with other fields set by hand
- **WHEN** Taxilane's `SessionEnd` hook has `"shell": "powershell"` and no time limit, and the user runs `taxilane hooks install --yes`
- **THEN** the hook keeps `"shell": "powershell"` and gains `"timeout": 10`

#### Scenario: Shorter time limit
- **WHEN** Taxilane's `SessionEnd` hook has `"timeout": 5`
- **THEN** the hooks read as outdated and installing sets it to 10

#### Scenario: Longer time limit set by hand
- **WHEN** Taxilane's `SessionEnd` hook has `"timeout": 30`
- **THEN** the hooks read as installed and installing writes nothing

#### Scenario: Longer time limit on a hook from ShogunAi
- **WHEN** the `SessionEnd` hook runs `shogun hook agent-state` with `"timeout": 30` and the user runs `taxilane hooks install --yes`
- **THEN** the hook runs `taxilane hook agent-state` and keeps `"timeout": 30`

#### Scenario: Time limit on another hook
- **WHEN** the user gave Taxilane's `Stop` hook a time limit by hand
- **THEN** the hooks read as installed and installing writes nothing
