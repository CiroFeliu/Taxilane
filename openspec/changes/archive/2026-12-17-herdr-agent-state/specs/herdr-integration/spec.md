# Spec Delta

## ADDED Requirements

### Requirement: Claude's state shown in Herdr's agent sidebar
For each Claude Code session whose hooks run in a Herdr pane, Taxilane SHALL report to that pane, as Herdr display-only metadata, the label of the state the hooks recorded, in the app's language: the visible agent name `claude · <label>` and the same label for every Herdr state label. The labels SHALL be the ones the desktop app shows for each state. A turn that ended while a background shell Claude started still runs, or while the shells can't be listed, SHALL show as in background.

#### Scenario: Blocked agent shows that it needs you
- **WHEN** Claude Code's `Notification` hook fires for a permission prompt in Herdr pane `w1:p1` and the app's language is English
- **THEN** Taxilane reports to pane `w1:p1` the visible agent name `claude · needs you` and the state label `needs you` for `idle`, `working`, `blocked`, `done` and `unknown`

#### Scenario: Turn ended with a background shell running
- **WHEN** Claude Code's `Stop` hook fires in a Herdr pane while a background shell that Claude started is still running
- **THEN** the label Taxilane reports for that pane is `in background`, whatever Herdr's own state for the pane is

#### Scenario: Turn ended
- **WHEN** Claude Code's `Stop` hook fires in a Herdr pane without a background shell running, and Herdr shows the pane as `idle` because it was viewed
- **THEN** the label Taxilane reports for that pane is `done`

#### Scenario: Labels follow the app's language
- **WHEN** the app's language is Spanish and the agent's turn ended
- **THEN** the visible agent name is `claude · terminado` and its state label is `terminado`

### Requirement: A working agent shows Herdr's own state
When the hooks record that the agent is working, Taxilane SHALL clear the visible agent name it reported and set each Herdr state label to that state's label in the app's language, so Herdr's own name and state show, translated, including when the turn is interrupted, which fires no hook.

#### Scenario: Prompt submitted, then interrupted
- **WHEN** Claude Code's `UserPromptSubmit` hook fires in a Herdr pane where Taxilane reported `claude · done`, and the user later interrupts the turn
- **THEN** Herdr shows its own agent name and, with the app in Spanish, its own state as `trabajando` and then `inactivo`

### Requirement: Herdr's sidebar colours Taxilane's states
The first time the background report runs, Taxilane SHALL add to Herdr's `config.toml` (`HERDR_CONFIG_PATH`, or `~/.config/herdr/config.toml`) a sidebar layout that shows the `state_text` token coloured by Taxilane's labels in every language, and reload Herdr's config. It SHALL do it once per user, SHALL NOT touch a config that already lays out the sidebar, and SHALL restore the file when Herdr doesn't apply the layout cleanly.

#### Scenario: Update without configuring anything
- **WHEN** a user whose Herdr config doesn't mention the sidebar updates Taxilane and a Claude session reports its first state
- **THEN** Herdr's config gains the coloured layout, Herdr reloads it, and the sidebar shows `te necesita` in amber, `terminado` in green and `en segundo plano` in blue

#### Scenario: The user removed the layout
- **WHEN** Taxilane added the layout once and the user deleted it
- **THEN** Taxilane doesn't add it again

#### Scenario: Own sidebar layout
- **WHEN** Herdr's config already has a `[ui.sidebar.agents]` section
- **THEN** Taxilane leaves the config unchanged

#### Scenario: Herdr rejects the layout
- **WHEN** Herdr's config reload reports diagnostics or fails after Taxilane added the layout
- **THEN** Taxilane restores the config as it was and doesn't try again

### Requirement: Herdr metadata is display-only
Taxilane's report SHALL only change presentation: it SHALL NOT report an agent lifecycle state, take lifecycle authority over the pane or change Herdr's waits and notifications. Everything it reports SHALL apply only while Herdr detects Claude in the pane.

#### Scenario: Agent exits from its pane
- **WHEN** Taxilane reported `claude · done` to a pane and the `claude` process exits, leaving the shell
- **THEN** Herdr no longer shows the reported agent name or state labels for that pane

### Requirement: The agent-state hook reports to its Herdr pane
When `taxilane hook agent-state` runs inside a Herdr pane (`HERDR_ENV=1` and `HERDR_PANE_ID` set) for a session in a worktree of a repository, Taxilane SHALL start, in the background and without delaying the hook, the report of the state the hook recorded to that pane, and for `SessionEnd` the clear of what it reported there. It SHALL report nothing when the hook's Claude process was started by another Claude process, which inherited the pane.

