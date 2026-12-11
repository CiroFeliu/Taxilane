# Proposal

## Why

Taxilane's notifications don't know about the Herdr desktop app. The desktop app already detects agents running in it (`hc ls --json`), but marks them with no runner, so it notifies for them even while the app's own window plays a sound and shows its toast: the user is alerted twice. With the window closed, the app's core keeps the agents running and nobody alerts the user at all when Taxilane's desktop app is closed too, since the command line's pending notifications only look at Herdr TUI. The Herdr app runner should match Herdr TUI here, as the roadmap's "The Herdr app, beyond opening worktrees" asks.

## What Changes

- A new runner for notifications, the Herdr app: an agent the app reports (desktop app) or a Claude session running in one of the app's terminals (command line) is marked with it.
- Taxilane stays silent for those agents while the app notifies by itself: its window is running and its alerts are on (`sounds.enabled` in the app's `settings.json` isn't `false`).
- Taxilane notifies for them when the app can't: the window is closed (the core keeps the agents alive) or its alerts are off.
- The command line's pending notifications read the app's terminals as well as Herdr TUI's agents, so the rule above applies with the desktop app closed.

## Capabilities

### New Capabilities

### Modified Capabilities
- `agent-notifications`: "Never double the runner's own notification" covers the Herdr app, which notifies while its window runs with alerts on.

## Impact

- `core`: `AgentRunner`, `RunnerNotifications`, `observedAgents`, `PendingAgentNotifications`, `CachedRunnerNotifications`, `notificationPorts`, a new reader of the app's `settings.json`.
- `cli`: `AgentNotificationHook` gets the Herdr app reader.
- `desktopApp`: no code change beyond the shared ports; its notifications follow the new runner through `observedAgents`.
- Docs: roadmap (remove the bullet, add the alerts-off check).
