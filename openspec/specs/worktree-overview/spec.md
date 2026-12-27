# worktree-overview Specification

## Purpose
Gives the user a full picture of a project's worktrees, whoever created them: where each one comes from, which AI agents are working in it, how much disk it uses and whether it has been abandoned.

## Requirements

### Requirement: Show where each worktree comes from
The system SHALL classify every non-main worktree by origin and show it next to the folder name in its row and in its detail: created by Claude Code when its path is inside a `.claude/worktrees/` folder, created by Herdr or by the Herdr app when it is inside that one's worktrees folder, created by Orca when Orca created it, created by Taxilane when it is inside the project's worktrees folder, and "other location" otherwise. The main worktree has no origin label.

#### Scenario: Claude Code worktree
- **WHEN** a worktree's path is inside `<repository>/.claude/worktrees/`
- **THEN** its row and detail show it was created by Claude Code, even if that folder is also inside the project's worktrees folder

#### Scenario: Herdr worktree
- **WHEN** a worktree's path is inside Herdr's worktrees folder, the `directory` of the `[worktrees]` table in Herdr's `config.toml` or `~/.herdr/worktrees` when Herdr's configuration doesn't set it
- **THEN** its row and detail show it was created by Herdr

#### Scenario: Herdr configuration unreadable
- **WHEN** Herdr's configuration file is missing or can't be parsed
- **THEN** `~/.herdr/worktrees` is used as Herdr's worktrees folder and the classification of other worktrees is unaffected

#### Scenario: Herdr app worktree
- **WHEN** a worktree's path is inside the Herdr app's worktrees folder and not inside Herdr's
- **THEN** its row and detail show it was created by the Herdr app

#### Scenario: Orca worktree
- **WHEN** Orca lists a worktree among the ones it created, not among the external worktrees it shows
- **THEN** its row and detail show it was created by Orca

#### Scenario: Orca not running
- **WHEN** Orca can't be asked and a worktree's path is inside the folder where Orca last reported creating worktrees, or `~/orca/workspaces` when it never reported one
- **THEN** its row and detail show it was created by Orca

#### Scenario: Taxilane worktree opened in Orca
- **WHEN** a worktree inside the project's worktrees folder, created by `taxilane new`, is shown in Orca because Taxilane opened it there
- **THEN** its row and detail still show it was created by Taxilane

#### Scenario: Taxilane worktree
- **WHEN** a worktree's path is inside the project's worktrees folder and not inside `.claude/worktrees/`, Herdr's or the Herdr app's worktrees folder, and Orca didn't create it
- **THEN** its row and detail show it was created by Taxilane

#### Scenario: Other location
- **WHEN** a worktree's path is neither inside `.claude/worktrees/`, Herdr's or the Herdr app's worktrees folder nor the project's worktrees folder, and Orca didn't create it
- **THEN** its row and detail show it is in another location

### Requirement: Show the AI agents running in each worktree
The system SHALL detect the AI agent processes whose working directory is inside each worktree. A worktree's row SHALL show an "agent running" indicator, and its detail SHALL name each running agent. Recognized agents are Claude, Codex, Gemini, Cursor agent, OpenCode, Aider, Copilot and every agent command of the project. When processes can't be inspected on the platform, no agent information is shown, except the agents Herdr reports.

#### Scenario: Agent running in a worktree
- **WHEN** a `claude` process has its working directory inside a worktree
- **THEN** that worktree's row shows the agent running indicator and its detail shows Claude as running

#### Scenario: Agent in a nested worktree
- **WHEN** a `claude` process has its working directory inside `<repository>/.claude/worktrees/task`, which is a worktree nested in the main worktree's folder
- **THEN** Claude is shown on the nested worktree and not on the main one

#### Scenario: Agent in a nested repository
- **WHEN** a `claude` process has its working directory inside `~/projects/product/product-docs`, a separate Git repository inside the folder of the repository `~/projects/product`
- **THEN** no agent is shown on `~/projects/product`'s main worktree

#### Scenario: Non-agent processes
- **WHEN** only shells, editors or build tools have their working directory inside a worktree
- **THEN** its row and detail show no running agent

#### Scenario: Process inspection unavailable
- **WHEN** listing processes fails, for example because `lsof` isn't installed
- **THEN** no row or detail shows agent information and the rest of the list works normally

#### Scenario: Second agent of the project
- **WHEN** a project's second agent runs the command `antigravity` and an `antigravity` process works inside one of its worktrees
- **THEN** that worktree shows the agent as running