#### Scenario: Stop event inside Herdr with the desktop app closed
- **WHEN** Claude Code fires `Stop` in Herdr pane `w1:p1`, in a worktree of a repository, and the desktop app isn't running
- **THEN** the hook returns at once and, in the background, Taxilane reports `claude · done` to pane `w1:p1`

#### Scenario: Two sessions in one worktree
- **WHEN** two Claude sessions run in the same worktree in Herdr panes `w1:p1` and `w1:p2`, and the one in `w1:p2` stops while the other is blocked
- **THEN** the hook reports `claude · done` to pane `w1:p2` and leaves pane `w1:p1` alone

#### Scenario: Session ends
- **WHEN** Claude Code fires `SessionEnd` in Herdr pane `w1:p1`
- **THEN** Taxilane clears the visible agent name and the state labels it reported to pane `w1:p1`

#### Scenario: Nested Claude session
- **WHEN** the agent in pane `w1:p1` runs `claude -p` from a tool call and that session's hooks fire
- **THEN** Taxilane reports nothing to pane `w1:p1` for them

#### Scenario: Hook outside Herdr
- **WHEN** the hook runs without `HERDR_ENV=1` or without `HERDR_PANE_ID`, or in a multirepo folder or outside a repository
- **THEN** Taxilane starts no Herdr report

### Requirement: The report follows the session's pane
Taxilane SHALL send each report to the pane where Herdr shows the hook's Claude session, and to `HERDR_PANE_ID` when Herdr doesn't show it, unless Herdr shows another Claude session in that pane, in which case it SHALL report nothing.

#### Scenario: Pane moved to another workspace
- **WHEN** the user moved the pane of a Claude session from `w1:p1` to another workspace, where it is `w2:p3`, and the session stops
- **THEN** Taxilane reports `claude · done` to pane `w2:p3`

#### Scenario: The pane shows another session
- **WHEN** a hook fires for a session Herdr doesn't show, and the pane in its `HERDR_PANE_ID` shows another Claude session
- **THEN** Taxilane reports nothing to that pane

### Requirement: A new session starts clean
When Claude Code's `SessionStart` hook runs inside a Herdr pane, Taxilane SHALL start, in the background, the clear of what it reported to that pane, so a label left by an earlier session that couldn't clear it doesn't show on the new one.

#### Scenario: Claude started again in a pane
- **WHEN** a session crashed in pane `w1:p1` leaving `claude · done`, and the user starts `claude` there again
- **THEN** Taxilane clears the pane when the new session starts

### Requirement: Transitions without a hook are followed
After reporting `needs you` or `in background`, the background report SHALL keep watching the pane, every 5 seconds and for at most 12 hours. After `needs you`, it SHALL go back to Herdr's own state, as for a working agent, once Herdr shows the agent neither blocked nor, before Herdr saw it blocked, working. After `in background`, it SHALL report `done` once a process listing shows the background shells ended. It SHALL stop as soon as the pane shows something else than what it reported.

#### Scenario: Permission granted
- **WHEN** Taxilane reported `claude · needs you` to a pane, Herdr saw the agent blocked, and the user answers the permission prompt, so Herdr sees it working
- **THEN** within about 5 seconds Taxilane goes back to Herdr's own name and state, which shows working

#### Scenario: Prompt dismissed
- **WHEN** Taxilane reported `claude · needs you` to a pane and the user presses Esc, so Herdr shows the agent idle
- **THEN** within about 5 seconds Taxilane goes back to Herdr's own name and state, which shows idle

#### Scenario: Dialog Herdr doesn't see as blocked
- **WHEN** Taxilane reported `claude · needs you` for a notification while Herdr still shows the agent working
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

### Requirement: Stale Herdr reports are dropped
Each report and clear Taxilane sends to a Herdr pane SHALL carry a sequence Herdr uses to drop older reports from Taxilane: the hook event's time, plus one for the state a watch reports after it.

#### Scenario: A slow report arrives after the session ended
- **WHEN** the background report for a `Stop` reaches Herdr after the clear for the `SessionEnd` that followed it
- **THEN** Herdr ignores the report and the pane stays cleared

### Requirement: Herdr reporting failures are silent
When Herdr isn't installed, its server isn't running, it rejects the metadata report (for example a Herdr version without `pane report-metadata`) or doesn't answer within 5 seconds, Taxilane SHALL skip the report without an error, message or non-zero exit code, and the hook SHALL behave as before.

#### Scenario: Herdr not running
- **WHEN** the hook's background report tries to report while Herdr's server isn't running
- **THEN** nothing is reported, no error is shown and the background process exits with code 0
