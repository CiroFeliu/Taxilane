## Context

`PendingAgentNotifications.notifyDue()` reads the pending entries, observes each session without holding the file's lock (it asks Herdr and lists processes), and then updates the file under the lock with `AgentNotificationTracker.advance`. The tracker drops every pending entry in scope that wasn't observed. That is what removes a session whose record is gone, but the scope was built from the entries in the file at the time of the update, including the ones nobody had observed.

An exception while observing one session ends `notifyDue()`, and `AgentNotificationHook.notifyPending` ends the process.

## Goals / Non-Goals

**Goals:**
- No entry is removed without having been checked.
- One unreadable session doesn't affect the others, nor stay in the file forever.

**Non-Goals:**
- Telling a damaged record from a missing one. `AgentSessionStore.list` skips records it can't decode, and they are written atomically, so a check never sees one half written.
- Changing `AgentNotificationTracker`, which the desktop app shares.
- Entries left by a `notify-pending` process that was killed: the next check that runs removes or notifies them.

## Decisions

**An entry is matched by its whole value, not by its key.** Scheduling a session again changes its `sinceMillis`, so the entry is a new one and the previous observation doesn't decide on it. Matching by session would remove a session seen working that stopped right after. Holding the lock during the observation was discarded: Claude Code's hooks would wait for Herdr.

**Only the entries whose grace period has ended are observed.** Before, any due entry made the check judge all of them. With the retries of an unreadable session that would happen every 2 seconds.

**Gone and unreadable are told apart by the exception.** A session store that answers without the session means it is gone, and its entry is removed as today. An exception while observing means it couldn't be read.

**An unreadable session is tried again every 2 seconds, until 30 seconds after its grace period.** Removing it at once would lose a valid notification over a passing error, and keeping it without a limit would leave it in the file. The retries fit in the 30 rounds of `notify-pending`. An entry already older than the limit gets a single attempt: a notification that late is of no use.

The barrier is the regression tests. No general rule can tell that a read outside a lock is stale.

## Risks / Trade-offs

- [A session unreadable for more than 30 seconds loses its notification] → Before, it lost it too, along with everyone else's.
- [Two `notify-pending` processes check the same entry] → As today, the update under the lock lets only the first one notify.
