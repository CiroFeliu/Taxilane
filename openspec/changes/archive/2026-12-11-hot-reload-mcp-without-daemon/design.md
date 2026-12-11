# Design

## Context

- Compose Hot Reload 1.3.0 registers `hotMcpServer<Target>` as `ComposeHotMcpServer`, a `JavaExec` with `mainClass = org.jetbrains.compose.reload.mcp.ComposeHotReloadMcp`, its classpath from the `composeHotReloadMcp` configuration (37 jars, all from the Gradle cache, none from the project) and `standardInput = System.in`.
  The four Hot Reload properties (`compose.reload.pidFile`, `compose.reload.mcp.headlessToolsEnabled`, `compose.reload.headless.javaBinary`, `compose.reload.headless.argFile`) live in the task's own `Property` fields and become system properties only inside `exec()`.
  The task depends on `hotMcpHeadless<Target>Argfile`, which writes the argument file the server uses for its headless tools.
- So the server is already a separate JVM (22 to 65 MB resident on the maintainer's machine); the Gradle daemon behind it only relays standard input and output.
- `ProcessGradleDaemonSource` already reads, for each busy daemon, the client process connected to it, its requested tasks and its ancestors (`ps -A -o pid=,ppid=,command=` and `lsof` on the build's client port).
  `StopGradleDaemonsUseCase` treats any non-idle Gradle daemon as a running build when deciding whether a Kotlin daemon can stop.
- `GradleHeadlessAppLauncher` already writes and refreshes a Gradle init script under Taxilane's script directory; the launch resolver follows the same pattern.
- The build slots of `taxilane build run` are leases, not daemon counts, so held daemons never took a build slot; what they broke is the pool's count, its trim and the Kotlin stop rule.
- `taxilane` is the packaged app's launcher, a JVM: it can't replace itself with another process, so it can't be the long-lived MCP command.
- `TaxilaneCli.kt` sits one line under its length cap (3321 of 3322).

## Goals / Non-Goals

**Goals:**
- No Gradle daemon, Taxilane JVM or shell alive per MCP session once the launch is prepared.
- A held state that frees the pool's trim and the Kotlin stop rule without ever stopping a server in use.
- Kotlin daemons visible in the pool's count, memory and limit.
- Taxilane works with Compose Hot Reload 1.3.0 as published.
- The room for Gradle daemons doesn't shrink for anyone.

**Non-Goals:**
- Changing how `taxilane headless start` launches the app.
- A limit of its own for Kotlin daemons; they share the Gradle daemon limit, raised by one.
- Windows support for the declaration line; the headless app is macOS only.

## Decisions

### The command prints a launch; the shell executes it
`taxilane mcp hot-reload [<module>]` prints the Java executable and an argument file, and `.mcp.json` runs:

```sh
sh -c 'l=$(taxilane mcp hot-reload :desktopApp) && j=$(printf "%s\n" "$l" | sed -n 1p) && a=$(printf "%s\n" "$l" | sed -n 2p) && exec "$j" "@$a"; exec ./gradlew -q :desktopApp:hotMcpServer'
```

The shell replaces itself with `java`, so the agent's child is the server.
Splitting the output by line, not by word, keeps paths with spaces intact.
Alternative discarded: `taxilane mcp hot-reload` as the MCP command itself, starting `java` as a child and relaying stdio: it keeps a Taxilane JVM per session, which only moves the problem.
Alternative discarded: a generated shell script in `build/` named in `.mcp.json`: it doesn't exist in a fresh worktree, so the first session would need Gradle anyway and the fallback logic would live in a file the repository can't see.

### Reading the launch through an init script, without running the task
The resolver runs `./gradlew -q -I <taxilane-hot-mcp.init.gradle.kts> <module>:taxilaneHotMcpLaunch`.
The init script registers that task in the module; it depends on `hotMcpHeadless<Target>Argfile` and writes a JSON with the server task's `javaLauncher` executable, `classpath` files, `mainClass`, `jvmArgs`, and the four properties read by name through reflection (`getPidFilePath`, `getHeadlessToolsEnabled`, `getHeadlessJavaBinary`, `getHeadlessArgFile`).
It also writes the build files Gradle used: the settings file, every project's build file, `gradle.properties`, the version catalogs and the wrapper properties, plus the build files of `buildSrc` and included builds.
The target is `hotMcpServer` when it exists, otherwise the only `hotMcpServer<Target>` task; several targets without a choice fail with their names.
Reading the four properties by name ties us to the plugin's field names; if they move, the resolver fails and the declaration falls back to Gradle, so the MCP still works.
Alternative discarded: hard-coding the classpath from the hot-reload-mcp version in the Gradle cache: it skips Gradle's dependency resolution and breaks with any repository override.

### Where the launch is kept and when it is stale
In `<worktree>/build/taxilane/hot-mcp/<module>/`: `launch.json` (the resolved values and the build file list) and `server.argfile` (each argument quoted for Java's `@argfile` syntax).
It is stale when any listed build file is newer than `launch.json`, when a listed build file is gone, or when the Java executable or a classpath file no longer exists.
The worktree's root `build/` keeps it out of Git through the usual ignore and lets `taxilane clean` remove it with the worktree.

### Held is a state of its own
`DaemonState` gains `Held(sessionEnded: Boolean)`, set by `ProcessGradleDaemonSource` when the log says busy and the client's tasks include a never-ending task.
The never-ending tasks are matched on the last segment of each requested task against `hotMcpServer` and `hotRun` followed by nothing or a capitalized target name.
Without a found client, the daemon stays busy: never guess held.
`sessionEnded` is true when the client's parent process id is 1.
Alternative discarded: "no agent among the ancestors": a `hotRun` started from a terminal has none and would be stopped while in use.

### Stopping a held daemon whose session ended
The client is sent `TERM`, then the daemon is stopped like an idle one.
The report names the reason, `HELD_SESSION_ENDED`, next to the existing kept reasons, which gain `HELD` for held daemons with an open session.

### Kotlin daemons in the pool
`ReadResourcePoolUseCase.gradleDaemons` stops filtering Kotlin daemons out; each becomes a holder with its kind, its state (idle unless a build runs, since a Kotlin daemon records no state of its own) and its memory.
`TrimGradleDaemonsUseCase` counts both kinds against the limit and stops in this order: held daemons whose session ended, idle Kotlin daemons while no build runs, idle Gradle daemons longest idle first.
Attribution: the resolver reads the Kotlin daemon's listening port (`lsof -nP -a -p <pid> -iTCP -sTCP:LISTEN`) and the Gradle daemons with an established connection to it, and gives it their owners; when nothing is connected, which is common between compilations, it has no owner.
`clean --stop-gradle-daemons` stops a Kotlin daemon only when all its known owners are worktrees being removed and no build runs.

### Limits grow by one for the Kotlin daemon
A machine usually runs one Kotlin daemon (one per Kotlin version and JVM options), so counting it would take one slot from Gradle daemons on every profile.
Light goes from 2 to 3, Balanced from 4 to 5, and Automatic adds one after its per-8 GB rule, so its bounds become 3 and 9.
A stored Custom limit was chosen counting Gradle daemons only, so `settings.json` moves to schema version 2 with a migration that raises a numeric `resources.custom.gradleDaemons` by one; `VersionedJsonFile` already applies migrations on read and writes the new version on the next write, so it happens once.
Alternative discarded: a `gradleLimitCountsKotlin` flag in the resource settings: it duplicates what the schema version is for, and a fresh install would have to tell a default Custom from a stored one.
Alternative discarded: leaving Custom untouched and saying so in the release notes: those users would see their pool trimmed one daemon earlier without having changed anything.

### Code placement
The new command's parsing, text and JSON go in files of their own (`McpCommand.kt`, `McpText.kt`); `TaxilaneCli.kt` gets only a dispatch line, so code has to move out of it in this change to stay under its cap.
The resolver is a port in `domain/io` with a Gradle adapter in `infrastructure`; `ProcessGradleDaemonSource` moves its parsing helpers to a file of its own if the Kotlin connection lookup takes it past 400 lines.

## Risks / Trade-offs

- [Reflection on plugin fields] → the fallback keeps the MCP working and the resolver's error names the field.
- [Kotlin daemons now count] → the limits grow by one so the room for Gradle daemons stays the same; a machine with two Kotlin daemons (two Kotlin versions) loses one Gradle slot, and an idle Kotlin daemon is only stopped while over the limit and with no build running.
- [Stale launch not detected after a change in a convention plugin's sources] → only build files are watched; a jar removed by such a change still triggers a refresh, and `rm -rf build/taxilane` is the manual way out, stated in the guide.
- [The first MCP start in a worktree pays one Gradle configuration] → only once per worktree and per build file change.
- [`taxilane` missing from the agent's `PATH`] → the line falls back to the Gradle task.
- [Kotlin attribution is often empty] → the spec allows no owner; the count and memory don't depend on it. Reading the machine showed an idle Gradle daemon keeps its connection to the Kotlin daemon, so it is usually filled.
- [`settings.json` at version 2] → an older Taxilane still reads it but refuses to change it, as the machine data files spec says; the app and the command are updated together.

## Review findings left out

- Held `hotRun` and the Kotlin daemon: a held daemon doesn't keep Kotlin daemons running. Compose Hot Reload recompiles from a separate continuous Gradle build, whose daemon is busy (its tasks aren't never-ending), so a reload in progress still protects the Kotlin daemon.
- Kotlin attribution through established connections: checked on this machine, an idle Gradle daemon keeps its connection to the Kotlin daemon open between builds, so the attribution holds while the Gradle daemon lives.
- Program arguments, environment and working directory of `hotMcpServer`: the 1.3.0 server takes none, and its paths are absolute; the real check ran `java @server.argfile` from the repository root and the server answered with its tools.
- Sources of `buildSrc` and included builds as build files: only their build scripts are watched. Deleting `build/taxilane/hot-mcp/` forces a refresh, as the guide says.
- Subreapers on Linux: a session counts as ended only when its client is handed to pid 1. Under a subreaper the held daemon stays held, as before this change.
- The new `gradle` test in `TaxilaneCliTest` builds the CLI with the legacy `FakeFileManager`, because that file's harness takes only that type; moving the harness is outside this change.
