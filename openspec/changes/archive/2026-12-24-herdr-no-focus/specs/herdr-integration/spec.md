# Spec Delta

## ADDED Requirements

### Requirement: Open in Herdr without taking the focus
`taxilane open <target> --no-focus`, when it opens in Herdr, SHALL open the worktree and start its agent as without the option, but SHALL leave Herdr's focus in the pane that had it, from the start of the command to its end. This SHALL hold when the workspace is new, when it's open without a live agent, when it's open with one, and with `--new`. Without `--no-focus` the command SHALL take the focus as before.

#### Scenario: Worktree not open
- **WHEN** the person's focus is in pane `w1:p1` and an agent runs `taxilane open TASK-123 --herdr --no-focus` on a worktree Herdr doesn't have open
- **THEN** the workspace opens with the worktree's environment, the agent starts in it, the output says `opened` with its pane, and the focus is still in `w1:p1`

#### Scenario: Open without an agent
- **WHEN** Herdr has the worktree open without a live agent and the user runs `taxilane open TASK-123 --herdr --no-focus`
- **THEN** the agent starts in the workspace's idle pane, or in a new pane when there's none to reuse, and the focus doesn't move

#### Scenario: Another session
- **WHEN** Herdr has the worktree open with a live agent and the user runs `taxilane open TASK-123 --herdr --new --no-focus`
- **THEN** a new tab opens in that workspace, the agent starts in it, and the focus doesn't move

#### Scenario: Herdr in use without a runner flag
- **WHEN** Herdr is the runner in use and the user runs `taxilane open TASK-123 --no-focus`
- **THEN** the worktree opens in Herdr as with `taxilane open TASK-123 --herdr --no-focus`

#### Scenario: Without the option
- **WHEN** the user runs `taxilane open TASK-123 --herdr`
- **THEN** the focus goes to the worktree's agent, as before

### Requirement: Report a live agent left without the focus
When the worktree's open workspace has a live agent, `taxilane open --herdr --no-focus` without `--new` SHALL focus nothing, type nothing and create nothing. It SHALL report the pane, the agent and the session name it would have focused, with the outcome `already-open` in `--json` and a line that says the agent is already running, and SHALL exit with code 0.

#### Scenario: Live agent
- **WHEN** Herdr has the worktree open with a live agent in pane `w1:p3` and the user runs `taxilane open TASK-123 --herdr --no-focus --json`
- **THEN** the output has `"herdr": "already-open"` and `"pane_id": "w1:p3"`, and the focus doesn't move

#### Scenario: Live agent with the focus wanted
- **WHEN** the same worktree is opened with `taxilane open TASK-123 --herdr --json`
- **THEN** pane `w1:p3` is focused and the output has `"herdr": "focused"`

### Requirement: Never type into the person's pane without the focus
With `--no-focus`, Taxilane SHALL NOT run the agent command in a pane that has Herdr's focus, nor close it. When the workspace's idle pane is the one with the focus, it SHALL add a pane to that workspace in the worktree, with the worktree's environment, and start the agent there.

#### Scenario: The person is in the idle pane
- **WHEN** the worktree's workspace has a single idle pane, that pane has the focus, and an agent runs `taxilane open TASK-123 --herdr --no-focus` from another pane
- **THEN** a new pane opens in the workspace with the agent, nothing is typed into the focused pane, and it keeps the focus

#### Scenario: The person is elsewhere
- **WHEN** the workspace's single idle pane doesn't have the focus
- **THEN** the agent starts in that pane and no pane is created
