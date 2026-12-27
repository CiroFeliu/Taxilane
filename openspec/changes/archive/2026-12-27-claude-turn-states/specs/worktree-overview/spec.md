# Spec Delta

## ADDED Requirements

### Requirement: A Claude turn waiting for a background subagent is in background
A Claude session whose turn ended with a subagent running in the background SHALL be shown as in background in the desktop app and in `taxilane status`, until its next turn starts or Claude Code reports the session idle. Writes to its transcript that aren't part of the conversation SHALL NOT change that. A runner that reports the session blocked SHALL win, and so SHALL Herdr when it reports it done or idle. Any other state a runner reports for the session SHALL NOT replace it.

#### Scenario: Outside any runner
- **WHEN** a Claude session outside Herdr and Orca ends its turn with a background subagent running
- **THEN** its worktree is shown with Claude in background, under "Agent working" and not under "Waiting for you"

#### Scenario: Status in JSON
- **WHEN** `taxilane status --json` runs while that session waits for the subagent, with no command in the background
- **THEN** the agent's `state` is `background` and its `background` list is empty

#### Scenario: Herdr counts the wait as working
- **WHEN** Herdr reports the session as working while it waits for the subagent
- **THEN** Claude is shown as in background

#### Scenario: Orca reports the turn as done
- **WHEN** Orca reports the session as done while it waits for the subagent
- **THEN** Claude is shown as in background

#### Scenario: Subagent asks for a permission
- **WHEN** the background subagent asks for a permission
- **THEN** Claude is shown as blocked

#### Scenario: Subagent stopped in Herdr
- **WHEN** the user stops the subagent, no turn follows and Herdr reports the session as idle
- **THEN** Claude isn't shown as in background

#### Scenario: Transcript written during the wait
- **WHEN** Claude Code writes to the session's transcript while the subagent is still running, without starting a turn
- **THEN** Claude stays in background

#### Scenario: Claude Code without the list
- **WHEN** the end of a turn doesn't say which background tasks are running
- **THEN** Claude is shown as done, or in background when a command it launched still runs

### Requirement: A finished session works again only when its conversation goes on
A Claude session recorded as done SHALL read as working when its conversation goes on after the record. Anything else Claude Code writes to the session's transcript SHALL leave it as done, also for the leases of the devices its worktree holds. When the conversation can't be told apart in the transcript, any later write SHALL count.

#### Scenario: Summary for a user who is away
- **WHEN** a session is done and Claude Code writes a summary for the user who is away to its transcript minutes later
- **THEN** Claude is still shown as done, and its worktree is under "Waiting for you"

#### Scenario: Turn started by a background command
- **WHEN** a background command of a done session ends and Claude starts working on its output, without a prompt
- **THEN** Claude is shown as working

#### Scenario: Transcript that can't be understood
- **WHEN** the transcript of a done session was written after the record and no entry of the conversation is found in it
- **THEN** Claude is shown as working

## MODIFIED Requirements

### Requirement: Show the state Claude Code's hooks report
When a Claude process runs in a worktree and has live records, that agent SHALL carry the state of its latest one. A record SHALL be live while its session's Claude process runs; one that doesn't name its process gives its state to one Claude process of the worktree without a record of its own. A blocked record whose session's transcript was written after it SHALL read as working. When Herdr or Orca reports the same session, their state SHALL be used, unless it waits for a subagent.

#### Scenario: Blocked outside Herdr
- **WHEN** Claude runs in a worktree outside Herdr and Orca and its session was recorded as blocked
- **THEN** the worktree's row and detail show Claude as blocked, and the worktree is under "Waiting for you"

#### Scenario: Two sessions with their own records
- **WHEN** two Claude processes run in a worktree outside Herdr and Orca, and their sessions were recorded as blocked and working
- **THEN** the worktree shows two Claude agents, one blocked and one working

#### Scenario: Record without its process
- **WHEN** two Claude processes run in a worktree, one with a record of its own saying working, and a record that names no process says blocked
- **THEN** the worktree shows a Claude working and a Claude blocked

#### Scenario: Session cleared
- **WHEN** a Claude process has a record of its previous session saying blocked and a later one of its current session saying working
- **THEN** that Claude is shown as working

#### Scenario: Permission granted
- **WHEN** a session recorded as blocked writes to its transcript afterwards
- **THEN** Claude is shown as working

#### Scenario: Stale record
- **WHEN** a worktree has a record of a session whose Claude process no longer runs
- **THEN** the record is ignored, and no agent is shown unless a process, Herdr or Orca reports one

#### Scenario: Herdr also reports it
- **WHEN** Herdr reports Claude as working and the hook record says done
- **THEN** Claude is shown as working

#### Scenario: Orca also reports it
- **WHEN** Orca reports Claude as waiting and the hook record says working
- **THEN** Claude is shown as blocked
