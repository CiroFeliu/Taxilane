# Spec Delta

## MODIFIED Requirements

### Requirement: Tell the multirepo agent about the multirepo
`taxilane hook session-start` in the multirepo folder SHALL print a context naming the multirepo, its repositories with their paths, the multirepo folder's `AGENTS.md` when it exists, and saying that `taxilane status` lists the groups, `taxilane new <id>` creates one and `taxilane open <id> --<runner> --no-focus`, naming the runner in use, opens its worktrees, without writing to `CLAUDE_ENV_FILE`.

#### Scenario: Session in the multirepo folder
- **WHEN** Claude Code starts a session in `~/projects/product`
- **THEN** the context lists `docs`, `app` and `api` with their paths and the three commands, nothing is written to `$CLAUDE_ENV_FILE`, and the command exits with code 0

#### Scenario: Orca in use
- **WHEN** Orca is the runner in use and Claude Code starts a session in `~/projects/product`
- **THEN** the context says `taxilane open <id> --orca --no-focus` opens a group's worktrees

#### Scenario: Shared instructions
- **WHEN** `~/projects/product/AGENTS.md` exists
- **THEN** the context says to read it for what all the repositories share

#### Scenario: Herdr in use
- **WHEN** Herdr is the runner in use and Claude Code starts a session in `~/projects/product`
- **THEN** the context says `taxilane open <id> --herdr --no-focus` opens a group's worktrees

### Requirement: Open a group or the multirepo agent without taking the focus
In a multirepo folder, `taxilane open <id-or-branch> --no-focus` SHALL open every worktree of the group, and `taxilane open --no-focus` SHALL open the multirepo's agent, as `taxilane open --no-focus` opens one worktree in the same runner: the focus stays where it was during the whole command, and a live agent is reported as `already-open` without being focused. When the runner is Orca or the Herdr app and it's closed, the command SHALL say so once, open nothing and exit with code 1.

#### Scenario: Group
- **WHEN** the user runs `taxilane open TASK-123 --herdr --no-focus --json` in `~/projects/product`, `app` has a live agent and `api` isn't open
- **THEN** `api` opens with its agent, `app`'s entry has `result` `already-open` with its `pane_id`, `api`'s has `opened`, and the focus doesn't move

#### Scenario: Multirepo agent not open
- **WHEN** the user runs `taxilane open --herdr --no-focus` in `~/projects/product` and Herdr has no workspace there
- **THEN** the workspace opens with the multirepo's agent and the focus doesn't move

#### Scenario: Multirepo agent already running
- **WHEN** the multirepo's agent is live in Herdr and the user runs `taxilane open --herdr --no-focus --json`
- **THEN** the output has `"opened": false` and `"herdr": "already-open"` with the agent's pane, and the focus doesn't move

#### Scenario: Group in Orca or the Herdr app
- **WHEN** the user runs `taxilane open TASK-123 --orca --no-focus --json`, or the same with `--herdr-app`, in `~/projects/product`, `app` has a live agent there and `api` isn't open
- **THEN** `api`'s agent starts in the background, `app`'s entry has `result` `already-open` with its `terminal`, and the app shows what it showed

#### Scenario: Multirepo agent running in Orca
- **WHEN** the multirepo's agent is live in Orca and the user runs `taxilane open --orca --no-focus --json`
- **THEN** the output has `"orca": "already-open"` with the agent's terminal, and Orca shows what it showed

#### Scenario: App closed
- **WHEN** Orca is closed and the user runs `taxilane open TASK-123 --orca --no-focus` in `~/projects/product`
- **THEN** Orca isn't started, the error appears once, none of the group's worktrees opens and the command exits with code 1
