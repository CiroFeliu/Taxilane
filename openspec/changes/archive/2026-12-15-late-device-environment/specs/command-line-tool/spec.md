## MODIFIED Requirements

### Requirement: Deliver the environment through Claude Code's SessionStart hook
`taxilane hook session-start` SHALL read the hook's JSON from standard input and, inside a Git repository, print the short workflow rules of `taxilane guide` that apply to that location. In a group worktree it SHALL also add the group's context, and in a multirepo folder it SHALL print the multirepo's context. Anywhere else outside a Git repository it SHALL write and print nothing and exit with code 0.

#### Scenario: Session in a worktree
- **WHEN** Claude Code starts a session in a worktree of a registered, approved project whose `PORT` resolves to 20001
- **THEN** `export PORT='20001'` is appended to `$CLAUDE_ENV_FILE`, the context says this worktree's environment has `PORT` without showing `20001`, and it includes the rule not to change the worktree's branch

#### Scenario: No environment file variable
- **WHEN** `CLAUDE_ENV_FILE` isn't set
- **THEN** only the context is printed and the command exits with code 0

#### Scenario: Repository without environment
- **WHEN** the repository declares no `env`, no provider that adds variables and no custom pool
- **THEN** nothing is written to `$CLAUDE_ENV_FILE`, the context has the workflow rules but no variables line, and the command exits with code 0

#### Scenario: Device provider without a device yet
- **WHEN** the repository declares the emulator provider and no `env`, and the worktree holds no emulator when the session starts
- **THEN** `$CLAUDE_ENV_FILE` gets the line that keeps the device variables current, no `export` line, and the context has no variables line

#### Scenario: Main checkout
- **WHEN** Claude Code starts a session in the repository's main checkout
- **THEN** the context says to create a worktree with `taxilane new` for each change and not to change the checkout's branch

#### Scenario: Herdr not available
- **WHEN** Herdr isn't installed or its server isn't running
- **THEN** the context has no rule about `taxilane open --herdr` nor about messaging other sessions

#### Scenario: Short context
- **WHEN** a session starts in a worktree of a repository with every provider declared
- **THEN** the workflow rules in the context take at most ten lines and end with how to read the rest with `taxilane guide`

#### Scenario: Group worktree
- **WHEN** the `cwd` is inside a worktree of a group
- **THEN** the worktree's environment is delivered as for any worktree and the context also describes the group

#### Scenario: Multirepo folder
- **WHEN** the `cwd` is a multirepo folder
- **THEN** the multirepo's context is printed, nothing is written to `$CLAUDE_ENV_FILE`, and the command exits with code 0

#### Scenario: Not a repository
- **WHEN** the `cwd` isn't inside a Git repository and isn't a multirepo folder
- **THEN** nothing is written or printed and the command exits with code 0

#### Scenario: Invalid declaration
- **WHEN** `.taxilane.json` of a registered project can't be read
- **THEN** the error is printed on standard error and the command exits with code 1, without writing to `$CLAUDE_ENV_FILE`

#### Scenario: Repository not registered
- **WHEN** Claude Code starts a session in a cloned repository that isn't registered as a project and whose `.taxilane.json` declares `env`
- **THEN** nothing is written to `$CLAUDE_ENV_FILE`, no environment is resolved nor reserved, the context has only the workflow rules, and the command exits with code 0

#### Scenario: Variables awaiting approval
- **WHEN** a session starts in a worktree of a registered project that declares `PORT` and isn't approved
- **THEN** nothing about `PORT` is written to `$CLAUDE_ENV_FILE`, and the context names `PORT` as awaiting the user's approval with `taxilane trust`

## ADDED Requirements

### Requirement: Keep a session's device variables current
In a registered project whose repository declares the emulator or iOS simulator provider or a custom pool, `taxilane hook session-start` SHALL append to `$CLAUDE_ENV_FILE` a line that, before each shell command of the session, sets the variables that depend on an acquisition to the values the worktree holds at that moment and unsets those it no longer holds. They SHALL NOT be written as fixed `export` lines.

