# Spec Delta

## ADDED Requirements

### Requirement: Open a group or the multirepo agent without taking the focus
In a multirepo folder, `taxilane open <id-or-branch> --no-focus` in Herdr SHALL open every worktree of the group, and `taxilane open --no-focus` in Herdr SHALL open the multirepo's agent, as `taxilane open --herdr --no-focus` opens one worktree: the focus stays in the pane that had it during the whole command, and a live agent is reported as `already-open` without being focused.

#### Scenario: Group
- **WHEN** the user runs `taxilane open TASK-123 --herdr --no-focus --json` in `~/projects/product`, `app` has a live agent and `api` isn't open
- **THEN** `api` opens with its agent, `app`'s entry has `result` `already-open` with its `pane_id`, `api`'s has `opened`, and the focus doesn't move

#### Scenario: Multirepo agent not open
- **WHEN** the user runs `taxilane open --herdr --no-focus` in `~/projects/product` and Herdr has no workspace there
- **THEN** the workspace opens with the multirepo's agent and the focus doesn't move

#### Scenario: Multirepo agent already running
- **WHEN** the multirepo's agent is live in Herdr and the user runs `taxilane open --herdr --no-focus --json`
- **THEN** the output has `"opened": false` and `"herdr": "already-open"` with the agent's pane, and the focus doesn't move

## MODIFIED Requirements

### Requirement: Report each worktree of an opened group
Opening a group's worktrees in Herdr SHALL report each worktree as `opened`, `started-agent`, `focused`, `already-open` (a live agent left without the focus by `--no-focus`) or failed, with its agent's pane. A worktree that fails SHALL NOT stop the others.

#### Scenario: Failure doesn't stop the others
- **WHEN** opening `api` fails in Herdr, or its agent doesn't start in time
- **THEN** `app` is still opened, the failure names `api` and the reason, and the command exits with code 1

#### Scenario: Results as JSON
- **WHEN** the user runs `taxilane open TASK-123 --herdr --json` and `app` is focused while `api` gets its agent started
- **THEN** `app`'s entry has `result` `focused` and `api`'s has `result` `started-agent`, each with its `pane_id` and `agent`

### Requirement: Tell the multirepo agent about the multirepo
`taxilane hook session-start` in the multirepo folder SHALL print a context naming the multirepo, its repositories with their paths, the multirepo folder's `AGENTS.md` when it exists, and saying that `taxilane status` lists the groups, `taxilane new <id>` creates one and `taxilane open <id> --<runner>`, naming the runner in use and adding `--no-focus` when it's Herdr, opens its worktrees, without writing to `CLAUDE_ENV_FILE`.

#### Scenario: Session in the multirepo folder
- **WHEN** Claude Code starts a session in `~/projects/product`
- **THEN** the context lists `docs`, `app` and `api` with their paths and the three commands, nothing is written to `$CLAUDE_ENV_FILE`, and the command exits with code 0

#### Scenario: Orca in use
- **WHEN** Orca is the runner in use and Claude Code starts a session in `~/projects/product`
- **THEN** the context says `taxilane open <id> --orca` opens a group's worktrees

#### Scenario: Shared instructions
- **WHEN** `~/projects/product/AGENTS.md` exists
- **THEN** the context says to read it for what all the repositories share

#### Scenario: Herdr in use
- **WHEN** Herdr is the runner in use and Claude Code starts a session in `~/projects/product`
- **THEN** the context says `taxilane open <id> --herdr --no-focus` opens a group's worktrees
