# packaged-smoke-test Specification

## Purpose
Checks the installers a user downloads, installed on a clean machine of each operating system and started the way the desktop starts them, before a release is published, and keeps a manual rehearsal on a clean macOS account for what automation can't see.

## Requirements

### Requirement: Smoke-test mode of the packaged app
When the packaged app is started with `TAXILANE_SMOKE_TEST_REPORT` set to a file path, it SHALL open no window, run the smoke-test scenario with the same objects its interface uses, write a JSON report of every step to that file and exit with status 0 only when every step passed. Without that variable the app SHALL start as before.

#### Scenario: Every step passes
- **WHEN** the app is started with `TAXILANE_SMOKE_TEST_REPORT=<file>` and every step of the scenario succeeds
- **THEN** no window opens, `<file>` holds one entry per step marked as passed, and the process exits with status 0

#### Scenario: A step fails
- **WHEN** a step of the scenario fails, for example copying a local file into the new worktree
- **THEN** the report marks that step as failed with the error's message, the steps that depend on it as skipped, and the process exits with a non-zero status

#### Scenario: Normal start
- **WHEN** the app is started without `TAXILANE_SMOKE_TEST_REPORT`
- **THEN** it opens its window as before

#### Scenario: Command-line use
- **WHEN** the app's launcher is run with arguments, as the `taxilane` command
- **THEN** it runs the command as before, whether `TAXILANE_SMOKE_TEST_REPORT` is set or not

### Requirement: Smoke-test command and hooks steps
The scenario SHALL first read the command-line tool's state, install the command from the app when it isn't usable by the hooks and the app can install it, and install Claude Code's hooks in the user settings when the command is usable by them, as the interface's buttons do.

#### Scenario: Command found on the login shell's PATH
- **WHEN** the app is started with the minimal `PATH` and the folder it installs `taxilane` into is on the login shell's `PATH`
- **THEN** the report shows the command available in that folder and the hooks installed

#### Scenario: Command installed into a folder not on the PATH
- **WHEN** no writable folder on the login shell's `PATH` exists and the app installs `taxilane` into `~/.local/bin`
- **THEN** the report shows the command installed but not on the `PATH` with that folder, and the hooks step skipped as not offered

#### Scenario: Windows
- **WHEN** the scenario runs on Windows and the command is missing
- **THEN** the app installs its `taxilane.cmd`, the report shows that terminals need restarting, and the hooks are installed

### Requirement: Smoke-test tour step
The scenario SHALL then start the guided tour and continue it as a user would, record the step it reached and whether the command-line tool step was shown, and end the tour, removing its sample.

#### Scenario: Tour starts
- **WHEN** the command was installed in the previous steps
- **THEN** the report shows the tour reaching the step that opens its agent, and no tour project or folder is left

### Requirement: Smoke-test project and worktree steps
The scenario SHALL finally register the repository named by `TAXILANE_SMOKE_TEST_REPOSITORY` as a project with the local files named by `TAXILANE_SMOKE_TEST_LOCAL_FILES`, create a worktree in it, and check that each local file and each file the repository declares was copied with the base repository's contents.

#### Scenario: Local files copied
- **WHEN** the project lists `.env.local` as a local file and the repository's `.taxilane.json` declares another file to copy
- **THEN** the new worktree holds both with the base repository's contents, and the report lists them

#### Scenario: Missing repository
- **WHEN** `TAXILANE_SMOKE_TEST_REPOSITORY` is unset or names a folder that isn't a Git repository
- **THEN** the project and worktree steps fail naming the folder, and the process exits with a non-zero status

### Requirement: Packaged smoke test on every operating system
A smoke-test workflow SHALL install each installer on a fresh runner: the `.dmg` on macOS Apple Silicon and Intel, the `.msi` on Windows and the `.deb` on Linux. It SHALL start the installed app the way the desktop starts it, run the smoke-test mode, check its report against what that machine should show, then run `taxilane new` with the installed command from a new login shell and check the copied files.

