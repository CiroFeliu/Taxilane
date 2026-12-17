## MODIFIED Requirements

### Requirement: Show session names in status
`taxilane status`, in a repository and in a multirepo folder, SHALL show each Claude session of a worktree as its own agent, with its session name after its state when the session has one, e.g. `claude(working, app-task-123)`, and `taxilane status --json` SHALL add to each agent a `sessions` list with its session's `name` and `pid`, empty when it has none.

#### Scenario: Two worktrees of a group
- **WHEN** `app`'s and `api`'s worktrees of `feature/TASK-123` each run a Claude session named `app-task-123` and `api-task-123`
- **THEN** `app`'s line shows `claude(working, app-task-123)` and `api`'s shows `claude(working, api-task-123)`

#### Scenario: Several sessions in one worktree
- **WHEN** one worktree has two live sessions named `main-repo-task-123`, working, and `main-repo-task-123-2`, blocked
- **THEN** its line shows both `claude(working, main-repo-task-123)` and `claude(blocked, main-repo-task-123-2)`, and its JSON has one agent per session, each with its own `sessions`

#### Scenario: JSON
- **WHEN** the user runs `taxilane status --json` and a worktree's Claude session is `app-task-123` with process id 4242
- **THEN** that agent has `sessions` `[{"name": "app-task-123", "pid": 4242}]`, and every other field is as before
