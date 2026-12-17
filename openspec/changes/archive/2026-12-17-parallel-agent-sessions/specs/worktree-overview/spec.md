## ADDED Requirements

### Requirement: One agent per live session
Each live session of an agent in a worktree SHALL be shown as an agent of its own: every Claude process Claude Code's hooks or session registry know of, every pane Herdr reports, every Herdr app terminal and every agent Orca reports. The other Claude processes, such as `claude -p` runs, and an agent other than Claude found only in the process list SHALL count once per worktree. The worktree's state SHALL still be its most urgent agent's.

#### Scenario: Six Claude sessions in Herdr
- **WHEN** Herdr reports six `claude` panes in the main checkout, five working and one blocked, and six Claude processes run there
- **THEN** the main checkout shows six Claude agents, five working and one blocked, and it is under "Waiting for you"

#### Scenario: Claude run by a script
- **WHEN** a Claude session Claude Code's registry knows of runs in a worktree, and two `claude -p` processes it doesn't know of run there too
- **THEN** the worktree shows two Claude agents

#### Scenario: Agent with several processes
- **WHEN** two `codex` processes run in a worktree and no runner reports Codex there
- **THEN** the worktree shows one Codex agent

#### Scenario: Several Herdr app terminals
- **WHEN** the Herdr app reports two terminals of the same agent in a worktree, one working and one done
- **THEN** the worktree shows two agents, one working and one done, each focusing its own terminal

### Requirement: A runner's session and its process are one agent
A session a runner reports and the Claude process that runs it SHALL be one agent. They SHALL be matched by session id when the runner reports it and Claude Code's session registry or hooks give that session's process; the rest SHALL be paired in order of urgency with the unmatched processes of the same agent, preferring those no other runner reports. Processes left unpaired SHALL be agents of their own.

#### Scenario: Pane matched by session id
- **WHEN** Herdr reports pane `w1:p2` as blocked with session id `s-2`, and Claude Code's session registry says session `s-2`, named `main-repo-2`, runs as process 900 in the same worktree
- **THEN** the blocked agent carries process 900 and the session name `main-repo-2`

#### Scenario: Session ids that don't agree
- **WHEN** Herdr reports one `claude` pane with session id `s-1` in a worktree and its only Claude process has session id `s-2`
- **THEN** the worktree shows one Claude agent

#### Scenario: Herdr and Orca in the same worktree
- **WHEN** a worktree has a Claude in a Herdr pane, blocked, and another in an Orca terminal, working
- **THEN** Orca's state and details are on the agent Herdr doesn't report

#### Scenario: Session outside the runner
- **WHEN** Herdr reports one `claude` pane in a worktree and two Claude processes run there, one of them started in another terminal
- **THEN** the worktree shows two Claude agents: the pane's, with Herdr's state, and the other, with the state Claude Code reports for its own session

## MODIFIED Requirements

### Requirement: Show the state Herdr reports for each agent
When Herdr is running, the system SHALL read the agents Herdr tracks and attribute each to the worktree with the longest path containing the agent's current directory. Each pane Herdr reports SHALL be an agent of its own carrying the state Herdr reports for it: working, blocked, done or idle. An agent Herdr reports SHALL count as running even when the process list doesn't show it. When Herdr isn't installed or running, agents SHALL be shown as before, without a state.

#### Scenario: Blocked agent
- **WHEN** Herdr reports a `claude` agent as blocked with its current directory inside a worktree
- **THEN** the worktree's row and detail show Claude as blocked

#### Scenario: Several panes of the same agent
- **WHEN** Herdr reports two `claude` agents in the same worktree, one working and one blocked
- **THEN** the worktree shows two Claude agents, one blocked and one working, and is under "Waiting for you"

#### Scenario: Herdr not running
- **WHEN** Herdr is installed but its server isn't running
- **THEN** agents found in the process list are shown without a state and nothing reports an error

#### Scenario: Agent only Herdr sees
- **WHEN** the process list can't be read and Herdr reports an agent in a worktree
- **THEN** that worktree shows the agent with its state, and cleanup keeps the worktree

### Requirement: Show the state Claude Code's hooks report
When a Claude process runs in a worktree and has live records, that agent SHALL carry the state of its latest one. A record SHALL be live while its session's Claude process runs; one that doesn't name its process gives its state to one Claude process of the worktree without a record of its own. A blocked or done record whose session's transcript was written after it SHALL read as working. When Herdr or Orca reports the same session, the state they report SHALL be used.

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

