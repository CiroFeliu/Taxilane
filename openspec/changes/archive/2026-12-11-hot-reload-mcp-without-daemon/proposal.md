# Proposal

Issue: #397 (https://github.com/CiroFeliu/Taxilane/issues/397)

## Why

The headless app guide tells repositories to declare Compose Hot Reload's MCP server as `./gradlew -q :desktopApp:hotMcpServer`.
That task is a `JavaExec` that never ends: the MCP server already runs in a small JVM of its own, and the Gradle daemon only waits and relays its standard input and output.
So every agent session keeps one Gradle daemon busy for its whole life.
On the maintainer's machine, five of six pooled daemons were held this way, one for almost seven hours, the pool sat at or over its limit, `pool trim` could stop none of them, and the Kotlin compile daemon could never be stopped either, because a busy Gradle daemon counts as a running build.
The Kotlin daemon itself, often the largest JVM on the machine, counts toward no pool.

## What Changes

- New command `taxilane mcp hot-reload [<module>]` that prepares the launch of the current worktree's Hot Reload MCP server and prints it (a Java executable and a Java argument file), so the server runs as a plain `java` process with no Gradle daemon behind it.
  It reads the launch (Java executable, classpath, main class and the four Hot Reload properties) once per worktree through a Gradle init script, without running the task, and keeps it in the module's build directory.
  The launch is read again when the build files change or a file it names is gone.
  The module defaults to the `desktop-app` provider's module.
- The guide and Taxilane's own `.mcp.json` declare the server as a shell line that runs the command and replaces itself with `java @<argument file>`, so neither a Taxilane JVM nor a shell stays alive next to the server.
  When the command fails or isn't installed, the same line runs `./gradlew -q <module>:hotMcpServer`, so the MCP still works.
- A Gradle daemon busy with a task that never ends (`hotMcpServer`, `hotRun` and their per-target variants) is reported as **held**, not busy.
  A held daemon doesn't count as a running build, so it no longer keeps the Kotlin daemon from being stopped.
  `pool trim` and the desktop app's trim stop a held daemon once the agent session that started it has ended.
- **BREAKING (behaviour):** Kotlin compile daemons count toward the Gradle daemon pool: in its usage, its memory total and its limit.
  An idle Kotlin daemon is stopped by `pool trim`, by the desktop app's trim and by `clean --stop-gradle-daemons` when no build is running.
  It is attributed to the worktrees of the Gradle daemons connected to it, when that can be read.
- The Gradle daemon limits grow by one to make room for the Kotlin daemon, so the same number of Gradle daemons fits as before and nobody's builds slow down: Light 3, Balanced 5, Automatic one per 8 GB plus one (between 3 and 9), and a Custom limit stored before the update is raised by one, once.

## Capabilities

### New Capabilities
- `hot-reload-mcp-launcher`: running a worktree's Compose Hot Reload MCP server as a plain Java process: reading and keeping its launch, refreshing it, failing so the declaration falls back to Gradle, and how repositories declare it (the headless app guide's setup step).

### Modified Capabilities
- `gradle-provider`: the held state for daemons busy with never-ending tasks, stopping held daemons whose session ended, attributing Kotlin daemons, and the Kotlin stop rule no longer blocked by held daemons.
- `resource-pools`: Kotlin daemons count in the Gradle daemon pool, the Gradle daemon limits grow by one to make room for them, and held daemons are kept apart from busy ones when keeping the pool within its limit.
- `machine-resources`: the Gradle daemons view shows held daemons and counts Kotlin daemons in the pool's usage.
- `app-shell`: the Automatic profile shown in Preferences gives one more Gradle daemon.

## Impact

- `core`: `ProcessGradleDaemonSource` (held state, Kotlin daemon connections), `DaemonState`, `PoolHolderState`, `StopGradleDaemonsUseCase`, `TrimGradleDaemonsUseCase`, `ReadResourcePoolUseCase`, `ReleaseWorktreeResourcesUseCase`, `ResourceLimits`, `ResolveResourceLimitsUseCase`, the stored resource settings; a new launch resolver with its port, init script and cache.
- `cli`: the new `mcp` command, its help and JSON output, and the held state in `pool status` and `gradle`.
- `desktopApp`: the held chip and the Kotlin count in the Gradle daemons view and pool usage.
- `.mcp.json`, `docs/guide/headless-app.md` and `.es.md`, the CLI reference pages that list `pool` and `gradle` output.
- No new dependencies.