#### Scenario: macOS opened from the Dock
- **WHEN** the `.dmg` is installed into `/Applications` and the app is opened with `open`, which gives it `launchd`'s minimal `PATH`
- **THEN** the report shows `taxilane` available in a Homebrew folder, the hooks installed, the tour started and the worktree's local files copied, and `taxilane new` from a login shell creates a worktree with the same files

#### Scenario: Windows started from the Start menu
- **WHEN** the `.msi` is installed silently and the app is started with the `PATH` the registry gives a new session
- **THEN** the report shows the command installed from the app and the hooks installed, and a new session's `PATH`, read again from the registry, runs `taxilane new` through the installed `taxilane.cmd`

#### Scenario: Linux without ~/.local/bin on the PATH
- **WHEN** the `.deb` is installed and the app is started as a new user whose `~/.local/bin` doesn't exist, with the session's default `PATH`
- **THEN** the first run shows the command installed into `~/.local/bin` but not on the `PATH`; after the app is started again, which reads the login shell's `PATH` anew, the command is available and the hooks are installed, and `taxilane new` from that user's login shell copies the local files

#### Scenario: Linux without a system menus folder
- **WHEN** the Linux job starts on a runner without `/etc/xdg/menus`
- **THEN** it installs the `.deb` without creating that folder and checks the package is fully installed; after the app's checks it removes the package and checks it's gone, then creates the menus folders as a desktop has them, installs the `.deb` again and checks the applications menu entry was added

#### Scenario: Linux runner with a menus folder
- **WHEN** the Linux job starts on a runner that already has `/etc/xdg/menus`
- **THEN** it fails before installing, saying the runner isn't the machine to test

#### Scenario: A check fails
- **WHEN** the report has a failed step, doesn't match what the machine should show, or a copied file is missing or differs
- **THEN** that operating system's job fails, naming the step or file, and uploads the report and the app's log

### Requirement: Release candidates are smoke tested
Every push to a `release/**` branch SHALL run the packaging and the smoke test on that commit, and they SHALL also be startable by hand, without creating a tag, a release or any package manifest.

#### Scenario: Push to a release branch
- **WHEN** a commit is pushed to `release/1.4.0`
- **THEN** the installers for version `1.4.0` are built and smoke tested on every operating system, and no tag or release is created

#### Scenario: Invalid release branch name
- **WHEN** a commit is pushed to `release/1.4`
- **THEN** the run fails before building, naming the expected format

### Requirement: Rehearsal on a clean macOS account
The repository SHALL keep, in `docs/process/` in English and Spanish, a script to rehearse before a demo on a macOS user account with no Taxilane settings, no Claude Code settings and none of the developer's instructions: installing the `.dmg`, opening the app from the Dock and going through the guided tour to its end, with what to check at each step and what to do with a failure. The release process SHALL NOT require it.

#### Scenario: Before a demo
- **WHEN** a demo is being prepared
- **THEN** the script says how to create the clean account, what to check at each step of the tour and how to remove the account afterwards

#### Scenario: Before a release
- **WHEN** `Tests` and `Release candidate` are green on the last commit of a release branch
- **THEN** the release process lets its pull request be merged without a manual rehearsal

### Requirement: Package manager manifests are smoke tested before publishing
The smoke-test workflow SHALL render the Homebrew Cask and the Scoop manifest for the release's version from the installers just built, with the same rendering the release uses to publish them, and install each one on a fresh runner before anything is published: the Cask on macOS Apple Silicon and Intel, the manifest on Windows.

#### Scenario: Cask installed and removed
- **WHEN** the Cask rendered for version `1.4.0` is installed with `brew install --cask` from a local tap, with the `.dmg` built for the runner's architecture in place of the release's download
- **THEN** the Cask's URL is the release's download URL for that `.dmg`, its checksum matches it, the app is in `/Applications`, `taxilane --version` from a new login shell prints `taxilane 1.4.0`, and after `brew uninstall --cask` neither the app nor the `taxilane` link remains

