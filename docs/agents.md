# Using with agents

AI agents increasingly create their own worktrees. These recipes make the worktrees they create ready to build, with the files your repository declares in `.taxilane.json` (and `.worktreeinclude`) and your project's local files, and keep them visible and cleanable in Taxilane. They all rely on the [`taxilane` command](guide/cli.md) being on your `PATH` (see [Installation](guide/installation.md#the-taxilane-command)).

## Per-worktree environment

A worktree isolates files, not ports. When the repository declares variables in `.taxilane.json`, each worktree gets its own values:

```json
{
  "env": {
    "PORT": "${port}",
    "API_URL": "http://localhost:${port:api}",
    "APP_SUFFIX": "-${worktree}"
  },
  "envFile": ".env.taxilane"
}
```

- `${port}` reserves a port for that variable and `${port:<key>}` one shared by every variable using the key. Ports start at 20000, are unique among the repository's worktrees, are free when reserved and never change afterwards. They're kept in Git's own folder for the worktree, so removing the worktree releases them.
- `${worktree}` is the worktree's folder name; `$$` is a literal `$`.
- `taxilane env` prints the current worktree's variables as `export` lines (`--format dotenv` or `json` for other tools), so `eval "$(taxilane env)"` sets them in a shell.
- `envFile` (optional) is written into each worktree when it's created or provisioned, in dotenv format, for tools that read one. It's never written over a file Git tracks, so add it to `.gitignore`.

