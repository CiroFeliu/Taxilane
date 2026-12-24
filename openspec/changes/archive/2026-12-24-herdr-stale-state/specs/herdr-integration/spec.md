# Spec Delta

## MODIFIED Requirements

### Requirement: Claude's state shown in Herdr's agent sidebar
For each Claude Code session whose hooks run in a Herdr pane, Taxilane SHALL report to that pane, as Herdr display-only metadata, the label of the state the hooks recorded, in the app's language: the visible agent name `claude · <label>` and the same label for every Herdr state label. The labels SHALL be the ones the desktop app shows for each state. A turn that ended while a background shell Claude started still runs, or while the shells can't be listed, SHALL show as in background.

#### Scenario: Blocked agent shows that it needs you
- **WHEN** Claude Code's `Notification` hook fires for a permission prompt in Herdr pane `w1:p1` and the app's language is English
- **THEN** Taxilane reports to pane `w1:p1` the visible agent name `claude · needs you` and the state label `needs you` for `idle`, `working`, `blocked`, `done` and `unknown`

#### Scenario: Turn ended with a background shell running
- **WHEN** Claude Code's `Stop` hook fires in a Herdr pane while a background shell that Claude started is still running
- **THEN** the label Taxilane reports for that pane is `in background`, whatever Herdr's own state for the pane is

#### Scenario: Turn ended
- **WHEN** Claude Code's `Stop` hook fires in a Herdr pane without a background shell or subagent running, and Herdr shows the pane as `idle` because it was viewed
- **THEN** the label Taxilane reports for that pane is `done`

#### Scenario: Labels follow the app's language
- **WHEN** the app's language is Spanish and the agent's turn ended
- **THEN** the visible agent name is `claude · terminado` and its state label is `terminado`

### Requirement: Transitions without a hook are followed
After reporting `needs you` or `in background`, the background report SHALL keep watching the pane, every 5 seconds and for at most 12 hours. After `needs you`, it SHALL go back to Herdr's own state, as for a working agent, once Herdr shows the agent neither blocked nor, before Herdr saw it blocked, working, except for a permission prompt (see "A resolved permission prompt stops needing you"). After `in background`, it SHALL report `done` once a process listing shows the background shells ended, unless the turn left a subagent running (see "A turn waiting for a subagent is in background"). It SHALL stop as soon as the pane shows something else than what it reported.

#### Scenario: Permission granted
- **WHEN** Taxilane reported `claude · needs you` to a pane, Herdr saw the agent blocked, and the user answers the permission prompt, so Herdr sees it working
- **THEN** within about 5 seconds Taxilane goes back to Herdr's own name and state, which shows working

#### Scenario: Prompt dismissed
- **WHEN** Taxilane reported `claude · needs you` to a pane and the user presses Esc, so Herdr shows the agent idle
- **THEN** within about 5 seconds Taxilane goes back to Herdr's own name and state, which shows idle

#### Scenario: Dialog Herdr doesn't see as blocked
- **WHEN** Taxilane reported `claude · needs you` for a notification that isn't a permission prompt while Herdr still shows the agent working
- **THEN** the label stays until Herdr shows a change or a later hook event reports

#### Scenario: Background shell finishes
- **WHEN** Taxilane reported `claude · in background` to a pane and Claude's background shell finishes
- **THEN** Taxilane reports `claude · done` to that pane within about 5 seconds

#### Scenario: Process listing fails
- **WHEN** listing the processes fails while Taxilane watches a pane in background
- **THEN** the label stays `in background` and the next listing decides

#### Scenario: A later hook takes over
- **WHEN** a later hook event reports another state to the pane, or the agent exits, while a report is being watched
- **THEN** the earlier watch stops and reports nothing

## ADDED Requirements

### Requirement: A resolved permission prompt stops needing you
After reporting `needs you` for a permission prompt, the background report SHALL also go back to Herdr's own state, as for a working agent, once Herdr shows the agent working in two consecutive checks, even if Herdr never showed it blocked. A failed read of Herdr SHALL NOT count as a check. For any other notification, working before blocked SHALL NOT end the label.

#### Scenario: Prompt resolved between two checks
- **WHEN** Taxilane reported `claude · needs you` for a permission prompt that was resolved before any check saw the agent blocked, and Herdr shows it working in two consecutive checks
- **THEN** Taxilane goes back to Herdr's own name and state, about 10 seconds after the report

#### Scenario: Herdr is late to see the prompt
- **WHEN** Taxilane reported `claude · needs you` for a permission prompt, and Herdr shows the agent working in one check and blocked in the next
- **THEN** the label stays until the prompt is answered or dismissed

#### Scenario: Question dialog while Herdr says working
- **WHEN** Taxilane reported `claude · needs you` for a notification that isn't a permission prompt, and Herdr keeps showing the agent working
- **THEN** the label stays

### Requirement: A turn waiting for a subagent is in background
When Claude Code's `Stop` hook lists a running subagent among its background tasks, Taxilane SHALL report `in background` to the session's pane. It SHALL report `done` only once the background shells ended and Herdr showed the agent idle or done in two consecutive checks. An idle notification SHALL NOT replace `in background`. When the hook lists no background tasks or doesn't say, only the background shells SHALL decide.

#### Scenario: Turn ends with a subagent running
- **WHEN** a Claude turn ends while a subagent it started runs in the background, with no background shell
- **THEN** Taxilane reports `claude · in background`, and the label stays while Herdr shows the agent working

#### Scenario: Subagent reports back
- **WHEN** the subagent finishes and Claude starts a turn with its report
- **THEN** the hook of that turn takes over and the pane shows Herdr's own working state

#### Scenario: Subagent stopped without a new turn
- **WHEN** the user stops the subagent, no turn follows and Herdr shows the agent idle in two consecutive checks
- **THEN** Taxilane reports `claude · done`

#### Scenario: Shell ends before the subagent
- **WHEN** a turn ended with a background shell and a subagent, the shell ends and Herdr still shows the agent working
- **THEN** the label stays `in background`

#### Scenario: Idle notification while the subagent runs
- **WHEN** a pane shows `claude · in background` and Claude Code notifies that the session is idle
- **THEN** the label stays `in background`

#### Scenario: Claude Code without the list
- **WHEN** the `Stop` hook's input has no background tasks
- **THEN** Taxilane reports `in background` or `done` from the background shells, as before