#### Scenario: Scoop manifest installed and removed
- **WHEN** the manifest rendered for version `1.4.0` is installed with `scoop install` from a local file, with the `.msi` just built in place of the release's download
- **THEN** the manifest's URL is the release's download URL for that `.msi`, its checksum matches it, the Start menu shortcut exists, `taxilane --version` from a new session prints `taxilane 1.4.0`, and after `scoop uninstall` neither the app, the shortcut nor the `taxilane` command remains

#### Scenario: A manifest doesn't match the installers
- **WHEN** the rendered Cask or manifest names a download the release won't publish, has a placeholder left, or its checksum doesn't match the installer
- **THEN** the job fails naming the mismatch, and the release isn't published

### Requirement: One rendering for the smoke test and the release
The release SHALL publish the Homebrew Cask and the Scoop manifest rendered by the same scripts the smoke test runs, and rendering SHALL fail when a checksum is missing or a placeholder is left in the result.

#### Scenario: Missing checksum
- **WHEN** a checksum for one of the installers is empty
- **THEN** rendering fails naming the missing checksum and nothing is written to the tap or the bucket

### Requirement: Background commands of the installed app are smoke tested
On every operating system, the smoke test SHALL run the installed `SessionStart` hook as inside a Herdr pane, with a stand-in `herdr` on the `PATH`, and fail unless it exits with code 0, prints the workflow rules on standard output and its background command reports to Herdr. It SHALL also fail when, after the hooks have run, the diagnostics log has a background command that couldn't start.

#### Scenario: Background command reaches Herdr
- **WHEN** the hook runs with a stand-in `herdr` that records its calls
- **THEN** the hook succeeds and, within 30 seconds, the stand-in has recorded the clear of that pane

#### Scenario: Runtime without what the background command needs
- **WHEN** the packaged app can't start its background command
- **THEN** that operating system's job fails, showing the hook's output and the diagnostics log

#### Scenario: Background failure in the log
- **WHEN** every hook succeeds and the diagnostics log has a `BACKGROUND_TASK` entry
- **THEN** that operating system's job fails, whether it is macOS, Linux or Windows

#### Scenario: Windows
- **WHEN** the hook runs on Windows, in Git Bash, with the `PATH` a new session reads from the registry
- **THEN** it exits with code 0, prints the workflow rules and the stand-in `herdr.exe` has recorded the clear of that pane

#### Scenario: Workflow rules on standard error
- **WHEN** the hook prints the workflow rules on standard error only
- **THEN** that operating system's job fails, because Claude Code wouldn't read them

### Requirement: Failures in the installed app leave a smoke check
The fix of a failure that shows only in the installed app SHALL add to the packaged smoke test a check that fails without the fix, on every operating system the failure affects. When the check can't be automated, the change's design SHALL say why.

#### Scenario: A bug the smoke test missed
- **WHEN** a bug found in the installed app is fixed and the smoke test had passed with it
- **THEN** the same change adds a check to `.github/smoke/` that fails on an app packaged without the fix and passes with it

### Requirement: The installed app opens its window
When the packaged app is started with `TAXILANE_SMOKE_TEST_WINDOW` set to a file path, it SHALL start as it does for a user, open its main window, write its version to that file once the window is showing and drawn, and quit. The smoke test SHALL start the installed app this way on every operating system and fail unless the file has the installer's version within 180 seconds, the process ends and the diagnostics log has no error.

#### Scenario: Window drawn
- **WHEN** the installed app is started with `TAXILANE_SMOKE_TEST_WINDOW=<file>` and its window opens
- **THEN** `<file>` holds the app's version and the process exits with status 0

#### Scenario: Window that never opens
- **WHEN** the installed app fails or hangs before drawing its window
- **THEN** that operating system's job fails and uploads the app's log

### Requirement: The installation check passes on the installed app
On every operating system, the smoke test SHALL run `taxilane doctor --json` with the installed command after the hooks are installed, and fail naming every check whose state is `failed`. Tools the runner doesn't have SHALL NOT fail it.

#### Scenario: A failed check
- **WHEN** `taxilane doctor --json` reports a check as `failed`
- **THEN** that operating system's job fails, naming the check

