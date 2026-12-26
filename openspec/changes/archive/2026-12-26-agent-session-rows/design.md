# Design

## Context

`DetectRunningAgentsUseCase` already returns one `RunningAgent` per live session, with its state, its Herdr pane and its Claude session, but no title, no time and no Orca terminal. The desktop app and the CLI share it.

What the tools report, checked with read-only commands on Herdr 0.9.5 and with the Orca output recorded in `core/src/test/resources/orca`:

- `herdr agent list` gives each agent's `tab_id` and its terminal's title without the state symbol (`terminal_title_stripped`), and no time. `herdr tab list` gives each tab's `label`. An untitled tab's label is its position in the workspace, which isn't its `number`: a real tab had the label `2` and the number 13.
- `orca worktree ps` gives each agent's `paneKey` and `stateStartedAt`. The `paneKey` is `<tabId>:<leafId>` of a row of `orca terminal list`, which also gives the terminal's `handle` and `title`.
- Claude Code's session registry gives `statusUpdatedAt`, which `ClaudeSession` already reads.

`WorktreeListPane.kt`, `WorktreeBoard.kt` and `ProjectWorktrees.kt` are at their length caps, `WorktreeScreen.kt` is 2 lines under its own, and `DetectRunningAgentsUseCase`'s count of defaults can't grow.

## Goals / Non-Goals

**Goals:**

- One place, in `core`, that decides a session's name and since when it is in its state, used by the lines, the tooltip and the detail.
- No extra command for people with one session per worktree, nor for the CLI.
- A click that reaches the clicked session or fails, never another one.

**Non-Goals:**

- Marking worktrees that overlap, which is another roadmap item.
- Naming sessions in `taxilane status`, which already reports Claude's session names.
- Changing what clicking the row's indicator or pressing Enter on the row does. In Orca that still opens the worktree's preferred session.
- Matching the Herdr app's terminals to their processes, which waits for it to report session ids.
- Expanding the multirepo agent's sessions: it has no row. Its tooltip names them.

## Decisions

### Detection carries identifiers, a second step describes the sessions

`HerdrAgent` gains `tabId` and `terminalTitle`, and `OrcaAgent` gains `paneKey` and `stateStartedAt`. `RunningAgent` carries `herdrTabId`, `terminalTitle`, `orcaPaneKey`, `stateSince` and whether its process was matched by urgency only (`guessed`, which today stays inside `DetectedAgent`).
A new `DescribeAgentSessionsUseCase` takes an `AgentDetection` and returns it with `sessionTitle` filled and the missing times completed. Only the desktop app calls it, wrapping its two calls to `detectOnce`, so the first load and the periodic checks show the same.

Alternative: read the tabs inside `DetectRunningAgentsUseCase`. It would add commands to every `taxilane status` and to the cleanup, which don't show the titles, and a constructor default the ratchet doesn't allow.

### Titles are read only where there are several agents

`HerdrClient.listTabs()` runs `herdr tab list` once, when some place with several agents has one in Herdr. `orca terminal list` runs once per worktree with several agents where Orca reports one. Each has a 2 second limit, a 30 second wait after a failure, and the last titles read kept meanwhile.

### A label made only of digits is an untitled tab

Comparing the label with `number` doesn't work, as the real output shows. Someone who titles a tab `2026` gets the session's name instead, which is acceptable.

### The terminal's title comes before Claude's session name

The issue goes from the tab's title straight to the session's name. The maintainer approved using the terminal's title in between: Claude Code writes the topic of the conversation there, which says more than `my-app-3`, and it belongs to the pane, so it can't be another session's. It comes in `agent list`, without another command.

### Orca sessions are named by their terminal's title

Orca doesn't report a session id, so with several Claude sessions in a worktree its agents are paired with processes in order of urgency, and the Claude session name on an agent may be another session's. The terminal's title belongs to the pane that is clicked, and Taxilane sets it to the session's name when it starts the agent.

