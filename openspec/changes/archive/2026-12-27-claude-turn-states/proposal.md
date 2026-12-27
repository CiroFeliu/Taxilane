# Proposal

## Why

Taxilane shows three states of Claude Code wrong. A turn that ends while a subagent runs in the background reads as done, so the worktree goes to "Waiting for you" and a notification says Claude finished when it hasn't; Herdr's sidebar already tells this case apart. And every Claude Code notification except two reads as "needs you", including those that only inform, such as `agent_completed`. Outside a runner, a finished session also goes back to working when Claude Code writes the summary it leaves for a user who is away, about 3 minutes after the turn: it leaves "Waiting for you" and keeps its emulator or simulator from being released.

## What Changes

- A Claude turn that waits for a background subagent is in background in the desktop app, `taxilane status` (and its `--json`) and the notifications, until its next turn starts or Claude Code says the session is idle.
- A finished Claude session reads as working again only when its conversation goes on, not when Claude Code writes anything else to its transcript.
- The desktop app's tooltip says that Claude waits for a background subagent when no background command explains the state.
- Claude Code's notifications that don't wait for the user leave the session's state as it was: `auth_success` (already ignored), `auth_storage_failure`, `elicitation_complete`, `elicitation_response`, `agent_completed`, `quota_auto_resume_fired` and `plugin_notification`. The ones that wait for the user, and types Taxilane doesn't know, still read as "needs you".

The installed hooks don't change, so nobody has to reinstall them. Reading subagents needs Claude Code 2.1.145 or newer; older versions keep today's behaviour.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `command-line-tool`: what `taxilane hook agent-state` records for a turn that leaves a subagent running and for each type of notification.
- `worktree-overview`: what makes a finished session read as working again; a Claude session waiting for a background subagent is in background, also when a runner reports the session.
- `agent-indicator`: "in background" covers subagents, and the tooltip says so.
- `agent-notifications`: a turn that waits for a subagent doesn't notify, nor does an informative notification.

## Impact

- `core`: the session record and its file store, which also reads when a transcript's conversation last moved, the detection of running agents, the state the notifications read.
- `cli`: the `agent-state` hook; its mapping leaves `TaxilaneCli.kt` for a file of its own, shared with the report to Herdr's sidebar.
- `desktopApp`: one text in the agent's tooltip, in both languages.
- Docs: `agents`, `guide/cli`, `architecture/cli`, `architecture/domain` and `architecture/notifications`, in both languages, and the roadmap.
- No new dependency, no change to Claude Code's settings and no change to Herdr's sidebar.
