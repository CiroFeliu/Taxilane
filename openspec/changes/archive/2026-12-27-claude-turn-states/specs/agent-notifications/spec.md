# Spec Delta

## ADDED Requirements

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

## MODIFIED Requirements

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
