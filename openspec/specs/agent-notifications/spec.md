# agent-notifications Specification

## Purpose
Tells the user, with a system notification, when an agent stops working because it needs them or because it is done, only on that change and without doubling what its runner already says, so a blocked agent isn't missed while the user looks elsewhere.

## Requirements

### Requirement: Notify only when an agent stops working
The system SHALL show a system notification when an agent it knew as working or in background becomes blocked or done. An agent in background SHALL NOT count as stopped: a change from working to in background SHALL NOT notify. Any other change of state, an agent seen for the first time, and an agent reporting the same state again SHALL NOT notify.

#### Scenario: Agent needs the user
- **WHEN** Claude was working in `feature/login` and becomes blocked waiting for a permission
- **THEN** a notification says Claude needs the user

#### Scenario: Repeated events
- **WHEN** Claude stays blocked and its hooks report the same state three more times
- **THEN** only one notification is shown

#### Scenario: App starts with a blocked agent
- **WHEN** the desktop app starts while Claude is already blocked in a worktree
- **THEN** no notification is shown for it

#### Scenario: Blocked then done
- **WHEN** Claude was blocked and becomes done without working in between
- **THEN** no new notification is shown

#### Scenario: Turn ends with a build in the background
- **WHEN** Claude was working, ends its turn while a `./gradlew test` it launched in the background keeps running, and the "When an agent is done" switch is on
- **THEN** no notification is shown while the build runs

#### Scenario: Background build ends and the agent stays done
- **WHEN** Claude was in background and becomes done when its last background command ends, without working in between, and stays done
- **THEN** a notification says Claude is done

#### Scenario: Background build ends and the agent resumes
- **WHEN** Claude's background build ends, Claude works on its result and then becomes done
- **THEN** one notification says Claude is done, after the turn that followed the build

#### Scenario: App starts with an agent in background
- **WHEN** the desktop app starts while Claude runs in background, and later Claude becomes done
- **THEN** a notification says Claude is done

### Requirement: Grace period before notifying
A change from working or in background to blocked or done SHALL only notify once the agent has stayed blocked or done for 8 seconds, confirmed by reading its state again after that time. An agent that is working or in background again, or no longer found, by then SHALL NOT notify.

#### Scenario: Chained turns
- **WHEN** Claude becomes done and starts working again 2 seconds later on a queued prompt
- **THEN** no notification is shown

#### Scenario: Agent stays blocked
- **WHEN** Claude becomes blocked and is still blocked 8 seconds later
- **THEN** the notification is shown, without waiting for the next regular check

#### Scenario: Background command found during the grace period
- **WHEN** Claude becomes done and, read again 8 seconds later, has a command running in the background
- **THEN** no notification is shown

### Requirement: Silent for the agent focused in Herdr
The system SHALL NOT notify for an agent whose Herdr pane is focused when the change is confirmed.

#### Scenario: User is looking at the pane
- **WHEN** Claude becomes blocked in the Herdr pane the user has focused
- **THEN** no notification is shown

#### Scenario: Another pane focused
- **WHEN** Claude becomes blocked in a Herdr pane while another pane is focused
- **THEN** the notification is shown

### Requirement: Never double the runner's own notification
The system SHALL NOT notify for an agent running in Herdr when Herdr delivers its own desktop notifications, nor for an agent Orca reports when Orca's notifications are on for that state, nor for an agent running in the Herdr desktop app while the app's window is running with its alerts on. When Orca's notification settings can't be read, Orca SHALL be taken as notifying with its defaults. When the Herdr app's settings can't be read, its alerts SHALL be taken as on.

#### Scenario: Herdr notifies by itself
- **WHEN** Herdr's configuration sets `[ui.toast] delivery = "system"` and Claude becomes blocked in a Herdr pane
- **THEN** Taxilane shows no notification for it

#### Scenario: Herdr shows only in-app toasts
- **WHEN** Herdr's configuration sets `[ui.toast] delivery = "herdr"` and Claude becomes blocked in a Herdr pane
- **THEN** Taxilane shows the notification

#### Scenario: Orca notifies when agents finish but not when they wait
- **WHEN** Orca's notifications are on with task completion on and needing input off, and an agent Orca reports becomes blocked
- **THEN** Taxilane shows the notification, and it would show none if that agent became done instead

#### Scenario: Orca's settings unreadable
- **WHEN** Orca's settings can't be read and an agent Orca reports becomes blocked
- **THEN** Taxilane shows no notification for it

