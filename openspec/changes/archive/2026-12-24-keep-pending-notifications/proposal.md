## Why

While the desktop app is closed, `taxilane hook notify-pending` checks the sessions in `~/.taxilane/notifications/pending.json`. Three cases go wrong:

- A session scheduled while others are being checked is removed without having been checked, so its notification is lost.
- A session still in its grace period is judged when another one's ends. If it is working or in background at that moment, its entry is removed and its notification is lost.
- When the session of one entry can't be read, for example because its worktree's `.git` file isn't readable, the whole check stops. No session is notified and every entry stays in the file, on every run while the error lasts.

The roadmap describes another problem: that an entry whose session record is gone stays forever. It doesn't happen. The first check after the grace period removes it, also when the worktree was deleted. An existing test covers it, and running the use case with the real stores in a temporary folder confirmed it.

## What Changes

- A check only decides on the entries it has read whose grace period has ended. One added or scheduled again meanwhile stays pending for the next check.
- A session that can't be read no longer stops the others. Its entry is tried again for up to 30 seconds after its grace period, and then removed without notifying.
- The mistaken item is removed from the roadmap.

## Capabilities

### New Capabilities

### Modified Capabilities
- `agent-notifications`: what happens to a pending session that is scheduled during a check, can't be read, or no longer exists.

## Impact

- `core`: `PendingAgentNotifications`.
- `docs/architecture/notifications.md`, `docs/roadmap.md` and their Spanish translations.
- No change in the format of `pending.json` or in the desktop app's own notifications.