### Requirement: Show the state Orca reports for each agent
When Orca is running, the system SHALL read the agents Orca reports for each worktree, matched to Taxilane's worktrees by path. Each agent Orca reports SHALL be an agent of its own carrying Orca's state: working as working, waiting as blocked, done as done. An agent Orca reports SHALL count as running even when the process list doesn't show it. When Orca isn't installed or running, agents SHALL be shown without an Orca state.

#### Scenario: Waiting agent
- **WHEN** Orca reports a `claude` agent as waiting in a worktree
- **THEN** the worktree's row and detail show Claude as blocked, and the worktree is under "Waiting for you"

#### Scenario: Several agents in the worktree
- **WHEN** Orca reports two `claude` agents in the same worktree, one working and one waiting
- **THEN** the worktree shows two Claude agents, one blocked and one working

#### Scenario: Agent only Orca sees
- **WHEN** the process list can't be read and Orca reports an agent in a worktree
- **THEN** that worktree shows the agent with its state, and cleanup keeps the worktree

#### Scenario: Orca not running
- **WHEN** Orca is installed but its app isn't running
- **THEN** agents found in the process list are shown without an Orca state, and nothing reports an error

### Requirement: Carry the details Orca reports for each agent
Each agent whose state Orca reports SHALL also carry, when Orca reports them: the tool it waits on and that tool's input, only while Orca reports it as waiting; the prompt it was last given; and its last message. Blank values SHALL count as missing. When several agents of the same name in a worktree are reported by Orca, each SHALL carry its own details. Agents Orca doesn't report SHALL carry no details.

#### Scenario: Waiting on a tool
- **WHEN** Orca reports Claude as waiting, with tool `Bash`, input `curl -s https://example.com -o page.html` and prompt `Download the page`
- **THEN** Claude is blocked, waiting on `Bash` with that input, with that prompt and no last message

#### Scenario: Done after using a tool
- **WHEN** Orca reports Claude as done, with tool `Bash`, prompt `Save the date` and last message `Saved it in now.txt`
- **THEN** Claude is done with that prompt and last message, and isn't waiting on any tool

#### Scenario: Several agents of the same name
- **WHEN** Orca reports two `claude` agents in a worktree, one working with prompt `A` and one waiting on `Bash` with prompt `B`
- **THEN** the worktree has a Claude working with prompt `A` and a Claude blocked, waiting on `Bash` with prompt `B`

#### Scenario: Agent Orca doesn't report
- **WHEN** Claude runs in a worktree that Orca doesn't list
- **THEN** Claude carries no tool, prompt or last message

### Requirement: Show the state Claude Code's session registry reports
When a Claude process runs in a worktree and neither Herdr, Orca nor Claude Code's hooks give it a state, the agent SHALL take the state of its own live session in Claude Code's session registry, with source `claude-code`: `busy` as working, `waiting` as blocked, and `idle` as done once the session has run a turn or as idle before its first one. An unknown status SHALL give no state.

#### Scenario: Orca lost track of the agent
- **WHEN** Claude runs in a worktree, Orca reports no agent there, no hook record exists, and its session in the registry is `waiting`
- **THEN** the worktree's row and detail show Claude as blocked, and the worktree is under "Waiting for you"

#### Scenario: Turn finished
- **WHEN** the worktree's only session is `idle` and its status changed well after it started
- **THEN** Claude is shown as done

#### Scenario: Fresh session
- **WHEN** the worktree's only session is `idle` and its status hasn't changed since it started
- **THEN** Claude is shown as idle

#### Scenario: Another source reports it
- **WHEN** Orca reports Claude as done and the registry says `busy`
- **THEN** Claude is shown as done, with Orca as the source

#### Scenario: Hook record exists
- **WHEN** Claude Code's hooks recorded the session as working and the registry says `idle`
- **THEN** Claude is shown as working

#### Scenario: Several sessions
- **WHEN** a worktree has two live sessions, one `busy` and one `waiting`
- **THEN** the worktree shows two Claude agents, one working and one blocked

#### Scenario: Session of another worktree
- **WHEN** the only live session in the registry belongs to a repository nested in the worktree's folder
- **THEN** the worktree's Claude gets no state from it
