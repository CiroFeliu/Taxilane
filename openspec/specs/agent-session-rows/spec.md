# agent-session-rows Specification

## Purpose

Lets a person who runs several agent sessions in one worktree see each one in the desktop app's lists, with its name, its state and how long it has been in it, and go straight to it.

## Requirements

### Requirement: Rows with several sessions expand
A worktree's row SHALL offer a toggle to expand it when two or more agent sessions run in the worktree, in every view that lists worktrees. Expanded, it SHALL be followed by one line per session. A row whose worktree has one session or none SHALL have no toggle and SHALL look as if this didn't exist.

#### Scenario: Expand a worktree with several sessions
- **WHEN** seven Claude sessions run in `main-repo`'s main checkout and the user activates its row's toggle in "Active"
- **THEN** seven lines follow the row, one per session

#### Scenario: One session
- **WHEN** one Claude session runs in a worktree
- **THEN** its row has no toggle and no line follows it

#### Scenario: Worktree of a multirepo change
- **WHEN** the change `TASK-1` is expanded in "Active" and two sessions run in `api`'s worktree
- **THEN** the `api` child row offers the toggle, and its two lines follow it before the next repository's row

#### Scenario: Other views
- **WHEN** a worktree with two sessions is listed in "All worktrees", in its project's view or in the multirepo view by change
- **THEN** its row offers the toggle there too

### Requirement: What a session's line shows
A session's line SHALL show the agent's icon in its state's color, the agent and its state, the session's name, and how long it has been in that state. It SHALL NOT show Git data or a state badge. Lines SHALL be sorted by urgency, as the indicator's tooltip is, and then by name.

#### Scenario: Content of a line
- **WHEN** a Claude session named `Release notes` has needed the user for 12 minutes
- **THEN** its line shows "Claude · needs you", `Release notes` and "12 min"

#### Scenario: Most urgent first
- **WHEN** `Docs` is working and `Release notes` needs the user
- **THEN** the line of `Release notes` comes before the line of `Docs`

#### Scenario: Narrow list
- **WHEN** the worktree list is narrow
- **THEN** the line shows the agent's icon with its state in short text, the name and the time

### Requirement: Name of a session
A session's name SHALL be, in Herdr, its tab's title when the tab has one of its own, and else the title its terminal shows; in Orca, its terminal's title. Otherwise it SHALL be the name of its Claude session, and without one the agent's name. A tab whose title is only digits SHALL count as untitled.

#### Scenario: Titled tab
- **WHEN** a session runs in a Herdr tab titled `Release notes` and its Claude session is named `my-app-3`
- **THEN** its name is `Release notes`

#### Scenario: Untitled tab with a terminal title
- **WHEN** the session's Herdr tab has the title `2`, its terminal's title is `✳ Prepare the release` and its Claude session is named `my-app-3`
- **THEN** its name is `Prepare the release`

#### Scenario: Terminal title that only names the agent
- **WHEN** the session's tab is untitled, its terminal's title is `Claude Code` and its Claude session is named `my-app-3`
- **THEN** its name is `my-app-3`

#### Scenario: Untitled tab and terminal
- **WHEN** the session's Herdr tab has the title `2`, its terminal has no title and its Claude session is named `my-app-3`
- **THEN** its name is `my-app-3`

#### Scenario: Orca terminal without a title of its own
- **WHEN** a session surely named `my-app-3` runs in the Orca terminal `Terminal 1`
- **THEN** its name is `my-app-3`

#### Scenario: Outside every runner
- **WHEN** a Claude session named `my-app-3` runs in a terminal no runner reports
- **THEN** its name is `my-app-3`

#### Scenario: Agent without session names
- **WHEN** Codex runs in a Herdr tab with the title `1` and its terminal has no title
- **THEN** its name is `Codex`

### Requirement: Never another session's name
Sessions that share a titled tab SHALL be told apart by adding each one's Claude session name to the title. When a runner's session was matched to a process only by urgency, among several candidates, that process's session name SHALL NOT be shown as the session's name.

#### Scenario: Two sessions in one tab
- **WHEN** `my-app` and `my-app-2` run in two panes of the Herdr tab `Release notes`
- **THEN** their names are `Release notes · my-app` and `Release notes · my-app-2`

