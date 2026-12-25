## ADDED Requirements

### Requirement: Pending sessions are checked one by one
While the desktop app isn't running, a check of the pending sessions SHALL only decide on the ones it has read whose grace period has ended. A session scheduled, or scheduled again, during the check SHALL stay pending for the next one. A session that no longer exists SHALL be removed without notifying. A session that can't be read SHALL NOT stop the others from being notified; it SHALL be tried again until 30 seconds after its grace period, and then removed without notifying.

#### Scenario: Scheduled during a check
- **WHEN** a session becomes blocked and is scheduled while another one is being checked, and stays blocked
- **THEN** it is notified after its own grace period

#### Scenario: Another session's check
- **WHEN** a session is working at the moment another one's grace period ends, 1 second after being scheduled, and is blocked when its own ends
- **THEN** it is notified

#### Scenario: Session gone
- **WHEN** the grace period of a pending session ends and its record or its worktree no longer exists
- **THEN** it is removed from the pending sessions and no notification is shown for it

#### Scenario: One session can't be read
- **WHEN** two blocked sessions are due and the worktree of one of them can't be read
- **THEN** the other one is notified and the unreadable one stays pending

#### Scenario: Readable again in time
- **WHEN** a blocked session couldn't be read when its grace period ended and can be read 2 seconds later
- **THEN** it is notified

#### Scenario: Never readable
- **WHEN** a pending session still can't be read 30 seconds after its grace period
- **THEN** it is removed from the pending sessions and no notification is shown for it
