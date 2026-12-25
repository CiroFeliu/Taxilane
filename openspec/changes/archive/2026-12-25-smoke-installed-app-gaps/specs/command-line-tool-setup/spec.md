# Spec Delta

## MODIFIED Requirements

### Requirement: Install the command-line tool from the app
The app SHALL offer an "Install command-line tool" action whenever the tool is missing, or installed but broken because its target no longer exists or, on Windows, its shell script is missing. The installed command SHALL run with the app's own bundled runtime, so it needs no Java and no download, and it SHALL work for the `.dmg`, `.msi`, winget and `.deb` installs.

#### Scenario: macOS or Linux
- **WHEN** the user activates the action
- **THEN** `taxilane` is created as a symbolic link to the app's launcher in a user-writable folder already on `PATH` or, if none is, in `~/.local/bin`, and the app reports the folder

#### Scenario: Windows
- **WHEN** the user activates the action
- **THEN** a `taxilane.cmd` and a `taxilane` shell script that run the app's bundled runtime are created in a folder of the user's profile, that folder is added to the user's `PATH` without administrator rights, and the app says that open terminals and Claude Code must be restarted

#### Scenario: Git Bash on Windows
- **WHEN** a new Git Bash session, such as the one Claude Code runs its hooks in, runs `taxilane` after the app installed it
- **THEN** the command runs with the app's bundled runtime

#### Scenario: Incomplete Windows launcher
- **WHEN** only one of the app's `taxilane.cmd` and shell script is in place, or they run different installs
- **THEN** the tool reads as broken, the hooks can't use it, and installing it again writes both

#### Scenario: Someone else's taxilane.cmd
- **WHEN** a `taxilane.cmd` that the app didn't write is in the folder
- **THEN** nothing is written and the app names that file

#### Scenario: The user replaces the app's taxilane.cmd
- **WHEN** the user writes their own `taxilane.cmd` over the one the app installed
- **THEN** the command reads as theirs, not as broken, and its folder stays on the `PATH`

#### Scenario: The user's own shell script on Windows
- **WHEN** a `taxilane` shell script that the app didn't write is in the folder
- **THEN** the app writes `taxilane.cmd`, keeps that script, and never removes it

#### Scenario: Run twice
- **WHEN** the user activates the action when the tool is already installed by the app
- **THEN** the existing launcher is replaced by one pointing at the running app and nothing is duplicated, and `PATH` doesn't gain a second entry

#### Scenario: Not a packaged install
- **WHEN** the app runs from a development build with no installed launcher
- **THEN** the action isn't offered, and the app shows manual steps for the operating system instead

### Requirement: Remove the command-line tool
The app SHALL offer to remove what it installed, and SHALL remove only the launcher it created and the `PATH` entry it added.

#### Scenario: Removal
- **WHEN** the user removes a launcher the app installed
- **THEN** the launcher and its `PATH` entry are deleted and a `taxilane` from another install method is left untouched

#### Scenario: Removal on Windows
- **WHEN** the user removes the command the app installed on Windows
- **THEN** the `taxilane.cmd` and the shell script it wrote and the `PATH` entry are gone