#### Scenario: Herdr app window open with alerts on
- **WHEN** the Herdr app's window is running, its settings don't set `sounds.enabled` to `false`, and an agent in one of its terminals becomes blocked
- **THEN** Taxilane shows no notification for it

#### Scenario: Herdr app window closed
- **WHEN** the Herdr app's window isn't running, its core keeps an agent alive, and that agent becomes blocked
- **THEN** Taxilane shows the notification

#### Scenario: Herdr app alerts off
- **WHEN** the Herdr app's window is running, its settings set `sounds.enabled` to `false`, and an agent in one of its terminals becomes blocked
- **THEN** Taxilane shows the notification

#### Scenario: Herdr app from the command line
- **WHEN** Taxilane's desktop app and the Herdr app's window are both closed, and a Claude session running in a Herdr app terminal goes from working to blocked and stays blocked
- **THEN** the command line shows the notification, and it shows none when the Herdr app's window is running with its alerts on

### Requirement: Name the worktree and open it on click
A notification SHALL name the agent, its state, the worktree's branch (or folder when detached) and the project. Clicking it SHALL bring the desktop app forward on that worktree, launching the app when it isn't running, with the same guard as any request from the command line.

#### Scenario: One agent
- **WHEN** Claude becomes blocked in `feature/login` of project `api`
- **THEN** the notification reads "Claude needs you" with "feature/login · api"

#### Scenario: Click
- **WHEN** the user clicks that notification while the app is hidden in the menu bar
- **THEN** the window is shown with `feature/login` of `api` selected in "All worktrees"

### Requirement: An image for the agent and its state
Where the system can show an image in a notification, the notification SHALL carry a badge drawn by Taxilane: amber with an exclamation mark when an agent needs the user, green with a check mark when it is done, with the agent's initial, or how many agents (up to 9) when it lists several, coloured by the first one listed. It SHALL NOT use the logo of any agent's vendor. When the image can't be drawn, the notification SHALL be shown without it.

#### Scenario: One agent blocked
- **WHEN** the notification says Claude needs the user
- **THEN** it carries an amber badge with "C" and an exclamation mark

#### Scenario: Several agents
- **WHEN** a notification lists three agents and the first one needs the user
- **THEN** it carries an amber badge with "3"

#### Scenario: No fonts to draw with
- **WHEN** the badge can't be drawn, as on a Linux machine without fonts
- **THEN** the notification is shown without an image

### Requirement: One notification for changes confirmed together
Changes confirmed at the same time SHALL make one notification that counts them, lists each agent with its worktree and project, puts blocked agents first, and opens the first one listed when clicked.

#### Scenario: Two blocked, one done
- **WHEN** two agents become blocked and one becomes done, and all three are confirmed together with both switches on
- **THEN** one notification reads "2 agents need you, 1 is done" and lists the three, the blocked ones first

### Requirement: Two switches in Settings
Settings SHALL offer a "Notifications" section with two switches: "When an agent needs you" (blocked), on by default, and "When an agent is done", off by default. A state whose switch is off SHALL NOT notify. The desktop app and the command line SHALL honor the same switches.

#### Scenario: Defaults
- **WHEN** a user who never changed the switches has an agent become done
- **THEN** no notification is shown, and one is shown when an agent becomes blocked

#### Scenario: Done turned on
- **WHEN** the user turns on "When an agent is done" and an agent becomes done
- **THEN** the notification says the agent is done

### Requirement: Notify through the command line when the app isn't running
While the desktop app isn't running, Claude Code's agent state hook SHALL apply the same rules to the Claude sessions it reports, without delaying Claude Code: the grace period runs in a separate background process, and sessions confirmed together make one notification. When the desktop app is running, only the app SHALL notify.

#### Scenario: App closed
- **WHEN** the desktop app isn't running and a Claude session goes from working to blocked and stays blocked
- **THEN** a notification is shown about 8 seconds later and the hook returned at once

#### Scenario: App opened in the meantime
- **WHEN** the desktop app starts during the grace period of a change the hook scheduled
- **THEN** the command line shows nothing for it

### Requirement: Notification mechanism of each system
On macOS, notifications SHALL be posted by a helper app bundled with Taxilane, under its name and icon, asking the system's permission the first time. On Linux they SHALL be shown with `notify-send`, and on Windows through the notification area. When the mechanism isn't available, the system SHALL show no notification and SHALL NOT report an error. The command line SHALL post without a click action on Linux, and SHALL NOT notify on Windows or on a Mac without the desktop app installed.

