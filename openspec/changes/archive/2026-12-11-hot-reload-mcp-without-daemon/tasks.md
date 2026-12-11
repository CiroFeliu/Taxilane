# Tasks

## 1. Held daemons

- [x] 1.1 Add `DaemonState.Held(sessionEnded)` and the never-ending task matcher (`hotMcpServer`, `hotRun`, with or without project path and capitalized target), and set it in `ProcessGradleDaemonSource` when the log says busy and the found client asked for one, with `sessionEnded` from the client's parent being 1; verify with unit tests for each scenario of "Never-ending tasks" and "Held by the Hot Reload MCP server", including the client-unknown case staying busy
- [x] 1.2 In `StopGradleDaemonsUseCase`, stop counting held daemons as running builds for the Kotlin rule, keep held daemons with an open session with reason `HELD`, and for held daemons whose session ended send `TERM` to the client and then stop the daemon with reason `HELD_SESSION_ENDED`; verify with unit tests for the new "Stop idle daemons" and "Release a held daemon whose session ended" scenarios, the terminal-started `hotRun` included

## 2. Kotlin daemons in the pool

- [x] 2.1 Count Kotlin daemons as holders in `ReadResourcePoolUseCase.gradleDaemons`, with their memory, and add the pool's memory total to `PoolUsage`; verify with unit tests for "One pool per resource kind" and "Memory of the Gradle daemon pool"
- [x] 2.2 Rework `TrimGradleDaemonsUseCase` to count both kinds and stop in order: held with ended session, idle Kotlin while no build runs, idle Gradle longest idle first; verify with unit tests for every scenario of "Keep Gradle daemons within their limit"
- [x] 2.3 Attribute Kotlin daemons from their listening port and the Gradle daemons connected to it, with no owner when the lookup fails or finds nothing; verify with unit tests on captured `lsof` output for both "Attribute a Gradle daemon to a worktree" Kotlin scenarios, and by reading the machine read-only with `lsof` (an idle Gradle daemon keeps its connection to the Kotlin daemon's listening port, so the owners are usually known)
- [x] 2.4 Raise the Gradle daemon limits by one (Light 3, Balanced 5, Automatic plus one between 3 and 9) and move `settings.json` to schema version 2 with a migration that raises a stored Custom Gradle limit by one, updating Preferences' profile descriptions through the same values; verify with unit tests for "Capacity profiles", "Automatic limits from the machine" and "Custom Gradle limit keeps its room for builds", and the Preferences UI test that reads the descriptions
- [x] 2.5 Let `clean --stop-gradle-daemons` stop a Kotlin daemon whose known owners are all being removed while no build runs; verify with a unit test of the selection the release plan uses (`idleDaemonsOfRemovedWorktrees`)

## 3. Launch resolver

- [x] 3.1 Add the launch resolver port and its Gradle adapter: write the init script (task `taxilaneHotMcpLaunch`, target choice, reflection on the four properties, build file list), run it, parse its JSON and write `launch.json` and `server.argfile` with Java argfile quoting under `build/taxilane/hot-mcp/<module>/`; verify with unit tests on the parser, the quoting (spaces, quotes, backslashes) and the target choice, using `InMemoryFileManager`
- [x] 3.2 Add staleness checks (newer or missing build file, missing Java executable or classpath file) and reuse of a fresh launch without invoking Gradle; verify with unit tests for "Read the launch once per worktree" and "Refresh a stale launch"
- [x] 3.3 Run the init script once against this repository's `:desktopApp` from this worktree and check the printed argfile starts the MCP server and answers an MCP `initialize` request over stdio, without touching other sessions' daemons; record the result in this file
  - Result (2026-12-11): the launch read from `:desktopApp` matched, argument for argument, the command line Gradle runs for `hotMcpServer` (37 classpath jars, the four Hot Reload properties); `java @server.argfile` answered `initialize` as `compose-hot-reload` 1.3.0 and listed its 16 tools. Two findings changed the init script: depending on `hotMcpHeadlessArgfile` made Gradle compile the app, so it reads that task's output location instead, and refuses (so the declaration falls back) when headless tools are on

## 4. CLI

- [x] 4.1 Add `taxilane mcp hot-reload [<module>]` in its own files (`McpCommand.kt`, `McpText.kt`) with a dispatch line in `TaxilaneCli.kt` and code moved out of it to stay under its cap, the default module from the `desktop-app` provider, errors to standard error and nothing on standard output on failure, and its help in `CliHelp.kt`; verify with unit tests for "Prepare the MCP server's launch", "Default module" and "Fail without output when the launch can't be read"
- [x] 4.2 Show held daemons and Kotlin daemons with the memory total in `pool status` and `gradle`, text and JSON; verify with unit tests on the output and the "Pool status" scenario
- [x] 4.3 Add an end-to-end test of `taxilane mcp hot-reload` against a fixture project without Compose Hot Reload, checking the non-zero exit and empty standard output; verify with `./gradlew :cli:e2eTest`

## 5. Desktop app

- [x] 5.1 Show the "held" state, the held count in "Over the limit: builds running" and in why "Stop idle daemons" is disabled, the Kotlin count in the pool's usage, and the ended-session note under a held daemon's row, in English and Spanish; verify with UI tests for the modified "machine-resources" scenarios

## 6. Declaration and docs

- [x] 6.1 Replace Taxilane's `.mcp.json` entry with the shell line from the design and check, from a new agent session in this worktree, that the MCP's tools answer and `taxilane pool status` shows no daemon busy or held for it
  - Result (2026-12-11): the declared line, run as the agent would with this branch's `taxilane` first on the path, ended as a plain `java` process (the `sh` replaced by it), answered `initialize` as `compose-hot-reload` 1.3.0 and listed 16 tools; no Gradle daemon was busy or held for it. A new agent session picks it up once the installed `taxilane` has the command; until then the line falls back to Gradle as before
- [x] 6.2 Update the setup step of `docs/guide/headless-app.md` and `.es.md` with the line, the fallback and how to force a refresh, and the CLI reference pages for `mcp`, `pool status` and `gradle`, in both languages; verify with `mkdocs build --strict`

## 7. Verification

- [x] 7.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass with `core` and `cli` at 100% of lines and branches

## Workflow follow-up

- Run `code-review high` on the uncommitted change and fix what holds up.
- Archive the change, update `docs/roadmap.md` and `.es.md` if needed, commit, push and bring the branch up to date with `develop`.
- Open the pull request with base `develop`, assignee `CiroFeliu` and `Closes #397`, and set the issue to In review.
