# Design

## Context

See proposal.md for the motivation. What shapes the approach:

- `taxilane hook agent-state` writes one record per session. The desktop app and `taxilane status` read it through `DetectRunningAgentsUseCase`; the notifications of the command line, through `ReadAgentActivityUseCase.stateOf`.
- `background` already exists as a stored state, but only as a mark that `PendingAgentNotifications` leaves after finding background shells. Readers turn it back into done and look for the shells again with `ps`. A subagent runs inside the Claude process, so `ps` can't confirm it.
- The Herdr sidebar report already reads running subagents from the `Stop` input (archived change `herdr-stale-state`).

Checked in Claude Code's [hooks reference](https://code.claude.com/docs/en/hooks) and changelog on 2026-12-27:

- `Stop` lists the session's in-flight work in `background_tasks`, with a `type` (`subagent` for subagents) and a `status`, so that hooks can tell "session is done" from "session is paused waiting for background work to wake it back up". Since 2.1.145.
- `UserPromptSubmit` also runs when a background subagent reports back to its session.
- `idle_prompt` isn't sent while a background agent is running. The changelog lists that as fixed in 2.1.288.

| Notification type | What the reference says | Taxilane |
|---|---|---|
| `permission_prompt` | a tool use or a network request waits for approval | needs you |
| `elicitation_dialog`, `elicitation_url_dialog` | an MCP server's form or URL waits for the user | needs you |
| `agent_needs_input` | a background session starts waiting on your input; also a teammate's setup question or the notice about classifier charges | needs you |
| `quota_auto_resume_stale` | Claude Code waits for you to press `Enter` | needs you |
| `quota_auto_resume_disabled` | the wait for the usage limit ended without continuing the task | needs you |
| `idle_prompt` | Claude finished about 60 seconds ago | done |
| `auth_success`, `auth_storage_failure` | the sign-in completed, or its credentials couldn't be saved | ignored |
| `elicitation_complete`, `elicitation_response` | the elicitation was completed or answered | ignored |
| `agent_completed` | another session, in the background, finished or failed | ignored |
| `quota_auto_resume_fired` | Claude Code continues the task | ignored |
| `plugin_notification` | a mod raised a notification of its own | ignored |

## Goals / Non-Goals

**Goals:**

- The app, `status`, the notifications and Herdr's sidebar agree on a turn that waits for a subagent.
- One place decides what each hook event means.

**Non-Goals:**

- Other background tasks (`workflow`, `teammate`, `monitor`, `cloud session`, `MCP task`) and scheduled wakeups. Herdr's sidebar doesn't count them either; they become a roadmap bullet.
- How leases of emulators, simulators and pools treat a session: one waiting for a subagent keeps counting as done there, as today.
- The "out of quota" state, other agents, and notifications on Windows and Linux.
- A permission a subagent asked for, once granted: outside a runner the session still reads "needs you" until its next turn, as today.

## Decisions

### The record says it waits for subagents
`AgentSessionRecord` gains `backgroundAgents`, false by default, stored as `backgroundAgents` in its JSON. The hook writes state `BACKGROUND` with it set. Readers trust `BACKGROUND` with the field and keep turning it into done without it, since that mark is about shells and `ps` has the last word. An older Taxilane reading the file ignores the field and shows done, as it does now.

Alternatives: a new `AgentState` would reach every `when` and the JSON contract for a state people see as the same one. Trusting `BACKGROUND` alone would leave a session in background after its shells ended.

### What ends the wait
The next record of the session: `UserPromptSubmit` when the subagent reports back, or `idle_prompt`, which Claude Code only sends once no background agent runs. Neither needs a new hook, a process to watch or a time limit.

With Claude Code from 2.1.145 to 2.1.287, `idle_prompt` may arrive while the subagent runs and the session then reads done after a minute, no worse than today.

Alternative: a `SubagentStop` hook, whose input also lists the tasks. Everyone would have to reinstall the hooks to learn what the two events above already say.

### Transcript writes don't end it
A blocked or done record whose transcript is written later reads as working, because granting a permission fires no hook. That rule isn't applied to a session waiting for subagents: Claude Code writes to the transcript during the wait (in a sample of 16 local waits, 6 away summaries were written before the subagent reported back), and the end of the wait does fire a hook. If another tool's `Stop` hook makes Claude continue, the session reads in background instead of working until its next stop; neither notifies.

### Runners
A runner's state replaces the hook's today, which would hide the wait: Herdr counts it as working. After merging the runners, a session with the mark is set to in background unless:

- a runner says it is blocked: a subagent can ask for a permission;
- Herdr says it is done or idle: Herdr shows working for as long as a subagent runs, so it is the one that notices a subagent stopped by hand. The sidebar ends its label the same way.

Orca's and the Herdr app's done don't count as an end. A session paired with a runner's row by guess is left as the runner says, as already happens with background shells. The mark travels in `DetectedAgent`, and its background shells are still listed when there are any.

The rule goes in a file of its own next to `AgentSessionPairing.kt`: `DetectRunningAgentsUseCase.kt` is 26 lines under the length limit.

### Notifications
The hook compares states with `BACKGROUND`, so the end of the turn schedules nothing, and the later change to done or blocked counts as a change from in background, which already notifies. `ReadAgentActivityUseCase.stateOf` returns `BACKGROUND` for a marked record, which silences a notification already scheduled. The desktop app needs no change: its tracker works on the detected states. `ReadAgentActivityUseCase.invoke`, which the leases read, doesn't change.

### Types that don't wait are listed; everything else needs you
An unknown or missing type stays "needs you": a false alarm is noticed at once, while a missed one leaves an agent waiting. Alternative: listing only those that wait, which would silence any type Claude Code adds later.

An ignored notification writes nothing, so it doesn't refresh the record, notify or report to Herdr either.

### Where the mapping lives
`agentStateOf` leaves `TaxilaneCli.kt` for a new file in `cli` that turns the hook's input into a state and says whether a subagent runs. `HerdrStateHook` uses the same function for its `--background-agents`, so both surfaces can't drift apart. `TaxilaneCli.kt` shrinks, and its cap goes down if the file ends more than 10 lines under it.

### The tooltip
Without background shells, "State from Claude Code's background processes" would be false. In that case the source line says Claude Code is waiting for a background subagent. The `--json` output keeps its shape: `state` is `background` and `background`, which lists commands, is empty.

### Barrier
A test goes through every type of the table above with its expected state, plus an unknown one and none, so changing what a type means takes changing the table. Nothing automatic can detect a type that Claude Code adds: the tests don't read its documentation.

## Risks / Trade-offs

- [A subagent stopped by hand outside Herdr with no `idle_prompt` after it leaves the session in background until the next prompt] → the person who stopped it is looking at that session; the record also goes when Claude exits.
- [`background_tasks` doesn't document the values of `status`] → only `running`, the value in its example and the one the sidebar already relies on, counts; with any other the turn reads done, as today.
- [Herdr may briefly say idle right after the turn ends] → the state flickers for one refresh at most, and notifications wait 8 seconds and read it again.
- [Another change touches `TaxilaneCli.kt` at the same time] → this one only removes a function and edits the hook's few lines.