#### Scenario: Linux without notify-send
- **WHEN** an agent becomes blocked on Linux and `notify-send` isn't installed
- **THEN** no notification is shown and nothing else changes

#### Scenario: Command line on a Mac with the app installed
- **WHEN** the desktop app is installed but closed, and a Claude session becomes blocked
- **THEN** the notification is posted by Taxilane's helper, and clicking it launches the app on that worktree

### Requirement: Background sessions through the command line
While the desktop app isn't running, a Claude session whose Claude process has a command running in the background when its change is confirmed, or whose turn ended while a subagent runs in the background, SHALL count as in background and SHALL NOT notify. Its next change to blocked or done SHALL notify as a change from in background.

#### Scenario: App closed, turn ends with a background build
- **WHEN** the desktop app isn't running and a Claude session goes from working to done while a command it launched in the background keeps running
- **THEN** the command line shows nothing for that change

#### Scenario: App closed, background build ends
- **WHEN** the desktop app isn't running, a Claude session's change to done was confirmed while a build ran in the background, the build ends and Claude's next turn ends done
- **THEN** a notification says Claude is done about 8 seconds after that turn ended

#### Scenario: App closed, turn ends with a background subagent
- **WHEN** the desktop app isn't running and a Claude session ends its turn while a subagent it launched in the background keeps running
- **THEN** the command line shows nothing for that change

#### Scenario: App closed, background subagent reports back
- **WHEN** the desktop app isn't running, the subagent finishes, Claude works on its report and the turn ends with nothing left running
- **THEN** one notification says Claude is done about 8 seconds after that turn ended

#### Scenario: App closed, background subagent stopped
- **WHEN** the desktop app isn't running, the subagent a session waited for is stopped without a new turn and Claude Code then says the session is idle
- **THEN** a notification says Claude is done

### Requirement: A helper that fails is recorded
When the macOS helper is found but can't be started, or exits with a code other than 0, the system SHALL show no error to the user and SHALL record the failure in the diagnostics log, whether the desktop app or the command line posted the notification.

#### Scenario: Helper can't be started
- **WHEN** a notification is posted on macOS and starting the helper fails with "permission denied"
- **THEN** no error is shown and the diagnostics log gets an entry saying the notification helper couldn't be started, with the reason

#### Scenario: Notifications not allowed
- **WHEN** a notification is posted on macOS and the helper exits with 3 because the user didn't allow notifications
- **THEN** no error is shown and the diagnostics log gets an entry saying the helper exited with 3, notification permission denied

### Requirement: The bundled helper is executable
The macOS app SHALL bundle the notification helper with its execute bit set, as every other executable it bundles in its resources. Building the macOS app SHALL fail when a file in its resources is a Mach-O binary or a script starting with `#!` and doesn't have the execute bit, naming the files.

#### Scenario: Built app
- **WHEN** the macOS app is built for release
- **THEN** `Taxilane Notifications.app/Contents/MacOS/taxilane-notifier` in its resources is executable by everyone

#### Scenario: A bundled executable loses its bit
- **WHEN** a Mach-O binary in the app's resources is left without the execute bit
- **THEN** building the macOS app fails and names that file

#### Scenario: Installed app
- **WHEN** the release smoke test installs the macOS app and runs `taxilane doctor --json`
- **THEN** the notification helper check has passed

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

### Requirement: Waiting for a background subagent doesn't notify
A Claude agent whose turn ended while a subagent it launched in the background is still running SHALL count as in background for notifications, so the end of that turn SHALL NOT notify that it is done.

#### Scenario: Turn ends with a subagent in the background
- **WHEN** Claude was working, ends its turn while a background subagent keeps running, and the "When an agent is done" switch is on
- **THEN** no notification is shown while the subagent runs

#### Scenario: Turn after the subagent's report
- **WHEN** the subagent reports back, Claude works on the report and then stays done
- **THEN** one notification says Claude is done

### Requirement: Informative notifications of Claude Code don't notify
A Claude Code notification that doesn't wait for the user SHALL NOT make Taxilane notify that Claude needs the user.

#### Scenario: Another session finished
- **WHEN** Claude is working and Claude Code raises a notification saying that a background session finished
- **THEN** Taxilane shows no notification for it