#### Scenario: Uncertain match
- **WHEN** the Herdr app reports two Claude terminals without saying which process runs in each
- **THEN** both lines are named `Claude`, and each one focuses its own terminal

### Requirement: Time in the state
The time SHALL be counted from the moment the session entered its state, as Orca or Claude Code's session registry report it. When neither does, it SHALL be counted from the change the app saw. When the app didn't see the change either, the line SHALL show no time. A turn that ended SHALL count from its end, whether it reads as done, idle or in background.

#### Scenario: Reported by Claude Code
- **WHEN** Herdr reports a Claude session as working and Claude Code's registry says it has been busy for 5 minutes
- **THEN** its line shows "5 min"

#### Scenario: Already in the state when the app starts
- **WHEN** the app starts while Codex is working in Herdr
- **THEN** its line shows no time

#### Scenario: Change seen by the app
- **WHEN** that Codex session is then seen as done, and 3 minutes pass
- **THEN** its line shows "3 min"

#### Scenario: Change while the app wasn't checking
- **WHEN** the window is hidden for two hours and Codex, working before, is seen as done when it's shown again
- **THEN** its line shows no time

#### Scenario: Background command that ends
- **WHEN** a Claude turn ended 30 minutes ago leaving a build running, and the build ends now
- **THEN** its line still shows "30 min"

#### Scenario: Registry that disagrees
- **WHEN** Herdr reports a Claude session as blocked and Claude Code's registry says it is busy
- **THEN** the registry's time isn't used

### Requirement: Clicking a line focuses its session
Clicking a session's line, or pressing Enter on it with the keyboard focus, SHALL select its worktree and focus that session in its runner, whatever the state of the others. When the session's runner is unknown, it SHALL only select the worktree, and the line SHALL NOT offer to focus.

#### Scenario: Not the most urgent
- **WHEN** `Release notes` needs the user, `Docs` is working, both in Herdr, and the user clicks the line of `Docs`
- **THEN** Herdr focuses the pane of `Docs`

#### Scenario: Orca terminal
- **WHEN** two sessions run in two Orca terminals of a worktree and the user clicks the second one's line
- **THEN** Orca shows the second one's terminal

#### Scenario: Enter on a line
- **WHEN** the row's worktree is selected, the line of `Docs` has the keyboard focus and the user presses Enter
- **THEN** the pane of `Docs` is focused, not the most urgent session's

#### Scenario: Enter after moving the selection
- **WHEN** the line of `Docs` has the keyboard focus, the user selects another worktree with the arrows and presses Enter
- **THEN** the selected worktree's most urgent agent is focused

#### Scenario: Orca session without a known terminal
- **WHEN** Orca reports a session without saying its terminal and the user clicks its line
- **THEN** its worktree is selected and no other session is focused

#### Scenario: Unknown runner
- **WHEN** the user clicks the line of a session no runner reports
- **THEN** its worktree is selected and nothing is focused in a runner

#### Scenario: Session that is gone
- **WHEN** the session's pane or terminal was closed since the last check and the user clicks its line
- **THEN** the error is shown on the worktree and no other session is focused

### Requirement: Expanded rows are remembered
Rows SHALL start collapsed. The app SHALL remember which worktrees' rows the user expanded, in every view and after a restart, also while a worktree has fewer than two sessions. A worktree that no longer exists SHALL be forgotten.

#### Scenario: After a restart
- **WHEN** the user expands a row, quits the app and opens it again with the sessions still running
- **THEN** that row is expanded and the others are collapsed

#### Scenario: Sessions come back
- **WHEN** an expanded row's worktree goes down to one session and later has two again
- **THEN** its row has no toggle meanwhile, and is expanded again afterwards

### Requirement: Sessions aren't worktrees
The lines SHALL NOT change the row they belong to, which keeps showing the most urgent state and the "+N" count, nor any count of worktrees. Moving the selection with the arrows SHALL skip them, and the text filter SHALL NOT look at their names.

#### Scenario: Totals
- **WHEN** a view lists three worktrees and one of them is expanded into seven sessions
- **THEN** the view's summary and its group's header still count three worktrees

#### Scenario: Header of an expanded row
- **WHEN** a row with one session that needs the user and six working is expanded
- **THEN** it still shows "Claude · needs you" with "+6"

#### Scenario: Arrows
- **WHEN** an expanded worktree is selected and the user presses the down arrow
- **THEN** the next worktree is selected