For Android repositories, `"providers": { "emulator": {} }` adds `ANDROID_SERIAL=emulator-<port>` to every worktree's environment, so `./gradlew installDebug`, `connectedAndroidTest` and plain `adb` commands only use that worktree's emulator. The adb server itself is shared by every worktree, so an agent must never restart it (`adb kill-server`) or force a device with `-s`, `-e` or `-d`; the `SessionStart` hook tells Claude so. Agents start it with `taxilane emulator start` (it waits until the emulator has booted); see [Providers › Android emulator](guide/providers.md#android-emulator) for the AVD and window settings. Likewise, `"providers": { "ios-simulator": {} }` gives each worktree its own iOS simulator and `IOS_SIMULATOR_UDID`; agents boot it with `taxilane simulator start` and build with `xcodebuild -destination "id=$IOS_SIMULATOR_UDID"`, and KMP tests use it once the build script (or the machine-wide init script) passes it to `device` ([Providers › KMP tests](guide/providers.md#kmp-tests)). On macOS, `"providers": { "desktop-app": { "module": ":desktopApp" } }` lets agents check a Compose Desktop app without computer use: `taxilane headless start` runs the worktree's app hidden, the Compose Hot Reload MCP server drives it and `taxilane headless capture` shows it ([Checking a desktop app in the background](guide/headless-app.md)). What still needs the real desktop is driven with computer use one agent at a time: in any repository, an agent takes the machine's desktop turn with `taxilane desktop acquire --wait` first and gives it back with `taxilane desktop release` ([`desktop`](guide/cli.md#desktop)). When a task needs real hardware or a specific model, an agent in a repository with the emulator or iOS simulator provider borrows one of the phones or tablets connected to the machine with `taxilane device acquire` (`--wait` in the background when none is free), passes `TAXILANE_ANDROID_DEVICE_SERIAL` or `TAXILANE_IOS_DEVICE_UDID` to its tools explicitly and gives it back with `taxilane device release`; connected devices are lent to agents until you withdraw them ([Providers › Physical devices](guide/providers.md#physical-devices)).

For Gradle repositories, settings in the Gradle provider (`"providers": { "gradle": { "daemonMaxHeap": "2g", "idleTimeoutMinutes": 30 } }`) add the same `GRADLE_OPTS` to every worktree's environment, so the daemons that agents' builds start use that heap and idle timeout instead of the ones in `gradle.properties`, and can be shared between worktrees. It replaces a `GRADLE_OPTS` already set in the shell, and doesn't reach builds started from an IDE ([Providers › Daemon memory and lifetime per worktree](guide/providers.md#daemon-memory-and-lifetime-per-worktree)).

For Xcode repositories, `"providers": { "xcode": { "compilationCache": true } }` adds `XCODE_XCCONFIG_FILE` to every worktree's environment, pointing to a machine-wide `.xcconfig` that turns on compilation caching with prefix mapping, so an agent's first `xcodebuild` in a new worktree reuses what other worktrees already compiled. It replaces an `XCODE_XCCONFIG_FILE` already set in the shell, doesn't reach Xcode opened from the Dock and doesn't help Swift packages. With `"cocoaPods": true`, a new worktree gets the base repository's CocoaPods pods cloned when its `Podfile.lock` matches, and `taxilane new` (also for a multirepo group), `taxilane provision` and the desktop app name the folders that still need `pod install`, with the same notice. Agents can check DerivedData with `taxilane xcode` and delete the orphaned folders with `taxilane xcode clean` ([Providers › Xcode](guide/providers.md#xcode)).

For Flutter repositories, `"providers": { "flutter": {} }` runs `flutter pub get` (`fvm flutter pub get` with `.fvmrc`) in every new or provisioned worktree, so it builds at once. Flutter doesn't read `ANDROID_SERIAL`, so the `SessionStart` hook tells Claude to start the worktree's device first and always pass it with `flutter run -d "$ANDROID_SERIAL"` or `-d "$IOS_SIMULATOR_UDID"`, and never to launch emulators with `flutter emulators --launch` ([Providers › Flutter](guide/providers.md#flutter)).

When Google's `android` CLI is installed, the `SessionStart` hook of a repository with the emulator provider tells Claude to pass `--device "$ANDROID_SERIAL"` to `android` (`taxilane guide resources` names `run`, `install`, `layout`, `screen` and `input`), never to start or stop emulators with `android emulator`, and to pass `--no-metrics` unless you turned its metrics on. Taxilane never runs `android init` ([Providers › Google's Android CLI](guide/providers.md#googles-android-cli)).

When [agent-device](https://github.com/callstack/agent-device) is installed, the `SessionStart` hook of a repository with the emulator or iOS simulator provider tells Claude to pass `--serial "$ANDROID_SERIAL"` or `--udid "$IOS_SIMULATOR_UDID"` to `agent-device open`, and never to start or stop devices with it ([Providers › Driving devices with agent-device](guide/providers.md#driving-devices-with-agent-device)).

The recipes below show how each agent gets these variables.

## Approving a repository

Agent hooks and the Herdr plugin can't ask you anything, so they never run a repository's `hooks.postCreate` commands, nor deliver the variables it declares in `env` or write its `envFile`, until you have approved them on this machine: they provision the worktree, skip them and print a note on standard error that names `taxilane trust`. Run it once in each repository you trust:

```bash
taxilane trust        # show the commands, variables and environment file, and ask
taxilane trust --yes  # approve without asking
```

After that the hooks run and deliver them, until the repository's commands or variables change; then you approve again. Details: [Approving a repository](guide/configuration.md#approving-a-repository).

## Claude Code

Claude Code's `WorktreeCreate` hook **replaces** its own worktree creation for `claude --worktree`, `EnterWorktree`, subagents with `isolation: "worktree"` and background sessions. One command points it at `taxilane`, together with `WorktreeRemove` so cleanup goes through Taxilane too, and with the hooks that report the agent's state ([below](#agent-states-outside-herdr)):

```bash
taxilane hooks install
```

It shows what it will add to your `~/.claude/settings.json` and asks before writing; `--yes` skips the question. Your other settings and hooks are kept, running it again changes nothing, and after upgrading Taxilane it adds or replaces only the hooks that changed. `taxilane hooks install --project` writes the `.claude/settings.json` of the worktree you run it in instead (shared with the team), `taxilane hooks status` says whether they are installed, outdated or missing, and `taxilane hooks uninstall` removes them. The desktop app does the same from Settings › Claude Code, with "Install", "Update" and "Remove", and suggests it once when it finds a Claude agent without a known state. `CLAUDE_CONFIG_DIR` is honored. A settings file that isn't valid JSON is never overwritten. If a settings or instructions file is a symbolic link, for example to your dotfiles, Taxilane writes the file it leads to and keeps the link. See [Linked files](#linked-settings-and-instructions-files).

The hooks it installs, each one a `command` hook:

| Event | Command |
|---|---|
| `WorktreeCreate` | `taxilane hook worktree-create` |
| `WorktreeRemove` | `taxilane hook worktree-remove` |
| `SessionStart` | `taxilane hook session-start` |
| `UserPromptSubmit`, `Notification`, `Stop`, `SessionEnd` | `taxilane hook agent-state` |
| `PreToolUse`, for `Bash` commands that mention `computer` (`"if": "Bash(*computer *)"`) | `taxilane hook desktop-turn` |
| `PreToolUse`, for Claude's computer-use tools that act on the desktop (clicks, typing, keys, scrolling, opening an app, writing the clipboard, batches) | `taxilane hook desktop-turn` |

The `SessionEnd` hook is installed with `"timeout": 10`. Claude Code gives the hooks of that event 1.5 seconds unless they declare more, and cancels them after that, which on a busy machine could leave the session's record or its desktop turn behind. A hook without that time limit, or with a shorter one, counts as outdated; a longer one you set by hand is kept.

The hooks run `taxilane`, so it must be on the `PATH` of the shell you run Claude Code from. In the desktop app, Preferences and the board's hooks notice show this prerequisite next to "Install", keep it disabled until the command is available and offer "Install command-line tool" (see [The `taxilane` command](guide/installation.md#the-taxilane-command)). When the hooks are installed but the command is incomplete or points to an app that is gone, the hooks can't run, and a notice above the board offers "Repair command-line tool".

What happens then:

- `claude -w TASK-123` asks `taxilane` for the worktree. It's created on `feature/TASK-123` in your Taxilane project's worktrees folder, or in `.claude/worktrees/` (Claude Code's usual place) when the repository has no project, and provisioned. Claude Code starts the session inside it.
- Running `claude -w TASK-123` again reuses that worktree.
- When Claude Code removes the worktree (you choose to remove it when exiting, or it had no changes), `taxilane` removes it and deletes its branch only if it's merged; a branch with work is kept.
- With this hook Claude Code no longer processes `.worktreeinclude` itself; Taxilane reads it instead, so its files are still copied.
- `SessionStart` appends the worktree's `env` variables to the session's `CLAUDE_ENV_FILE`, so every Bash command Claude runs sees them (`$PORT`), and tells Claude which variables this worktree has, without their values. It only does so in a repository registered as a project, and only delivers the declared variables once the repository is approved; while they await approval, it names them and tells Claude to ask you to review them with `taxilane trust` instead of approving them itself. It also gives the session [Taxilane's workflow rules](#taxilanes-workflow-rules): a short list adapted to where it runs, including how to start the emulator or the iOS simulator when the repository uses those providers. Its workflow rules reach any session started inside a worktree or the main checkout of a Git repository, also without `--worktree` and also when the repository declares no `env` (then there is no variables line and nothing is written to `CLAUDE_ENV_FILE`).
  In a repository with the emulator or iOS simulator provider or a custom pool, the device variables (`ANDROID_SERIAL`, `IOS_SIMULATOR_UDID`, the physical device ones and the pools' own) stay current for the whole session: before each command, a line in `CLAUDE_ENV_FILE` reads the devices the worktree holds at that moment, so a device acquired after the session started, after a `--wait` too, reaches the next command, and a released one disappears. It only runs `taxilane hook session-env` when the worktree's reservations or the machine's device leases changed.

Claude Code only runs a repository's project hooks once you've trusted its folder. If the hooks live in the repository's `.claude/settings.json` and you've never run `claude` there, `claude -w` stops with "Workspace trust not yet accepted": run `claude` once in the repository, accept the trust dialog, and retry. Hooks in `~/.claude/settings.json` don't need this for repositories you already trust.

The new worktree starts from the HEAD of the worktree Claude Code runs in (the main checkout's current commit when you start there), like `taxilane new`, and Claude Code's `worktree.baseRef` setting doesn't apply. Checked with Claude Code 2.1.306.

### Agent states outside Herdr

The `agent-state` hooks record whether each Claude session is working (`UserPromptSubmit`), blocked (a `Notification` that waits for you, for example a permission prompt), done (`Stop`, or a `Notification` saying the prompt has been idle) or over (`SessionEnd`). The desktop app and `taxilane status` show that state for Claude agents without Herdr, and a blocked or done agent puts its worktree under "Waiting for you".

- Each session is a small file in the worktree's own Git folder (`<git-dir>/taxilane/agent-sessions/`), so it never shows up as a change, isn't copied to other worktrees and goes away with the worktree.
- A record counts only while its Claude process runs; records left by a crash are ignored and deleted.
- A turn that ends while a subagent it started still runs in the background is in background, not done, until the subagent reports back or Claude Code says the session is idle. It needs Claude Code 2.1.145 or newer.
- Notifications that only inform, such as a background session that finished (`agent_completed`) or a completed sign-in, leave the state as it was. One of a type Taxilane doesn't know reads as blocked.
- Granting a permission fires no hook. A blocked session whose transcript is written to afterwards reads as working, so the state follows the permission being granted.
- A done session reads as working again when its conversation goes on without a prompt, as after a background command ends. Whatever else Claude Code writes to the transcript, such as the summary for when you're away, leaves it done.
- When Herdr or [Orca](#orca) also reports the agent, their state is used, except for a turn that waits for a subagent: it stays in background unless they say it's blocked, or Herdr says it's done or idle.
- When neither the hooks, Herdr nor Orca give a Claude agent a state, Taxilane takes the status Claude Code itself keeps for each live session in its registry (`~/.claude/sessions/`): busy as working, waiting as blocked, and idle as done after a turn or idle before the first one. It's shown with `stateSource` `claude-code` too.
- Other agents (Codex, Gemini…) have no such hooks and show without a state unless Herdr reports them.
- When the session that holds the [desktop turn](guide/cli.md#desktop) ends its response (`Stop`) or ends (`SessionEnd`), the turn is released for the next agent waiting.
- These recorded sessions also protect a worktree's emulator and simulator: a working session renews the device lease and is never released from under it, while a blocked one is released last. Herdr's states aren't used for this. See [Providers](guide/providers.md).

## Herdr

[Herdr](https://herdr.dev) is a terminal multiplexer for AI agents: it keeps their sessions running in the background and shows which one is working, blocked or done. Herdr runs the agents and Taxilane creates and prepares the worktrees they work in.

**Recommended flow.** Create the worktree from Taxilane (the desktop app or `taxilane new`), so it lands in the project's worktrees folder, provisioned, with its ports and environment. Then use the "Open in Herdr" action of its row in the desktop app: Herdr opens it as a worktree of its repository, grouped under the repository's space like its own "Open worktree…", focused, with a single pane whose shell already has the worktree's environment (`PORT`, `ANDROID_SERIAL`, …, everything `taxilane env` prints), and runs the project's agent command there, the same command "Copy command" copies. If Herdr already has that worktree open with an agent running in it, the action only focuses that agent's pane and doesn't type anything; if the workspace is open but its agent is gone, it starts the agent in a new pane of that workspace with the same environment and leaves the other panes alone. Each time it types the agent command it waits up to 10 seconds for Herdr to detect the agent, and reports an error naming the pane and the command if it doesn't. Herdr's server must be running (`herdr`); the action calls `herdr` directly and doesn't need `taxilane` on any `PATH`. From a terminal, or from an agent, `taxilane open <task id> --herdr` does the same (`--agent <name>` picks another of the project's agents).

**Another session in the same checkout.** Some work needs several sessions on one checkout because a worktree doesn't fit it, for example the main checkout of a repository an Obsidian vault reads. `taxilane open <task id | path> --herdr --new` starts another agent session instead of focusing the live one: when the workspace is open, it adds a focused tab in the checkout's folder with its environment and starts the agent there, leaving the other tabs alone. The new Claude session gets `-2`, `-3`… after its name, and the line reports it, so the session that opened it can message it. It works for the main checkout too, but not in a multirepo folder. The desktop app and `taxilane status` show each session as an agent of its own, with its own state, whichever runner it runs in.

**Opening without taking the focus.** An agent that opens worktrees for you should run `taxilane open <task id> --herdr --no-focus`: the worktree opens and its agent starts in the background, while you keep typing in your pane. The [workflow rules](#taxilanes-workflow-rules) already tell agents so. Without the option, `open` takes you to the agent. It works with `--orca` and `--herdr-app` too, as long as the app is already running: `open` doesn't start it, since its window would take the focus, and says so instead.

**Agent states.** While Herdr is running (for Claude without Herdr, see [Agent states outside Herdr](#agent-states-outside-herdr)), the desktop app and `taxilane status` show the state Herdr reports for each agent in a worktree: working, blocked (waiting for you, for example on a permission prompt), done or idle. A worktree whose agent is blocked or done is listed under "Waiting for you", and "Open in Herdr" focuses that agent's pane instead of only opening the workspace. Agents Herdr sees count as running even if the process list can't, so cleanup keeps their worktrees. If Herdr isn't installed or its server isn't running, agents are shown without a state and nothing reports an error; Taxilane asks Herdr at most once every 30 seconds after a failure.

**Taxilane's state in Herdr's sidebar.** Herdr's own state can't tell a finished agent from one whose turn ended while a background shell still runs, and its done/idle split depends on whether you looked at the pane. So Taxilane shows its own state in Herdr's agent sidebar, and you can switch agents from Herdr alone with the desktop app closed. Each Claude Code session in a Herdr pane is shown with Taxilane's state after its name, for example `claude · needs you`, `claude · done` or `claude · in background`, in the app's language (Preferences); while it works, Herdr's own name and state show, with the state in that language too (`working`, `idle`). Taxilane reports it with Herdr's display-only pane metadata (`herdr pane report-metadata`, Herdr 0.9.5 or newer): Herdr's own icon, state, waits and notifications don't change, and the name goes back to plain `claude` when the agent exits.

- Claude Code's `agent-state` hooks report, in the background, the state they record to the pane they run in, after each prompt, stop and notification, and clear it when the session starts and ends (a conversation that is compacted goes on, so its state stays), so each session shows its own state even when several share a worktree, and a finished agent reads done whether or not you viewed its pane. The hooks must be installed (`taxilane hooks install`); the desktop app isn't needed.
- After `needs you` or `in background`, that background report checks the pane every 5 seconds, for at most 12 hours: it goes back to Herdr's own state once you answer or dismiss the prompt, and shows `done` once the background shells end. A permission prompt resolved so fast that Herdr never showed it blocked stops reading `needs you` after about 10 seconds of work. A turn that ends while a subagent runs in the background also reads `in background`, although Herdr counts that wait as working. Moving the pane to another tab or workspace doesn't lose it. When a newer report of the same session starts checking, the older one stops: the newest is noted in `~/.taxilane/herdr-watches/`, in a file per session that is removed when the check ends. Where the background shells can't be listed, such as Windows, a finished turn reads `done`.
- A `claude` started by the pane's own agent (for example `claude -p` from a tool call) doesn't report to that pane.
- Other agents keep Herdr's own name and state, which is what Taxilane knows about them.
- If Herdr isn't installed or running, rejects the report or doesn't answer within 5 seconds, nothing is shown and nothing fails.

The same label is in Herdr's `state_text` token, and Taxilane colours it by state: the first time it reports to a pane, it adds this layout to the `config.toml` Herdr reads (`HERDR_CONFIG_PATH`, or the one in `$XDG_CONFIG_HOME/herdr/`, `%APPDATA%\herdr\` on Windows or `~/.config/herdr/`) and reloads it, so updating Taxilane is enough. It only does it once and never when your config already lays out the sidebar; if Herdr rejects the layout, Taxilane restores the file. A config Herdr already rejects for another reason is left as it is, and gets the colours at the first report after you fix it. A config that can't be written, such as one managed by Nix, is left as it is too: Taxilane notes it once in `~/.taxilane/logs/diagnostics.log` and adds the colours if it becomes writable. A linked `config.toml` stays a link, and if Herdr doesn't answer the reload, Taxilane tries again at the next report. Delete the block to go back to Herdr's layout, and Taxilane won't add it again. If the colours never showed up, delete `~/.taxilane/herdr-sidebar-colors` and Taxilane adds them at the next report. To add it by hand next to your own layout, copy it (each inline table on a single line) and run `herdr server reload-config`:

```toml
[ui.sidebar.agents]
rows = [
  ["state_icon", "machine", "workspace", "tab"],
  ["agent"],
  [{ token = "state_text", rules = [{ equals = "needs you", fg = "#f5a524", bold = true }, { equals = "te necesita", fg = "#f5a524", bold = true }, { equals = "done", fg = "#4ade80" }, { equals = "terminado", fg = "#4ade80" }, { equals = "in background", fg = "#60a5fa" }, { equals = "en segundo plano", fg = "#60a5fa" }, { equals = "working", dim = true }, { equals = "trabajando", dim = true }] }],
]
```

Don't use Herdr's "New worktree" (or `herdr worktree create`) for Taxilane projects: Herdr always places those checkouts in its own folder (`~/.herdr/worktrees/<repo>/<branch>`, or the `[worktrees] directory` of its `config.toml`), outside the project's worktrees folder, and Taxilane lists them with the Herdr origin.

**Rescue path: the Taxilane plugin for Herdr.** For worktrees created from Herdr anyway, by mistake or by an agent through Herdr's API, install the plugin once:

```bash
herdr plugin install CiroFeliu/Taxilane/integrations/herdr
```

The plugin is installed from the repository's default branch, `develop`, so it can be ahead of the released `taxilane`; its manifest's version is bumped to each Taxilane release's version right before that release. The plugin's manifest and notes live in [`integrations/herdr/`](https://github.com/CiroFeliu/Taxilane/tree/main/integrations/herdr) in the repository. On every worktree Herdr creates, it runs `taxilane hook herdr`, which provisions it like `taxilane provision` does: files from `.taxilane.json` and `.worktreeinclude`, your project's local files, reserved ports and `envFile`, a Docker Compose project name of its own with its own ports, and `GRADLE_OPTS`/`MAVEN_OPTS` that cap the build daemons' memory and idle time. When the repository has a Taxilane project and the worktree is outside its worktrees folder, it also shows a Herdr notification saying so and recommending creating worktrees from Taxilane.

The plugin also listens to `worktree.removed`: when you remove a worktree from Herdr ("Remove worktree" or `herdr worktree remove`) in a repository with a Taxilane project, `taxilane hook herdr` deletes its branch if Git considers it merged, and keeps it otherwise, the same as removing from Taxilane does. Run `herdr plugin update` to get this on an existing install.

The other way round needs no plugin: removing a worktree from Taxilane (the row's remove action, "Clean up", `taxilane clean --yes` or Claude Code's removal) also closes its Herdr workspace, and the agent running there, once the worktree is removed. The dialogs say beforehand which worktrees are open in Herdr; if Herdr isn't installed or running, nothing changes, and if closing the workspace fails, the removal still counts and a warning shows Herdr's message.

- The plugin runs `taxilane`, so it must be on the `PATH` of the shell you start Herdr from (Herdr's background server keeps that shell's environment; restart it with `herdr server stop` after installing `taxilane`). `herdr plugin log` shows each run with the files it copied, or the error.
- Herdr opens the new workspace a moment before the plugin runs; an agent you start instantly could find the files still being copied.
- The plugin doesn't type anything into the new workspace's shell. Its variables reach agents the usual way: Claude Code's `SessionStart` hook above, the `envFile`, or `direnv` (see below).

## Orca

[Orca](https://onorca.dev) is a desktop app for running coding agents in worktrees: it lists each repository's worktrees, opens terminals in them and shows which agent is working, waiting or done. Orca is optional: without it nothing changes. Taxilane works with Orca 1.4.243 or newer, found as `orca` (`~/.local/bin`, `/opt/homebrew/bin`, `/usr/local/bin`, the app bundle on macOS, then the `PATH`) or, on Linux, only as `orca-ide`, since `orca` there is usually GNOME's screen reader.

**Recommended flow.** Create the worktree from Taxilane, then use "Open in Orca" in its detail or its row's context menu, or `taxilane open <task id> --orca` from a terminal or an agent (`--agent <name>` picks another of the project's agents). Taxilane:

- starts Orca when it isn't running and waits up to 30 seconds for it;
- registers the repository with Orca when Orca doesn't know it, and, when Orca would hide worktrees it didn't create for that repository, sets that repository's "non-Orca worktrees" visibility to show them (no other repository's setting changes);
- focuses the worktree's terminal when Orca already reports a live agent in it (a finished turn counts), without typing anything;
- otherwise opens a new focused terminal in the worktree that runs the project's agent command with the worktree's environment (`env 'PORT=…' … claude -n <session name>`, or `$env:NAME = '…'; …` on Windows) and waits up to 10 seconds for Orca to report the agent, failing with the terminal and the command if it doesn't. The terminal stays open either way.

Taxilane runs the project's own command rather than Orca's agent launcher, whose default runs Claude with full access, and Claude sessions get the same `-n` name as in Herdr, so inter-agent messages reach them.

**Another session in the same checkout.** `taxilane open <task id | path> --orca --new` starts the agent in a new focused terminal even when one of the checkout's terminals runs a live agent, with the same environment and a session name ending in `-2`, `-3`…, for a checkout a worktree doesn't fit, such as the main checkout.

**Agent states.** While Orca is running, the desktop app and `taxilane status` show the state Orca reports for each agent: working, blocked (Orca's "waiting", for example on a permission prompt) or done, with `stateSource` `orca`. Orca's state wins over the one Claude Code's hooks record. Taxilane asks Orca once per refresh with `orca worktree ps`, never starts it for this, and after a failure or a closed Orca waits 30 seconds before asking again. Orca reports these states through its own agent hooks in `~/.claude/settings.json`, and it also recognizes an agent started in a new terminal without them. With the hooks off (`orca agent hooks off`, applied when Orca restarts), Orca loses track of a Claude whose terminal outlived a restart of Orca. Taxilane then falls back to Claude Code's session registry: "Open in Orca" finds that Claude through the terminal Orca gave its process (`ORCA_TERMINAL_HANDLE`) and focuses it instead of starting a second agent, an agent Taxilane starts counts as started once its session appears in the registry, and the agent's state comes from the registry (see [Agent states outside Herdr](#agent-states-outside-herdr)). Finding the terminal reads the process's environment, which Taxilane can do on macOS and Linux but not on Windows.

**Board, comment and links.** While Orca is running, Taxilane keeps each worktree Orca lists in step with its own view, on the desktop app's refresh, after "Open in Orca" or `taxilane open --orca`, after `taxilane hook orca setup`, after each of Claude Code's `agent-state` hooks (in the background, so the desktop app doesn't need to be open), and with [`taxilane orca sync`](guide/cli.md#orca):

- **Board status.** New worktrees go to `todo`, ones with an agent working, waiting for you or with unfinished work to `in-progress`, pushed (or inactive) ones to `in-review`, and merged ones to `completed`. Taxilane only writes the status when the worktree's state changes, so a card you move by hand stays put until then.
- **Comment.** The comment shows Taxilane's summary, such as `Taxilane: unfinished · 3 uncommitted changes · 2 commits not pushed`. It's only written while the comment is empty or still Taxilane's; a comment you type in Orca is kept.
- **Links.** With the GitHub CLI (`gh`) installed and signed in, a pushed branch's pull request is linked, and so is the issue a branch is named after (`123-login`, `issue-123` or `gh-123`) when it exists. A link already set in Orca is never replaced or cleared. Taxilane asks GitHub at most once every 10 minutes per worktree, counted across the app, the hooks and the command line.

The main worktree, worktrees Orca doesn't list and folder workspaces are left alone, and Orca is never started for this. A failed update never fails the action: the command line prints `taxilane: couldn't update <path> in Orca: …` and the app tries again on its next refresh.

**What the agent is doing.** With the states, Orca reports what each agent waits on, what it was asked and what it last said. The worktree's detail shows, under each agent Orca reports, the tool it waits on with its input (only while it's blocked, for example `Waiting on Bash: npm test` on a permission prompt), its prompt and its last message, each shortened to three lines, and `taxilane status --json` gives them in each agent's `activity`.

**Ports Orca sees.** Orca ties the ports listening on the machine to the worktree their process runs in, also for worktrees it only shows, such as Taxilane's. With the states, Taxilane reads them with one `orca ports --all` per refresh, under the same rules: the worktree's detail lists them after the ports Taxilane reserves, with the process and the address a dev server printed in an Orca terminal, and marks the reserved ports Orca sees listening; `taxilane status` adds `listening=<ports>` and its JSON `listeningPorts`.

**Origin.** Worktrees Orca created are labelled "Orca". A Taxilane worktree opened in Orca keeps its Taxilane label. While Orca can't be asked, worktrees inside the folder where Orca last created one, or `~/orca/workspaces`, are labelled "Orca".

**Worktrees created from Orca.** Orca creates its worktrees in its own folder with branches named `<git user>/<name>`. Prefer creating them from Taxilane. For the ones created from Orca anyway, add Taxilane to the repository's `orca.yaml`, as described in [Configuration](guide/configuration.md#orca): `taxilane hook orca setup` provisions them like `taxilane provision` and notes when they're outside the project's worktrees folder, and `taxilane hook orca archive` frees their emulator, simulator and idle Gradle daemons before Orca removes them.

**Removal.** Removing a worktree from Taxilane (the remove action, "Clean up", `taxilane remove`, `taxilane clean --yes` or Claude Code's removal) also closes its Orca terminals, and the agents in them, once the worktree is removed; a folder locked by those shells gets its terminals closed and the removal retried once. The dialogs and `taxilane clean`'s dry run say beforehand which worktrees have Orca terminals. If Orca isn't installed or running, nothing changes and Orca isn't started; if closing fails, the removal still counts and a warning shows Orca's message.

**Computer use.** Orca's computer use is its `orca computer` command, which the agent runs from its shell to click, type and press keys in another app's window. With Taxilane's [hooks](#claude-code) installed, Claude Code takes the machine's [desktop turn](guide/cli.md#desktop) for the worktree before each `orca computer` command that acts on the desktop, renewing it while the agent keeps acting, and the turn is released when the response ends, as for any other computer use. While another worktree holds the turn, or others wait for it, the command is blocked and the agent is told who holds the desktop until when and to wait for it with `taxilane desktop acquire --wait` in the background. The commands that only look (`capabilities`, `permissions`, `list-apps`, `list-windows`, and `get-app-state` without `--restore-window`) never need the turn. Other agents in Orca, such as Codex, don't run Taxilane's hooks and only get the rule from the [workflow guide](#taxilanes-workflow-rules).

**Emulators.** In a repository with the [emulator provider](guide/providers.md#android-emulator), starting a worktree's emulator (`taxilane emulator start`, or Start in the app) while that worktree is open in a running Orca also shows the emulator in the worktree's emulator view in Orca, with live video, even when it runs without a window. Opening a worktree in Orca while its emulator runs shows it there too, and the agent's terminal stays in front. Taxilane never starts Orca or the emulator for this, and if Orca can't show it the start or the open still succeeds (`taxilane emulator start` says why on standard error). Orca only adds the emulator view to a worktree that already has a tab: after starting the emulator in a worktree without terminals in Orca, open one there and start it again, or open the worktree with Taxilane. Stopping the emulator needs nothing from Orca: its view keeps the last frame until the next start shows it live again. Close Orca's emulator tab rather than using it to stop the emulator. A tab opened from Orca's own "+" menu, where you pick the device by hand, shuts the emulator down when you close it. Taxilane then shows it as stopped, and `taxilane emulator start` boots it again.

**iOS simulators.** In a repository with the [iOS simulator provider](guide/providers.md#ios-simulator), the worktree's simulator is shown in its Orca emulator view the same way: when `taxilane simulator start` (or Start in the app) boots it while the worktree is open in a running Orca, and when the worktree opens in Orca while its simulator is booted. Shutting the simulator down needs nothing from Orca either. Orca's view shows one device per worktree. When a worktree's simulator is booted and it also has a running emulator or holds an Android physical device, Taxilane shows one of them with Orca 1.4.305 or newer: the one just started or acquired, and, when the worktree opens, the physical device, else the emulator. The other one keeps running, and starting it again shows it. Orca versions before 1.4.305 shut down the simulator they were showing when another device is shown in that worktree, so with them, or when Orca's version can't be read, Taxilane shows neither and says why (`orcaView: skipped` for a start or an acquisition, and a note from the command line and the app's message for an open). On those versions, picking another device by hand in the view of a worktree that shows its simulator also shuts that simulator down. On any version Orca shuts down a simulator it booted itself, for example from its device picker, when another device takes its place. `taxilane simulator start` boots it again.

**Multirepos.** In a multirepo folder, `taxilane open <id> --orca` and the group header's "Open all in Orca" open every worktree of the group under its own Orca repository, and `taxilane open --orca` and "Open multirepo agent in Orca" run the multirepo agent in Orca's workspace for the multirepo folder. A folder that isn't a Git repository needs a one-time setup in Orca's app first; see [Multirepos and groups](guide/multirepo.md#groups). While Orca reports an agent in that workspace, the multirepo view shows its state as for a worktree's agent.

## Herdr app

The [Herdr desktop app](https://herdr.dev) is Herdr's window app: spaces with tabs of terminals, run by its own server, herdr-core. It shares nothing with Herdr in the terminal (its own server, settings in `~/.config/herdr-app` and worktrees folder), so Taxilane treats it as a third runner. It's optional: without it nothing changes. Taxilane finds its two commands, `herdr-app` (the window) and `hc` (herdr-core), on the `PATH` or in `~/.local/bin`.

**Recommended flow.** Create the worktree from Taxilane, then use "Open in Herdr app" in its detail, its row's context menu, the command palette, the tray or the menu bar, or `taxilane open <task id> --herdr-app` from a terminal or an agent (`--agent <name>` picks another of the project's agents). Taxilane:

- starts the app when its window isn't running and waits up to 30 seconds for it to accept commands, failing without changing anything if it doesn't;
- focuses the agent when a terminal the app shows in the worktree's folder reports an agent status, without typing anything; with several agents there, the desktop app focuses the terminal of the one that needs you first;
- otherwise opens a new tab in the worktree's open space, or a new focused space named after the worktree when it has none, running the project's agent command with the worktree's environment, and waits up to 10 seconds for herdr-core to report the agent, or for Claude Code's session registry to show its session, failing with the terminal and the command if neither does. The terminal stays open either way.

Claude sessions get the same `-n` name as in Herdr and Orca, so inter-agent messages reach them. `taxilane open --herdr-app --json` reports `herdr_app` (`opened`, `started-agent` or `focused`), the agent's `terminal`, `agent` and `session_name`.

**The worktree's environment.** The app's commands take a program to run but no environment, so the agent runs behind an `env` prefix: `/bin/sh -c "PORT='…' … claude -n <session name>"`, or `powershell.exe -NoExit -Command "$env:PORT = '…'; …"` on Windows. Only the agent gets the variables: the shell the app leaves open after the agent exits doesn't have them, as in Orca. Run `eval "$(taxilane env)"` there, or use the `envFile` or `direnv`, when you need them in that shell.

**Another session in the same checkout.** `taxilane open <task id | path> --herdr-app --new` starts the agent in a new tab of the checkout's space even when one of its terminals runs a live agent, with a session name ending in `-2`, `-3`…, for a checkout a worktree doesn't fit, such as the main checkout.

**Agent states.** While herdr-core is running, the desktop app and `taxilane status` show the state the app reports for each agent in a worktree: working, blocked (also when the agent reports an error), done or idle, with `stateSource` `herdr-app`. A worktree whose agent is blocked or done is listed under "Waiting for you", and clicking the agent focuses its own terminal in the app, even when other agents run in other terminals of the worktree. Taxilane reads herdr-core once per refresh for all projects with `hc ls --json`, matches terminals to worktrees by folder, and never starts herdr-core or the window for this: it first checks that herdr-core's socket accepts connections. After a failed read it waits 30 seconds before asking again. An agent that `cd`s out of its worktree is no longer matched to it. A terminal in a subfolder belongs to its worktree, or to the main checkout, and opening it focuses that terminal too; one in a checkout nested inside (a folder with its own `.git`) doesn't.

**Removal.** Removing a worktree from Taxilane (the remove action, "Clean up", `taxilane remove`, `taxilane clean --yes` or Claude Code's removal) also closes its Herdr app space and the agents in it once the worktree is removed: with the window running, the space is closed (`herdr-app do space.close`); without it, herdr-core ends the worktree's terminals (`hc kill`). A folder locked by those shells gets them closed and the removal retried once. The dialogs and `taxilane clean`'s dry run say beforehand which worktrees have Herdr app terminals. If herdr-core isn't running, nothing changes and nothing is started; if closing fails, the removal still counts and a warning shows the app's message.

**Worktrees made in the app.** The app's own "New worktree" puts checkouts in its worktrees folder, `<folder>/<repository>/<branch>`, where `folder` is `worktrees.directory` in the app's `settings.json` (`~/.herdr/worktrees` when it isn't set, the same default as Herdr in the terminal). While Taxilane's desktop app runs, it checks that folder on the hidden window's refresh interval (15 seconds by default) and needs nothing installed in the app:

- a new checkout of a repository with a Taxilane project is provisioned like `taxilane provision` does, on the check after the one that first sees it, unless Taxilane already provisioned it (Herdr's plugin, `taxilane new` or `taxilane provision`); a repository you haven't approved gets its files but not its post-creation commands;
- when a checkout it saw is gone and Taxilane didn't remove it, its branch is deleted if it's merged into the project's main branch, and kept otherwise, only while **Delete merged branches of worktrees removed in the Herdr app** is checked in Settings, under **Tools** (shown when the Herdr app is installed, off by default, saved as `herdrAppDeletesMergedBranches` in `~/.taxilane/settings.json`); while it's unchecked, Taxilane only stops tracking the checkout. A branch you keep when removing a worktree from Taxilane is never deleted, however long the desktop app stays closed, and a repository folder Taxilane can't read doesn't count as its checkouts being removed;
- what it saw is kept in `~/.taxilane/herdr-app-worktrees.json`, so checkouts made or removed while Taxilane was closed are handled when it next starts. The first start only records what's already there.

Failures and kept branches go to the diagnostics log; the worktree's "Provisioned files" section shows anything missing, as for any worktree. Rows and `taxilane status` show these worktrees' origin as "Herdr app" (`origin=herdr-app`). When the app and Herdr in the terminal share the folder, the origin is the Herdr app if it's the runner in use, and Herdr otherwise. Checkouts on the app's remote machines aren't covered.

**Multirepos.** In a multirepo folder, `taxilane open <id> --herdr-app` and the group header's "Open all in the Herdr app" open every worktree of the group as above, reporting each one, and `taxilane open --herdr-app` and "Open multirepo agent in the Herdr app" run the multirepo agent in a space for the multirepo folder.


## Choosing the runner

Herdr, Orca and the Herdr app are all first-class runners. Choose the one you use in the desktop app's Settings, under **Tools** → **Default runner**, which lists the installed ones; it's saved in `~/.taxilane/settings.json`, so `taxilane` uses it too. The runner in use is the one you chose while it's installed; otherwise it's the first installed of Herdr, Orca and the Herdr app, and Herdr when none is. It decides:

- what a worktree's main open action, the Worktree menu's open item and its shortcut (Cmd+O on macOS, Ctrl+O elsewhere) open in, and what the guided tour offers;
- which runner comes first in a worktree's detail, its row's context menu, a group's header and the multirepo agent's menu (the others stay available, in the order Herdr, Orca, Herdr app);
- where the "New change" selector starts;
- where `taxilane open <target>` opens when you pass none of `--herdr`, `--orca` and `--herdr-app`;
- which runner the workflow rules below name: `taxilane open <id> --orca` when Orca is in use, `--herdr-app` when the Herdr app is.

Versions of Taxilane older than the Herdr app runner can't read a settings file that records the Herdr app as the runner, and fall back to every default setting. Before going back to one, choose Herdr or Orca as the default runner.

## Taxilane's workflow rules

Agents that work in Taxilane's worktrees tend to break its flow: they switch the branch of the worktree a session starts in, create worktrees outside `taxilane`, type into another session's terminal or clean worktrees without asking. The rules that follow from how `taxilane` works are kept in one catalog, versioned with the binary, in four topics: `worktrees`, `parallel`, `resources` and `cleanup`. They are defaults: every output says that the project's `AGENTS.md` and your own instructions take precedence. Personal or team preferences (code style, commits, pull request format or reviewers) are not part of it; the one rule about pull requests points to a fact Taxilane records: open them against the branch [`taxilane base`](guide/cli.md#base) prints.

- **Claude Code** gets the short subset, adapted to the session, from the [`SessionStart` hook](#claude-code) (at most twelve lines, ending with a pointer to the rest): the rule about the main checkout or the worktree, opening sessions with `taxilane open --herdr --no-focus` (or `--orca`, or `--herdr-app`), after the [runner in use](#choosing-the-runner), and messaging them only when that runner is available (Herdr answering, or Orca or the Herdr app installed), one line for devices (emulator, iOS simulator, Google's `android` CLI, agent-device and Flutter) and one for dependencies (node, python and `flutter pub get`), each with only the parts the repository's providers need and a pointer to `taxilane guide resources` for the full rules, one line pointing to `taxilane headless start` when it declares the desktop app, one line saying to run heavy builds and tests through `taxilane build run -- <command>`, and asking before `taxilane clean --yes`. Rules about rare actions stay out of it and are told when they happen: `taxilane new` prints the commit a new branch starts at, and Claude's computer use (its own tools or `orca computer`) takes the [desktop turn](guide/cli.md#desktop) through the `PreToolUse` hook, which only stops it, explaining how to wait, when another worktree holds the turn. A heavy build (Gradle, Maven, `xcodebuild`, `swift build` or `swift test`) run outside the [build turn](guide/cli.md#build) anyway is turned away by the `PreToolUse` hook with the `taxilane build run --` command to run instead. A backend session gets no rule about the desktop, emulators or simulators.
- **Any agent** can read all of it with `taxilane guide [<topic>]`: the rules that apply where it runs first, then the ones that don't, each marked with what it needs. `taxilane guide --plain` prints every rule without looking at the directory, so it also works outside a repository.
- **Agents without hooks** (Codex, Gemini CLI, Cursor) get a minimal block in the `AGENTS.md`-style file they read, which only says to run `taxilane guide`, so the rules always come from the installed binary:

    ```bash
    taxilane guide install --agent codex      # ~/.codex/AGENTS.md (or $CODEX_HOME/AGENTS.md)
    taxilane guide install --agent gemini     # ~/.gemini/GEMINI.md
    taxilane guide install --project          # the current worktree's AGENTS.md, which Cursor reads
    taxilane guide install --file <path>      # any other file
    taxilane guide status                     # installed, outdated or missing in each of them
    taxilane guide uninstall --agent codex
    ```

    The block sits between `<!-- taxilane:guide v1 -->` and `<!-- /taxilane:guide -->`; everything else in the file is kept byte for byte, installing again never duplicates it and an older block is replaced. It shows what it will write and asks `[y/N]` unless `--yes` is given. Cursor keeps user rules in its settings, not in a file, so for it use `--project` or `--file`. Claude Code isn't an `--agent`: it has the hook, and a block in the project's `AGENTS.md` (which Claude Code reads through `CLAUDE.md`) would give it the rules twice, which `taxilane guide status` warns about.

### Migrating your own instructions

If your `AGENTS.md` already repeats these rules, run `taxilane guide --migrate --file <path>` and give its output to your agent. It prints every rule with its id and asks the agent to list what the file repeats, propose removing it and show the diff without applying anything until you confirm. The command doesn't read or write the file. `taxilane guide install` and `status` also warn when the file mentions `taxilane new`, `taxilane open` or `taxilane clean` outside the block, and never change that text. For a repository's `AGENTS.md`, do the same through a pull request.

### Linked settings and instructions files

`taxilane hooks`, `taxilane guide`, `taxilane migrate`, `taxilane uninstall` and the desktop app write a linked file where its links end, and keep the links. The text before the confirmation names both ends.

- **Your own files** (`~/.claude/settings.json`, `~/.codex/AGENTS.md`, `~/.gemini/GEMINI.md`) can lead anywhere, such as a dotfiles repository.
- **A repository's files** (`--project`, or `--file` inside a repository) can only lead to a file of the same worktree, outside its `.git`. A repository may come from someone else, and a link in it could take the write to any of your files. A worktree's file linked to the main checkout is refused too: run the command in the main checkout.

Taxilane changes nothing and says why when the link is refused or broken, and when the file can't be written (such as one managed by Nix) or read as UTF-8 text.

## Cursor

Cursor's parallel agents run the setup commands in `.cursor/worktrees.json` inside each new worktree. Provision it there:

```json
{
  "setup-worktree": ["taxilane provision"]
}
```

Add your other setup commands (`npm ci`, …) after it. Cursor creates and names the worktree itself; Taxilane lists it as created elsewhere. Setup commands don't leave variables in the agent's shell, so for the per-worktree environment declare an `envFile` (provisioning writes it) or start commands with `eval "$(taxilane env)" && …`.

## Codex

Codex's local environments run a setup script when it creates a worktree for a new thread. Use `taxilane provision` as (or at the start of) that script. Codex's documentation doesn't say which directory the script runs in; if it isn't the new worktree, pass its path: `taxilane provision <worktree path>`. This recipe hasn't been verified with Codex yet. As with Cursor, use an `envFile` or `eval "$(taxilane env)"` for the per-worktree environment.

## Any other agent or tool

- **Let Taxilane create the worktree, then start the agent in it:**

    ```bash
    cd "$(taxilane new TASK-123)" && codex
    ```

- **The tool creates the worktree and can run a command afterwards:** run `taxilane provision <worktree path>` (or plain `taxilane provision` from inside it).
- **Per-worktree environment in your own shell:** with [direnv](https://direnv.net), commit an `.envrc` containing `eval "$(taxilane env)"`; every worktree loads its own values when you `cd` into it. Without direnv, run `eval "$(taxilane env)"` yourself.
- **Clean up whatever accumulated, from any tool:** `taxilane clean` lists merged worktrees and worktrees whose folder is gone; `taxilane clean --yes` removes them.