### Requirement: Show each worktree's disk usage
The system SHALL compute each worktree's disk usage in the background, without blocking the list or its statuses, and show it in human-readable units in its detail. Folders of other worktrees nested inside a worktree SHALL NOT be counted in it. The project summary SHALL show the total of the sizes computed so far.

#### Scenario: Size shown
- **WHEN** a worktree's files add up to 1,288,490,189 bytes
- **THEN** its detail shows "1.2 GB"

#### Scenario: Nested worktrees excluded
- **WHEN** the main worktree's folder contains another worktree under `.claude/worktrees/`
- **THEN** the main worktree's size doesn't include the nested worktree's files

#### Scenario: Missing folder
- **WHEN** a worktree's folder no longer exists
- **THEN** no size is shown for it

### Requirement: Flag inactive worktrees
The system SHALL flag a non-main worktree as inactive, in its row and its detail, when it has commits of its own, isn't merged, has no AI agent running in it, and its activity date is older than the inactivity threshold, whether or not it has uncommitted changes or unpushed commits. The threshold SHALL default to 3 days. A worktree without commits of its own SHALL NOT be flagged as inactive.

#### Scenario: Abandoned worktree
- **WHEN** a clean worktree with no running agent had its last commit of its own 5 days ago, with the default threshold
- **THEN** its row and detail show it as inactive

#### Scenario: Recent work
- **WHEN** a clean worktree with no running agent had its last commit of its own 2 days ago, with the default threshold
- **THEN** it isn't flagged as inactive

#### Scenario: Agent running or pending changes
- **WHEN** a worktree whose last commit of its own is 20 days old has an agent running in it
- **THEN** it isn't flagged as inactive

#### Scenario: Abandoned with pending changes
- **WHEN** a worktree with no running agent whose last commit of its own is 20 days old has 2 uncommitted changes
- **THEN** it is flagged as inactive, and its row and detail still show the 2 changes

#### Scenario: Old base commit in a new worktree
- **WHEN** a worktree was created today from a branch whose last commit is 30 days old, and has no commits of its own
- **THEN** it isn't flagged as inactive and is shown as new

### Requirement: Reload the overview with the list
The system SHALL detect running agents every time the worktree list is reloaded. A manual reload SHALL compute every listed worktree's disk usage again; any other reload SHALL compute it only for worktrees whose size isn't known yet. Sizes already computed SHALL stay shown until they are computed again.

#### Scenario: Reload
- **WHEN** the user reloads the worktree list
- **THEN** agents and sizes are read again for the listed worktrees, and each size stays shown until its new value is computed

#### Scenario: Automatic reload
- **WHEN** a project's list is reloaded because its Git metadata changed and one new worktree appeared
- **THEN** agents are read again and only the new worktree's size is computed

### Requirement: Show each worktree's reserved ports
The system SHALL show in each worktree's detail the ports already reserved for it, each with the variable or key it belongs to. Showing them SHALL NOT reserve ports; a worktree without reservations SHALL show nothing.

#### Scenario: Ports reserved
- **WHEN** a worktree has `PORT` reserved as 20001 and the key `api` as 20002
- **THEN** its detail shows `PORT 20001` and `api 20002`

#### Scenario: Nothing reserved yet
- **WHEN** a worktree created by another tool has never had its environment resolved
- **THEN** its detail shows no ports and none are reserved by opening the view

### Requirement: Show and control each worktree's emulator
For a repository that declares the emulator provider, each worktree's detail SHALL show the state of its emulator (stopped, booting or running), with a Start action when stopped and a Stop action otherwise, and refresh the state with the view. Its row SHALL show a device indicator only while the emulator is booting or running. Showing the detail SHALL NOT reserve a port or start anything.

#### Scenario: Running emulator
- **WHEN** a worktree's `emulator-5556` is online and booted
- **THEN** its row shows the device indicator and its detail shows the emulator as running with a Stop action

#### Scenario: Start from the row
- **WHEN** the user activates Start in a worktree's detail for a stopped emulator
- **THEN** the emulator starts, and the detail and the row show it booting, then running

#### Scenario: Port not reserved yet
- **WHEN** a worktree has never had its environment resolved
- **THEN** its detail shows a Start action, and starting reserves the port first

#### Scenario: Repository without the provider
- **WHEN** the repository doesn't declare the emulator provider
- **THEN** neither rows nor details show emulator information

### Requirement: Show and control each worktree's iOS simulator
For a repository that declares the iOS simulator provider, on macOS, each worktree's detail SHALL show its simulator's state (shut down, booting or booted), with Start when shut down and Stop otherwise, refreshed with the view. Its row SHALL show a device indicator only while the simulator is booting or booted. Showing the detail SHALL NOT create a simulator.