#### Scenario: Emulator acquired after the session started
- **WHEN** a session started in `TASK-2` while it held no emulator, and the agent then runs `taxilane emulator start`, which reserves console port 5556
- **THEN** the agent's next shell command sees `ANDROID_SERIAL=emulator-5556`

#### Scenario: Simulator acquired after the session started
- **WHEN** a session started in `TASK-2` while it held no simulator, and the agent then runs `taxilane simulator start`
- **THEN** the agent's next shell command sees `IOS_SIMULATOR_UDID` with the UDID of `TASK-2`'s simulator

#### Scenario: Device released by the pool
- **WHEN** `TASK-1`'s session sees `ANDROID_SERIAL=emulator-5554` and the pool releases `TASK-1`'s emulator for another worktree
- **THEN** the next shell command of `TASK-1`'s session has no `ANDROID_SERIAL`

#### Scenario: Physical device acquired later
- **WHEN** the repository declares the emulator provider and the agent of a running session runs `taxilane device acquire --android` and gets `R5CT10ABCDE`
- **THEN** its next shell command sees `TAXILANE_ANDROID_DEVICE_SERIAL=R5CT10ABCDE` and `SHOGUN_ANDROID_DEVICE_SERIAL=R5CT10ABCDE`

#### Scenario: Declared variable wins
- **WHEN** the repository is approved and its `env` sets `ANDROID_SERIAL` to `emulator-5600`, and the worktree acquires console port 5556 during the session
- **THEN** the session's shell commands keep seeing `ANDROID_SERIAL=emulator-5600`

#### Scenario: Other variables stay fixed
- **WHEN** the worktree's `PORT` resolves to 20001 and it holds an emulator when the session starts
- **THEN** `export PORT='20001'` is appended to `$CLAUDE_ENV_FILE` and `ANDROID_SERIAL` is delivered only through the line that keeps device variables current

### Requirement: Refresh device variables only when something changed
The line that keeps device variables current SHALL run `taxilane hook session-env <worktree>` only when the session has no values yet, or the worktree's reservations or the machine's physical device or custom pool leases changed, appeared or were removed since the last refresh; otherwise it SHALL only read the last values. When `taxilane` can't be run or fails, the shell command SHALL still run, with the last values.

#### Scenario: Nothing changed
- **WHEN** the worktree holds the same emulator and nobody acquired or released a device since the last refresh
- **THEN** the agent's shell command runs without running `taxilane`

#### Scenario: Last lease removed
- **WHEN** the worktree held the machine's only physical device lease and releasing it removed the lease file
- **THEN** the next shell command refreshes and no longer sees `TAXILANE_ANDROID_DEVICE_SERIAL`

#### Scenario: New session
- **WHEN** a session starts in a worktree where an earlier session left its last values
- **THEN** its first shell command refreshes instead of using them

#### Scenario: Taxilane not available
- **WHEN** `taxilane` isn't on the shell's `PATH` when a reservation changed
- **THEN** the agent's shell command runs normally, with the variables of the last refresh

### Requirement: Refresh a worktree's device variables
`taxilane hook session-env <worktree>` SHALL resolve the worktree's environment without reserving or creating anything and write, in the worktree's Git administrative directory, shell lines that unset the variables depending on an acquisition and export the current values of those names only, quoted so sourcing them never runs anything. It SHALL print nothing on standard output, and fail with one error line and code 1 when the environment can't be resolved.

#### Scenario: Refresh after an acquisition
- **WHEN** `TASK-2` holds console port 5556 and `taxilane hook session-env` runs for it
- **THEN** the written lines unset the device variables and export `ANDROID_SERIAL='emulator-5556'`, and nothing is reserved

#### Scenario: Simulator deleted outside Taxilane
- **WHEN** the worktree's recorded simulator was deleted in Xcode and `taxilane hook session-env` runs for it
- **THEN** the written lines don't export `IOS_SIMULATOR_UDID` and no simulator is created

#### Scenario: Working tree untouched
- **WHEN** `taxilane hook session-env` runs for a worktree
- **THEN** no file is created or changed in the worktree's folder

#### Scenario: Not a worktree
- **WHEN** the path isn't inside a Git repository
- **THEN** one error line is printed on standard error and the command exits with code 1
