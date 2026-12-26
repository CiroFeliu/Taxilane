# hot-reload-mcp-launcher Specification

## Purpose

Runs a worktree's Compose Hot Reload MCP server as a plain Java process instead of through a Gradle task that never ends, so agent sessions don't keep a Gradle daemon busy for their whole life.

## Requirements

### Requirement: Prepare the MCP server's launch
`taxilane mcp hot-reload [<module>]`, run from a worktree, SHALL prepare the launch of that worktree's Compose Hot Reload MCP server and print two lines: the path of the Java executable and the path of a Java argument file holding the rest of the launch (properties, classpath and main class). It SHALL NOT start the server and SHALL exit once it has printed them.

#### Scenario: Launch prepared
- **WHEN** `taxilane mcp hot-reload :desktopApp` runs in a worktree whose module applies Compose Hot Reload
- **THEN** it prints the Java executable's path and the argument file's path, one per line, and exits with status 0

#### Scenario: Argument file runs the server
- **WHEN** the printed Java executable is run with `@<argument file>`
- **THEN** the worktree's Hot Reload MCP server starts and talks over its standard input and output

### Requirement: MCP server without a Gradle daemon
A repository that declares the MCP server as the headless app guide says SHALL get a server that runs as a Java process whose parent is the agent, with no Gradle daemon busy and no Taxilane or shell process left alive on its behalf.

#### Scenario: Agent session loads the MCP
- **WHEN** an agent session in a worktree loads the MCP server declared as the guide says and its launch can be prepared
- **THEN** the server is a Java process whose parent is the agent and no Gradle daemon becomes busy or held for it

#### Scenario: Several sessions open
- **WHEN** four agent sessions in four worktrees have the MCP server loaded and no build runs
- **THEN** `taxilane pool status` reports 0 busy and 0 held Gradle daemons

### Requirement: Drive the worktree's own app
The server started from the prepared launch SHALL connect only to the app of the worktree it was prepared for, as the Gradle task does, and SHALL offer the same tools (semantic tree, click, type, scroll, screenshot).

#### Scenario: Two worktrees with their apps running
- **WHEN** the apps of worktrees `task-1` and `task-2` run headless and the agent of `task-1` asks the MCP for the semantic tree
- **THEN** it gets the tree of `task-1`'s app

### Requirement: Default module
When no module is given, the command SHALL use the module of the repository's `desktop-app` provider. A module written without its leading colon (`desktopApp`) SHALL be read as the project path `:desktopApp`. Without a module and without that provider, it SHALL fail with an error that says to pass a module or declare the provider.

#### Scenario: Provider declared
- **WHEN** `.taxilane.json` declares the `desktop-app` provider with module `:desktopApp` and the command runs without a module
- **THEN** it prepares the launch of `:desktopApp`

#### Scenario: Nothing to go by
- **WHEN** the command runs without a module in a repository without the provider
- **THEN** it fails with an error naming both ways to fix it and prints nothing to standard output

### Requirement: Read the launch once per worktree
The first time the command runs in a worktree, it SHALL read the launch from the module's Hot Reload MCP task through Gradle without running that task, and keep it in the module's build directory. Later runs SHALL print the kept launch without invoking Gradle.

#### Scenario: First run
- **WHEN** the command runs in a worktree with no kept launch
- **THEN** Gradle is invoked once to read the launch and the launch is kept

#### Scenario: Second run
- **WHEN** the command runs again in the same worktree and nothing changed
- **THEN** it prints the kept launch without invoking Gradle

### Requirement: Refresh a stale launch
The command SHALL read the launch again when any of the repository's Gradle build files, its version catalogs, its Gradle wrapper properties or its build logic files (those of `buildSrc` and the included builds, leaving out their build outputs) was changed, added or deleted after the launch was kept, or when the kept Java executable or a file of the kept classpath no longer exists.

#### Scenario: Plugin version bumped
- **WHEN** the version catalog changed after the launch was kept
- **THEN** the launch is read again before it is printed

#### Scenario: Plugin version bumped in a convention plugin
- **WHEN** a source file of `buildSrc` or of an included build was changed, added or deleted after the launch was kept
- **THEN** the launch is read again before it is printed

#### Scenario: Build logic compiled
- **WHEN** only the build outputs of `buildSrc` or of an included build changed after the launch was kept
- **THEN** the kept launch is printed without invoking Gradle

#### Scenario: Gradle cache cleaned
- **WHEN** a jar named in the kept classpath was deleted
- **THEN** the launch is read again before it is printed

### Requirement: Fail without output when the launch can't be read
When the launch can't be read (the module has no Hot Reload MCP task, Gradle fails, or its result can't be understood), the command SHALL exit with a non-zero status, write the reason to standard error and print nothing to standard output, so the declaration falls back to the Gradle task.

#### Scenario: Plugin without the task
- **WHEN** the module applies no Compose Hot Reload plugin
- **THEN** the command exits with a non-zero status, standard error says the module has no Hot Reload MCP task, and standard output is empty

### Requirement: Repository declaration
The headless app guide and Taxilane's own `.mcp.json` SHALL declare the MCP server through a shell command that runs `taxilane mcp hot-reload`, replaces itself with the printed Java executable and argument file, and runs the module's Gradle task instead when the command fails or `taxilane` isn't installed.

#### Scenario: Launch can be prepared
- **WHEN** a repository copies the guide's `.mcp.json` entry and the launch can be prepared
- **THEN** the MCP server runs from the prepared launch, as a Java process

#### Scenario: Launch can't be prepared
- **WHEN** a repository copies the guide's `.mcp.json` entry and the command fails
- **THEN** the MCP server runs through the module's Gradle task, as before this change

### Requirement: Refresh a launch of another origin
The kept launch SHALL record the version of Taxilane and the way it read the launch from Gradle, and the command SHALL read the launch again when either differs. A kept launch without that record SHALL count as stale, not as an error.

#### Scenario: Taxilane updated
- **WHEN** the launch was kept by another version of Taxilane
- **THEN** the launch is read again before it is printed

#### Scenario: Launch kept without a record
- **WHEN** the kept launch was written by a version that recorded no origin, or was left by an interrupted run
- **THEN** the launch is read again and the command exits with status 0

### Requirement: Argument file follows the kept launch
The printed argument file SHALL always correspond to the kept launch. When it is missing or differs from it, the command SHALL write it again from the kept launch, without invoking Gradle.

#### Scenario: Argument file older than the launch
- **WHEN** the argument file holds an earlier launch than the kept one
- **THEN** the command writes it again from the kept launch before printing its path

#### Scenario: Argument file deleted
- **WHEN** the argument file was deleted and the kept launch is current
- **THEN** the command writes it again without invoking Gradle