#### Scenario: Booted simulator
- **WHEN** a worktree's simulator is booted
- **THEN** its row shows the device indicator and its detail shows it as booted with a Stop action

#### Scenario: No simulator yet
- **WHEN** a worktree created by another tool never had its environment resolved
- **THEN** its detail shows a Start action, and starting creates and boots its simulator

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

### Requirement: Configure the inactivity threshold
The app's settings SHALL let the user set the inactivity threshold as a whole number of days from 1 to 90, and SHALL remember it across restarts. A change SHALL apply to every view without reloading the worktrees.

#### Scenario: Longer threshold
- **WHEN** the user sets the threshold to 7 days and a clean worktree's last commit of its own was 5 days ago
- **THEN** the worktree is no longer flagged as inactive, and it moves out of "Inactive" without a reload

#### Scenario: Out of range
- **WHEN** the user enters 0 or 120 days
- **THEN** the value isn't accepted and the setting keeps its previous value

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

### Requirement: The worktree an agent belongs to
An agent process SHALL belong to the worktree with the longest path that contains its working directory, so a process in a nested worktree isn't attributed to the main one. A process whose working directory is inside another Git repository nested in the worktree's folder SHALL NOT be attributed to the worktree.

#### Scenario: Nested worktree
- **WHEN** a `claude` process has its working directory inside `<repository>/.claude/worktrees/task`, which is a worktree nested in the main worktree's folder
- **THEN** Claude is shown on the nested worktree and not on the main one

#### Scenario: Nested repository
- **WHEN** a `claude` process has its working directory inside `~/projects/product/product-docs`, a separate Git repository inside the folder of the repository `~/projects/product`
- **THEN** no agent is shown on `~/projects/product`'s main worktree

### Requirement: Tell Herdr's and the Herdr app's worktrees apart in a shared folder
When a worktree is inside both Herdr's and the Herdr app's worktrees folders, the system SHALL classify it as created by the Herdr app if the Herdr app is the runner in use, and as created by Herdr otherwise.

#### Scenario: Folder shared by Herdr and the Herdr app
- **WHEN** Herdr and the Herdr app both use `~/.herdr/worktrees` and a worktree is inside it
- **THEN** its row and detail show the Herdr app when the Herdr app is the runner in use, and Herdr otherwise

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

### Requirement: Session records survive a failed process scan
A session record SHALL only be discarded as stale when the machine's processes were read and its session's process wasn't among them. When they can't be read, every record SHALL be kept.

#### Scenario: State known again after a failed scan
- **WHEN** Claude runs in a worktree with a record saying blocked, the processes can't be read once, and they can be read afterwards
- **THEN** Claude is shown as blocked again

#### Scenario: Stale record after a scan that works
- **WHEN** the processes are read and the Claude process of a record isn't among them
- **THEN** the record is discarded

### Requirement: A project's worktrees are never another repository's
Listing a project's worktrees SHALL fail, naming the project's folder, when that folder isn't a Git repository but is inside another one, instead of returning the worktrees of the repository around it. It applies to the desktop app, to `taxilane` and to the repositories of a multirepo.

#### Scenario: Folder without its own repository
- **WHEN** the worktrees of `~/projects/product/app` are listed, its `.git` was deleted and `~/projects/product` is a Git repository
- **THEN** the listing fails saying that no Git repository was found at `~/projects/product/app`

#### Scenario: Submodules and symbolic links
- **WHEN** the project's folder is a submodule's working tree, or a symbolic link to a repository
- **THEN** its own worktrees are listed as before

### Requirement: An empty answer about running agents is only trusted when they ended
When `lsof` ends with code 1 without reporting any of the agent processes, the system SHALL count the inspection as failed if one of them, run by the same user, is still running, and as no agent running otherwise.

#### Scenario: Folders not reported for a live agent
- **WHEN** Claude is running, `lsof` ends with code 1 without reporting any process, and Claude is still running afterwards
- **THEN** the inspection counts as failed, instead of as no agent running

#### Scenario: The agents ended meanwhile
- **WHEN** Claude ends after the processes are listed and `lsof` ends with code 1 without reporting any process
- **THEN** the inspection counts as good, with no agent running

#### Scenario: Another user's agent
- **WHEN** the only `claude` process belongs to another user and `lsof` ends with code 1 without reporting it
- **THEN** the inspection counts as good, with no agent running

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
