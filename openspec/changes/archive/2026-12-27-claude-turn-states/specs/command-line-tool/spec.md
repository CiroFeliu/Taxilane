# Spec Delta

## ADDED Requirements

### Requirement: Only notifications that wait for the user mean blocked
A Claude Code notification SHALL record the session as blocked only when it waits for the user, and as done when it says the session is idle. A notification that only informs SHALL leave the recorded state as it was: a sign-in that completed or couldn't be saved, an elicitation completed or answered, a background session that finished, a task resumed after a usage limit, and a message from a mod. A notification of an unknown type, or without one, SHALL record blocked.

#### Scenario: Background session finished
- **WHEN** Claude is working and a notification of type `agent_completed` arrives
- **THEN** the session stays recorded as working

#### Scenario: Informative types
- **WHEN** a notification of type `auth_success`, `auth_storage_failure`, `elicitation_complete`, `elicitation_response`, `agent_completed`, `quota_auto_resume_fired` or `plugin_notification` arrives
- **THEN** the session's record doesn't change

#### Scenario: Types that wait for the user
- **WHEN** a notification of type `permission_prompt`, `elicitation_dialog`, `elicitation_url_dialog`, `agent_needs_input`, `quota_auto_resume_stale` or `quota_auto_resume_disabled` arrives
- **THEN** the session is recorded as blocked

#### Scenario: Type added by a later Claude Code
- **WHEN** a notification arrives with a type Taxilane doesn't know, or without a type
- **THEN** the session is recorded as blocked

## MODIFIED Requirements

### Requirement: Record agent states through Claude Code's hooks
`taxilane hook agent-state` SHALL read the hook's JSON from standard input and record the session's state for the worktree containing its `cwd`: working on `UserPromptSubmit`, blocked on a `Notification` that waits for the user, done on `Stop` (in background when its input lists a running subagent among the background tasks), and remove the record on `SessionEnd`. It SHALL print nothing, never block the session, and exit with code 0 whenever the input is valid, also outside a repository.

#### Scenario: Permission prompt
- **WHEN** Claude Code calls the hook with `hook_event_name` `Notification` and type `permission_prompt` from a worktree
- **THEN** the session is recorded as blocked for that worktree and nothing is printed

#### Scenario: Session ends
- **WHEN** Claude Code calls the hook with `SessionEnd`
- **THEN** the session's record is removed

#### Scenario: Outside a repository
- **WHEN** the hook's `cwd` isn't inside a Git repository
- **THEN** nothing is recorded and the command exits with code 0

#### Scenario: Invalid input
- **WHEN** standard input isn't the hook's JSON
- **THEN** the error is printed on standard error and the command exits with code 2

#### Scenario: Turn ends with a subagent running
- **WHEN** Claude Code calls the hook with `Stop` and its `background_tasks` list a task of type `subagent` that is running
- **THEN** the session is recorded as in background

#### Scenario: Idle after the subagent
- **WHEN** a session recorded as in background for a subagent gets a `Notification` of type `idle_prompt`
- **THEN** the session is recorded as done
