# Agent notifications

Taxilane shows a system notification when an agent stops working because it needs the user, or because it is done, and nothing else: no notification per event, no sound of its own, no floating window. The worktree's row and the menu bar menu stay the main signal; the notification is for when the user is looking elsewhere.

## When a notification is shown

The rules live in `core`, in the pure `AgentNotificationTracker.advance`, which both the desktop app and the command line call with what they observed:

- Only a change from working, or from in background, to blocked or done counts. A Claude agent whose turn ended while commands it launched with `run_in_background` still run is in background, not stopped, so the end of its turn doesn't notify; the change that follows once its last background command ends does. The same goes for a turn that ends while a subagent runs in the background.
- An agent seen for the first time, a repeated state and any other change (blocked to done, idle to done) never notify.
- The change waits 8 seconds and is confirmed by reading the agent again. An agent that is working or in background again by then, as between chained turns and subagents, or that is gone, is dropped.
- A confirmed agent is silent when its Herdr pane is focused, when its switch in Settings is off (Blocked is on by default, Done is off), or when its runner notifies that change by itself.
- Everything confirmed together makes one notification that counts the agents and lists them, blocked ones first; clicking it opens the first one's worktree.

### Runners that already notify

To avoid doubling a notification, Taxilane reads the runners' own settings, read-only and cached for a minute:

- Herdr notifies on the desktop when `[ui.toast] delivery` is `terminal` or `system` in its `config.toml`; Taxilane then leaves the agents in Herdr panes to Herdr.
- Orca keeps its settings in its private SQLite database (`profiles/<profile>/profile-state.db`). Its `notifications` decide whether it notifies agents that need input (`agentNeedsInput`, which follows `agentTaskComplete` when unset) and agents that finish (`agentTaskComplete`). When the database can't be read, Taxilane assumes Orca's defaults and stays silent for Orca's agents.
- The Herdr app plays a sound and shows its own toast while its window is running, unless `sounds.enabled` is `false` in its `settings.json` (under `HERDR_APP_HOME`, or `~/.config/herdr-app`). Taxilane then leaves the agents in the app's terminals to the app; with the window closed, while `hc` keeps them running, it notifies for them. It checks the window (`herdr-app status`, bounded to a few seconds) every few seconds rather than every minute, since it opens and closes often.

## Who observes the agents

- **Desktop app.** `AgentNotificationWatch` is fed by `WorktreeBoard` after every agent detection, and asks the board for one more detection when a change's grace period ends. While the window is hidden and a switch is on, the board keeps detecting agents at the refresh cadence's unfocused interval, without reading Git or devices.
- **Command line, while the app is closed.** `taxilane hook agent-state` sees Claude's transition between the session's previous record and the new one. It adds the session to `~/.taxilane/notifications/pending.json` and starts `taxilane hook notify-pending` in the background, so Claude Code isn't delayed (see [Background commands](#background-commands)). That process waits for the grace period, rebuilds each session's state from the session store, Herdr and the Herdr app's terminals, and notifies once for everything due. A session whose `claude` process has a background shell is in background: it isn't notified, and its record is rewritten as `background` (if no hook wrote it meanwhile), so the hook's next `Stop` sees a change from in background and schedules the notification. A turn that leaves a subagent running is recorded as in background by the hook itself, so nothing is scheduled for it. If the app has started meanwhile, it drops what is pending. Each check only decides on the sessions it has read whose grace period has ended: one scheduled meanwhile waits for the next check, one whose record is gone is dropped, and one that can't be read is tried again for up to 30 seconds after its grace period without holding back the others.

## Background commands

The command line leaves slow work to another `taxilane` it starts and doesn't wait for: `hook notify-pending`, `hook herdr-state` and `orca sync`. `SelfCommandLauncher` starts it from the installation it runs from:

- In the packaged app, with the app's own launcher (`jpackage.app-path`), since jpackage leaves no `bin/java` in the bundled runtime on macOS and Linux.
- On a JVM started directly (a JDK in development, or the `java.exe` that `taxilane.cmd` runs on Windows), with that JVM's `java` and class path.

One that can't start never fails the command that asked for it: the failure goes to the diagnostics log, naming the command without its arguments.
The command line runs with `java.awt.headless`, so drawing a notification's badge doesn't show Taxilane in the Dock.

## How each system shows it

`SystemNotifier` is the port, and `notificationPorts` picks the adapter for the host:

| System | Mechanism | Click |
|---|---|---|
| macOS | `Taxilane Notifications.app`, a small Swift helper bundled in the app's resources, posts through `UNUserNotificationCenter` under Taxilane's name. | macOS relaunches the helper, which writes an `open-worktree` request into `~/.taxilane/app-requests` and opens Taxilane. |
| Linux | `notify-send --action … --wait`. Without `notify-send`, nothing is shown. | The app reads the action from `notify-send`'s output. The command line posts without an action. |
| Windows | A notification-area icon (`java.awt.TrayIcon`). | The icon's action listener. The command line doesn't notify on Windows. |

Each notification carries a badge drawn by Taxilane, `RenderedNotificationImages`: amber with "!" when the agent needs the user, green with a check mark when it is done, with the agent's initial or, for several agents, how many. It is drawn once into `~/.taxilane/notifications/images` and attached to the macOS notification (macOS keeps the app's icon on the left and shows the badge as a thumbnail) or passed as `notify-send`'s icon. Vendors' logos aren't used. Where it can't be drawn, the notification goes without it.

The first notification on macOS asks for permission; the choice is kept in System Settings, under Notifications, as "Taxilane". The JVM's own tray notifications aren't used on macOS: they go through the deprecated `NSUserNotificationCenter`, aren't shown on current macOS and don't report clicks.

The helper is built by the `buildNotifier` Gradle task with `swiftc` on macOS (skipped elsewhere), signed with the app's Developer ID identity when one is given and ad hoc otherwise, and placed in Compose's app resources, so `./gradlew :desktopApp:run` uses it too.
Compose's packaging loses the execute bits of the app resources, so the step after `createDistributable` gives them back to the helper and to the transition `shogun` command, and fails the build when any other Mach-O binary or `#!` script in the resources is left without its bit.
The release smoke test checks the installed helper with `taxilane doctor --json`.

Posting never shows an error: when the helper can't be started or exits with a code other than 0 (2 wrong arguments, 3 permission denied, 4 posting failed), the failure goes to the diagnostics log, from the app and from the command line.

## Opening the worktree

A click goes through the same request the command line uses: `AppRequest` with the action `open-worktree`, a project and a worktree path. `taxilane app <path>` sends it too when the path is inside a linked worktree. The app shows its window and reveals the worktree in "All worktrees", or shows the project when the worktree no longer exists. Older apps ignore the action.
