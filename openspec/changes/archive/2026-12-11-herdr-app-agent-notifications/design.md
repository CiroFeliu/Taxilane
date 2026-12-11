# Design

## Context

- `AgentNotificationTracker` skips an agent when `RunnerNotifications.notifies(runner, state)` says its runner already notifies for that state. Runners today: `HERDR` (TUI, from `[ui.toast] delivery` in Herdr's config) and `ORCA` (from Orca's settings), read and cached for a minute by `CachedRunnerNotifications`.
- The desktop app detects Herdr app agents through `HerdrAppAgentReader` (`hc ls --json`) and merges them with `AgentStateSource.HERDR_APP`, but `observedAgents` maps that source to no runner, so Taxilane notifies for them unconditionally.
- The command line's `PendingAgentNotifications` observes Claude sessions reported by Claude Code's hook and asks only Herdr TUI (`herdrAgents`) for their runner and focus. A Claude session in a Herdr app terminal is observed with no runner, so it notifies too.
- The Herdr app's own alerts, from its bundled documentation (`~/.config/herdr-app/AGENTS.md`, `settings.json` section): "When an agent needs the person, or finishes while they aren't looking at it, Herdr plays a sound and (unless they're looking) posts a toast that goes there when clicked", configured by `sounds: { enabled, done, blocked }` in `settings.json` under the app's home (`HERDR_APP_HOME`, default `~/.config/herdr-app`). The toast is drawn inside the window; the window being the app (`herdr-app status` succeeds), while terminals run on in `hc` with the window closed.

## Goals / Non-Goals

**Goals:**
- One alert per agent change for agents in the Herdr app: the app's while its window runs with alerts on, Taxilane's otherwise.
- The same rule in the desktop app and in the command line's pending notifications.

**Non-Goals:**
- Skipping the notification for the agent selected in the app when its alerts are off (the TUI's "focused" rule). With alerts on Taxilane is silent anyway; with them off, the app's status (`herdr-app status` `agent`) would say which agent is selected but not whether the window is in front. Left for later if it proves noisy.
- Agents other than Claude from the command line: the pending flow only knows the sessions Claude Code's hook reports, for every runner.
- The app's remote machines.
- Changing the provisioning of the app's worktrees or how opening focuses an agent (other changes own them).

## Decisions

1. **A third runner, `AgentRunner.HERDR_APP`.** `observedAgents` maps `AgentStateSource.HERDR_APP` to it, after `herdrPaneId` (TUI wins when an agent is in both). Alternative: treat the app as `HERDR` — rejected, the two read different settings and an agent may run in either.

2. **The app notifies while its window runs and its alerts are on.** `RunnerNotifications` gains `herdrApp: Set<AgentState>`, `STOPPED_STATES` when `HerdrAppClient.windowRunning()` and the alerts are on, empty otherwise. Ciro chose this over always notifying except for the selected agent, and over a new setting.
   - Deviation from the TUI precedent: Herdr TUI's in-app toasts (`delivery = "herdr"`) don't silence Taxilane, but the app's toast comes with a sound, which reaches the user with the window behind others, as a system notification would.
   - With the window closed nobody alerts, so Taxilane notifies; this is where it adds value.

3. **Alerts on unless `sounds.enabled` is `false`.** A new `HerdrAppSettingsFile` reads `settings.json` under `HERDR_APP_HOME` or `~/.config/herdr-app`. A missing or unreadable file, or a missing key, means on: the app's default. Whether turning alerts off also hides the in-window toast isn't documented; this assumes it does (so Taxilane takes over) and the roadmap gets a check for it.

4. **Read through `CachedRunnerNotifications`.** It takes the app's window check and its alerts setting, and `notificationPorts` builds them from a `CliHerdrAppClient` and the settings file, so both the desktop app and the command line get them. The window opens and closes at any time, so it is checked every 5 seconds rather than with the minute's cache of the other runners' settings, which would leave an agent silent for up to a minute after the window closes; the check is bounded to 5 seconds and a window that doesn't answer counts as closed. The desktop app only reads runners while a change is pending, so `herdr-app status` only runs then.

5. **The command line observes the app's terminals.** `PendingAgentNotifications` takes `herdrAppTerminals: suspend () -> List<HerdrAppTerminal>` (default empty, like `hasBackgroundShells`) and, when a session isn't in Herdr TUI, marks it `HERDR_APP` if a live terminal's folder is inside its worktree (compared canonically) and its agent and state are the session's, so another agent of the same kind in the app, still working, doesn't silence a session running elsewhere. In the desktop app an agent is marked `HERDR_APP` whenever an app terminal of its name runs in its worktree, even when a more urgent state from Claude Code's hook wins (`RunningAgent.herdrAppTerminal` is set, the field the exact-focus change added), since the app alerts for it all the same. `AgentNotificationHook` passes `HerdrAppAgentReader(client)::read`, which already times out and backs off. Alternative: always notify from the command line — rejected, it would double the app with Taxilane's desktop app closed.

## Risks / Trade-offs

- [The assumption about alerts off is wrong: the toast still shows] → Taxilane notifies on top of the toast, with no sound from the app; the roadmap's check settles it.
- [A user who keeps the app's window open but hidden and relies on system notifications loses them] → they hear the app's sound; turning the app's alerts off gives Taxilane's back.
- [`herdr-app status` is slow] → read only while a change is pending, cached for a minute; a failure counts as the window not running, so Taxilane notifies rather than staying silent.