#### Scenario: Claude Code isn't on the runner
- **WHEN** the check of Claude Code reads `not_found` and no other check failed
- **THEN** the job goes on

### Requirement: The installed hooks run as Claude Code runs them
On every operating system, the smoke test SHALL read the commands of the `SessionStart`, `Notification` and `Stop` hooks from Claude Code's settings file and run them as inside a Herdr pane, with a stand-in `herdr`. It SHALL fail unless each one exits with code 0 and the stand-in records the pane's clear, then "needs you", then "done".

#### Scenario: Agent states reach Herdr
- **WHEN** the installed hooks receive a permission notification and then the end of a turn
- **THEN** the stand-in `herdr` has recorded the pane's "needs you" and "done" states, each within 30 seconds

#### Scenario: A hook whose command doesn't run
- **WHEN** a command written in the settings file can't run on that machine
- **THEN** that operating system's job fails, naming the hook

### Requirement: Uninstalling leaves nothing from an installer
After installing from the `.dmg`, the `.msi` or the `.deb`, the smoke test SHALL run `taxilane uninstall --yes` with the installed command and fail unless the hooks, the agents' guides, the Gradle init script, the command the app installed and `~/.taxilane` are gone, and on Windows the folder on the user's `PATH` too.

#### Scenario: Everything removed
- **WHEN** `taxilane uninstall --yes` runs after every item was installed
- **THEN** it exits with code 0, none of the items remain, and running it again finds nothing to remove

### Requirement: Workflow scripts are checked statically
The test suite SHALL run `shellcheck` on every shell script in `.github/` and fail on any finding. The Homebrew Cask job SHALL trust its local tap whenever Homebrew has the `trust` command.

#### Scenario: A finding in a script
- **WHEN** a pull request adds a script with a `shellcheck` finding
- **THEN** the `Static analysis` job fails, naming the file and the line

### Requirement: An updated Windows install is repaired
On Windows, the smoke test SHALL leave the installed command and hooks as version 1.4.1 left them, with that version's `taxilane.cmd` and without the shell script, and the notice that suggests installing the hooks dismissed, then start the installed app again. It SHALL fail unless the app reads the command as incomplete, suggests repairing it, repairs it and the hooks then run in Git Bash. The report of the smoke-test mode SHALL say whether the app suggested the repair when it started.

#### Scenario: Update from 1.4.1
- **WHEN** the installed app starts with the `taxilane.cmd` and the hooks of 1.4.1
- **THEN** the report shows the command read as incomplete, the repair suggested and the command usable afterwards, and the hooks installed in the settings run in Git Bash

#### Scenario: The repair isn't suggested
- **WHEN** the app reads the command as incomplete and doesn't suggest repairing it
- **THEN** the Windows job fails, naming the missing suggestion

### Requirement: The operating systems share the checks of the installed app
What the smoke test judges about the installed app's window, installation check, hooks and uninstall SHALL be written once and run by the macOS, Linux and Windows jobs. Only starting the app, running the installed command and what exists on a single system SHALL be written per system. Before uninstalling, every job SHALL fail unless the hooks, the agents' guides and the Gradle init script are installed.

#### Scenario: A check is added
- **WHEN** a check of the installed app is added to one of the shared scripts
- **THEN** the macOS, Linux and Windows jobs all run it

#### Scenario: An item isn't installed before uninstalling
- **WHEN** a job reaches the uninstall without the hooks in Claude Code's settings
- **THEN** that job fails, naming the missing item

### Requirement: The shared checks are tested on every pull request
The test suite SHALL run the shared checks on Linux, macOS and Windows with a stand-in `taxilane` and a home folder of their own, and fail when a check accepts a result it must refuse, refuses one it must accept, or isn't run by the smoke test of one of the three systems.

#### Scenario: A system stops running a shared check
- **WHEN** a pull request removes the hooks check from the Windows smoke test
- **THEN** the test suite fails, naming the check and the script

#### Scenario: A check stops looking at the diagnostics log
- **WHEN** a pull request makes the hooks check pass with a background failure in the diagnostics log
- **THEN** the test suite fails, naming that case
