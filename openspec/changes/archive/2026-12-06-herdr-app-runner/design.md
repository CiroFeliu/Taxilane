# Design

## Context

See proposal.md (Why). Taxilane already has two runners behind the `AgentRunner` port (`RunnerId { HERDR, ORCA }`, `runnerInUse`, `Settings.runner`), each with its own client port and argv adapter (`HerdrClient`/`CliHerdrClient`, `OrcaClient`/`CliOrcaClient`). The archived `orca-integration` and `orca-runner-choice` changes are the precedent for adding one.

The Herdr desktop app is two programs (read from `herdr-app --help`, `herdr-app --skill`, `hc --help`, `hc --skill` and the app's generated `AGENTS.md`, versions 0.1.20 / 0.1.23):

- `herdr-app`: the window. `herdr-app do <command> --arg value` runs an app command (`space.new {name, folder, argv, focus}`, `tab.new {space, folder, argv, focus}`, `space.close {id, confirmed}`, `agent.focus {terminal}`) and prints `{space, tab, terminal}` or `{error}` with exit code 1. `herdr-app ls` lists spaces, tabs and terminals and `herdr-app status` what the window shows; both need the window running.
- `hc` (herdr-core): the server that runs every terminal. `hc ls --json [--label k=v]` lists live terminals with labels, launch `cwd`, foreground folder and OSC 7501 `status` (`idle`, `working`, `done`, `blocked`, `error`). `hc kill <t>` ends one. Terminals the app shows carry the labels `herdr.space=<id>` and `herdr.tab=<id>`. A normal `hc` command starts a stopped core.
- The app keeps no shared state with Herdr TUI: different server, config (`~/.config/herdr-app` vs `~/.config/herdr`) and worktrees folder (`worktrees.directory`, default `~/.herdr/worktrees`).

## Goals / Non-Goals

**Goals:**
- Parity with the TUI runner for open, `--new`, agent states, closing on removal and the worktree hook, through a third `RunnerId`.
- No real `herdr-app`/`hc` write in tests: fakes and JSON fixtures, as `AGENTS.md` requires.

**Non-Goals:**
- Taxilane notifications for Herdr app agents (`AgentNotification`'s runner): the app already notifies; a follow-up on the roadmap.
- Orca-only features: board sync, emulator/simulator views, ports.
- Remote machines (`hc machine`, `space.new {machine}`): local machine only.
- The first-run tour and keyboard-shortcut texts keep naming Herdr and Orca; the shortcut follows the runner in use as it already does.
- Migrating a Herdr TUI setup (plugin, workspaces) to the app.

## Decisions

### A separate runner, not a Herdr variant
`RunnerId.HERDR_APP("Herdr app")` with its own port `HerdrAppClient` and adapter `CliHerdrAppClient`, its own `HerdrAppAgentRunner` and use cases. The maintainer first chose a variant of Herdr and changed to a separate runner once it was clear that no command, model (workspace/pane vs space/tab/terminal), config or server is shared: a variant would branch inside every `*Herdr*` use case. Shared logic that is genuinely the same (the `cd -- '<folder>' && <command>` launch line, session naming, waiting for an agent) is reused from the existing helpers, not copied.

### Enum order, flag and JSON key
`HERDR_APP` goes last in `RunnerId`, so `runnerInUse` and `runnersInUseOrder` keep Herdr, Orca first and older `settings.json` files deserialize unchanged. Today `RunnerId.flag` is `name.lowercase()` and doubles as the JSON key; `herdr_app` would be a poor flag. `flag` becomes `name.lowercase().replace('_', '-')` (`--herdr-app`) and a new `jsonKey` keeps `name.lowercase()` (`"herdr_app"`); Herdr's and Orca's flags and keys are unchanged. `handleKey` for Herdr app is `terminal`, as for Orca.

### Which command for what
- Structure (`space.new`, `tab.new`, `agent.focus`, `space.close`) through `herdr-app do`, because only the window may change spaces and tabs.
- Agent states through `hc ls --json`: it works without the window. Task 1.1 showed that its summary carries `address`, `cwd`, `status` (only once the program reported one) and `where` (`<space name> / <tab name>`, only for terminals the app shows), but no labels. A worktree's terminals are the live ones with a `where` whose launch `cwd` is inside the worktree.
- Spaces through `herdr-app ls`, which needs the window: each space has its `folder` and its tabs' terminals. A worktree's spaces are those whose folder is inside the worktree or that hold one of its terminals. Opening always has the window running; removal uses it only when it is.
- Ending terminals when the window isn't running, on removal: `hc kill` per terminal.

Alternative rejected: starting agents with `hc run --keep --label herdr.space=<new id>` so the app adopts them without its window. It would work headless but can't focus anything, and invents space ids the app doesn't know until it's opened.

### Never start the core to read
`hc` starts a stopped core on any normal command, and task 1.1 showed that on macOS `hc server status` does too. State reads and removal therefore check that the core is running by connecting to its socket, which never starts it: `HC_SOCKET` when set, otherwise `<XDG_STATE_HOME or ~/.local/state>/herdr-core/<HC_SESSION or default>/<session>.sock` (the real core's socket is `~/.local/state/herdr-core/default/default.sock`). On Windows, where `hc server status` never starts a core, the check is that command's exit code. When the core isn't running, they do nothing. Opening a worktree may start the core: it starts the app anyway.

Whether the window is running is `herdr-app status`: it never opens the window, and without one it exits with code 2 and `no Herdr window at <home>/herdr-app.sock` on standard error.

### Starting the window
When `herdr-app status` fails, Taxilane launches `herdr-app` detached (no arguments opens the window) and polls `herdr-app status` every 500 ms for up to 30 s, as Orca's open does with `orca open`. On macOS this goes through the binary in `~/.local/bin`, which links into `~/Applications/Herdr.app`.

### Environment for the agent
`space.new` and `tab.new` take `argv` but no environment. The agent runs as `argv = ["/bin/sh", "-c", <line>]`, where `<line>` is the agent command behind the same `N='V'` prefix Orca's open builds with `EnvironmentCommand` (`["powershell.exe", "-NoExit", "-Command", <line>]` with its `$env:N='V';` prefix on Windows). The app itself wraps the argv in a login shell that stays after the program exits. The shell left after the agent exits doesn't have the variables; that's acceptable and documented, like Orca.

### Opening flow
1. Read terminals (`hc ls --json`). If one in the worktree reports a status and is shown in the app (`where`) → `agent.focus` → FOCUSED.
2. Else if the worktree has a space (`herdr-app ls`) → `tab.new {space, folder, argv, focus: true}` → STARTED_AGENT.
3. Else `space.new {name: <worktree id>, folder, argv, focus: true}` → OPENED.
4. Wait up to 10 s (500 ms polls of `hc ls --json`, or Claude's session registry) for a status on the returned terminal.
`--new` skips step 1. Groups and the multirepo agent loop over worktrees as Orca's group open does.

### The Taxilane mod is left out
The plan included a mod for the app that watched its worktrees folder and ran `taxilane hook herdr-app created|removed` for checkouts made by the app's own "New worktree", installed with `taxilane hooks install --herdr-app`. It was written and passed `herdr-app check`, but the check in the maintainer's real app showed it never runs: Herdr replaces its own layouts whole on every start and docks new mods only into personal layouts (cloned with `layout.clone`), so with the default layout an installed mod does nothing and says nothing. The maintainer chose to drop the mod, its hook and install commands and its Settings action from this change and to keep it as a roadmap item, where the options are documenting a personal layout or having Taxilane's desktop app watch the app's worktrees folder itself.

### Code placement and the length caps
New CLI parsing, the `open --herdr-app` command and its JSON live in new files (`HerdrAppCommands.kt`, `HerdrAppHookCommand.kt`); `TaxilaneCli.kt`, `CommandJson.kt`, `WorktreeArguments.kt`, `AppContainer.kt`, `ProjectWorktrees.kt` and `WorktreeBoard.kt` only get dispatch lines or `when` branches. Any of them that no longer fits its cap has code moved out in this change. New errors go in a `WorktreeError.HerdrApp*` group, in its own file if `WorktreeError.kt` doesn't fit.

### Tests
`FakeHerdrAppClient` in `testFixtures`; JSON fixtures in `core/src/test/resources/herdr-app/` captured from the real commands in task 1; the e2e `FakeRunner` learns `herdr-app` and `hc`. `core` and `cli` keep 100% lines and branches; no new kover exclusion.

## Risks / Trade-offs

- [The app and core are young (0.1.x) and their JSON may change] → Parse leniently (ignore unknown keys), keep fixtures per version, and fail with the command's own error text.
- [`hc ls` starts the core] → The running-core check before every passive read; covered by a test that the fake records no `ls` when the core is down.
- [`env` prefix leaves the tab's shell without the variables] → Same trade-off as Orca; documented in `docs/agents.md`.
- [Matching terminals to worktrees by folder] → An agent that `cd`s out of the worktree is lost; the launch `cwd` is the fallback.

## Migration Plan

Additive: no setting changes meaning. `JsonSettingsFile` decodes with `ignoreUnknownKeys` but not `coerceInputValues`, so today an unknown `runner` value makes the whole file unreadable and every setting falls back to its default. This change turns on `coerceInputValues` there, so an unknown runner reads as no choice, and tests it. A version of Taxilane older than this change still can't read a file that recorded `HERDR_APP`: going back means choosing Herdr or Orca first, which the docs say.

## Open Questions

- Settled by task 1.1 (isolated session in a short `/tmp` folder, because the core's socket path must fit in 103 bytes): the fixtures in `core/src/test/resources/herdr-app/`, the running-core check above, and OSC 7501 reports written as `ESC ] 7501 ; state=<status> BEL`. The isolated window wrote `~/Library/Preferences/herdr-app.plist` (one AppKit default, removed afterwards): later checks run against the maintainer's real app, not an isolated one.

### Architecture exception: the agent's PowerShell launcher

`HerdrAppAgentLauncher.kt` is added to `ARGV_EXCEPTIONS`. The app's `space.new` and `tab.new` take the program a terminal runs but no environment, so on Windows the agent runs as `powershell.exe -NoExit -Command "<env prefix>; <agent command>"` (the `env` prefix above), the same shape `WindowsTerminalLauncher.kt` already has its exception for. The script is built by `EnvironmentCommand.powershell` from quoted values, never from text a user typed into a shell.

