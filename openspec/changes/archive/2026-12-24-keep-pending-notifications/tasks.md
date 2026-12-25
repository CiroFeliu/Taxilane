## 1. Regression tests

- [x] 1.1 Test that a session scheduled, or scheduled again, during a check stays pending and is notified later; see it fail
- [x] 1.2 Test that an unreadable session doesn't stop the others, is tried again and is removed after the limit; see it fail
- [x] 1.3 Test that a session isn't judged before its own grace period ends; see it fail

## 2. Fix

- [x] 2.1 Decide only on the entries read whose grace period has ended, in `PendingAgentNotifications`
- [x] 2.2 Keep unreadable sessions until the limit

## 3. Documentation

- [x] 3.1 Update `docs/architecture/notifications.md` and its translation
- [x] 3.2 Remove the item from both roadmaps

## 4. Validation

- [x] 4.1 Run the tests with coverage, detekt and the ratchet
- [x] 4.2 Run the code review and fix what holds up