Alternative: read `ORCA_TERMINAL_HANDLE` from each Claude process to match them exactly. It adds a process read per session and still needs `terminal list`, to end up with the same name.

For any runner, a `guessed` agent without a title falls back to the agent's name, never to the process's session name.

### Where the time comes from

`stateSince` is set by whoever sets the state shown: Orca's `stateStartedAt`, or the registry's `statusUpdatedAt` when the registry's state is in the same phase as the one shown. The phases are working, blocked and turn ended (done, idle and in background), so Herdr turning a "done" into "idle" once it's seen doesn't restart the count. A guessed agent doesn't take its process's time.
For the rest (Codex in Herdr, the Herdr app), `DescribeAgentSessionsUseCase` remembers the last phase of each session, by pane, terminal or process, and notes when it changes. A session seen for the first time, whose previous state was unknown, or not seen in the last 2 minutes has no time: that covers the slowest check and the 30 seconds without Herdr, and leaves out a hidden window or a sleeping machine.
When a session leaves the background the registry reports a new time; the one already counted is kept, since the turn ended before.

Alternatives:

- `updatedAt` of the hooks' session records: it is rewritten on every event, also when the state stays the same.
- Counting from the first time the app sees the session: after a restart it would show "now" for a session that has waited for hours.

### Lines are list items of their own

`ListItem.SessionLine` follows its row in `listItems(board)`, so the lazy list, the scroll to the selection and the sticky headers keep working. The selection (`visibleRefs`) and the counts come from the board, not from the items, so they don't change.
The list items and the functions that build them move from `WorktreeListPane.kt` to `WorktreeListItems.kt`, which makes room for the new branch and lowers the cap. The line is in `AgentSessionLine.kt` and its model in `AgentSessionLineModel.kt`. It is a one-line `DataRow` with the row's columns, so the state, the name and the time line up with the row's.
The toggle is a chevron in the row's name cell, before the branch, as in the change row. Clicking the rest of the row still selects the worktree.

Alternative: draw the lines inside the row's own item. A row with seven sessions would be one tall item, and scrolling to the selection would jump.

### Enter on a focused line

The list handles Enter before its children and focuses the selected worktree's most urgent agent. It has to let the key through while a session line or a toggle has the keyboard focus. The pane keeps that in a small state holder next to the lines, and moving the selection with the arrows releases it.

### Focusing one session

`ProjectWorktrees` gains one entry point that takes an `AgentFocusTarget`, in a file of its own: Herdr by pane, the Herdr app by terminal, both as today, and Orca through a new `FocusOrcaTerminalUseCase`, which lists the worktree's terminals, finds the one with the session's `paneKey`, switches to it and raises the window. A missing terminal is `OrcaTerminalNotFound`, a `WorktreeError` in its own file, since `WorktreeError.kt` is at its cap.

### Expanded rows in `settings.json`

`expandedSessions` holds worktree paths, next to `collapsedProjects`, with an empty default, so no migration is needed. The holder `ExpandedSessions` reads and writes it. When it saves and every project has loaded its list, it drops the paths of worktrees that no longer exist.

Alternative: keep them in memory, as the expanded changes are. The issue asks for them to survive a restart.

## Risks / Trade-offs

- [`herdr agent focus` may not bring forward the tab of a pane in another tab, an open item of the roadmap] → A click would then seem to do nothing for exactly these sessions. Checked on Herdr 0.9.5 with the maintainer's permission: focusing a pane of a workspace's inactive tab makes that tab the active one, so nothing else is needed.
- [Lines change places when a state changes, just before a click] → They only move with the checks, and each line keeps its session's key. The click goes to the line's session, not to its position.
- [Orca's `paneKey` format is observed, not documented] → When no terminal matches, the click fails with an error and the name falls back. A test ties both recorded outputs, so a new recording that breaks it is noticed.
- [Several worktrees with several Orca sessions each mean one `terminal list` per worktree and check] → Rare, limited to 2 seconds and run in parallel.
