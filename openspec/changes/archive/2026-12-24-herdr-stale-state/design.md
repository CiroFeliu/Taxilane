# Design

## Context

See proposal.md for the motivation. The archived `herdr-agent-state` change defines the background report and its watch: after `needs you` or `in background` it checks the pane every 5 seconds until the state ends. Its design accepted that a prompt answered before the first check keeps `needs you` until the next hook event.

What was checked, read-only, on a running Herdr and Claude Code 2.1.357:

- Claude Code documents that `permission_prompt` fires once the prompt has waited about six seconds. In the observed case the command finished about six seconds after the notification, so a 5-second check could miss the prompt.
- Panes shown as `in background` while Herdr said working had really ended their turn. Their screen read "Waiting for 1 background agent to finish", and no new turn had started.
- A pane with a subagent running and no background shell showed `done` while Herdr said working.
- Panes with only background shells were idle in Herdr.
- Claude Code documents `background_tasks` in the `Stop` hook's input, with a `type` (`subagent` for subagents) and a `status` per task, and that `UserPromptSubmit` also fires when a background subagent reports back.

## Goals / Non-Goals

**Goals:**
- Both labels follow the agent without a new process per tool call.

**Non-Goals:**
- The state recorded for the desktop app, `taxilane status` and notifications, which don't know about background subagents either.
- Notification types other than `permission_prompt`.

## Decisions

### Two working checks end a permission prompt
One working check can be Herdr's lag in detecting the prompt; two in a row, 5 seconds apart, can't reasonably be. Any other reading restarts the count, and a failed read neither counts nor restarts it. Once Herdr showed blocked, the first working check still ends the label.

Alternatives considered:
- The same rule for every notification. An elicitation dialog waits for the user while Herdr says working, so the label would vanish when it is needed.
- A `PostToolUse` hook. It is exact, but starts a process on every tool call.

### `in background` isn't dropped when Herdr says working
The first idea was to go back to Herdr's own state when the pane showed working in two checks. The observations above rule it out: Herdr says working for as long as a background subagent runs (its rules for Claude have one for "Waiting for N background agents to finish"), so the right label would be replaced after 10 seconds in every such turn. A turn that resumes has its own `UserPromptSubmit`, which already takes over.

### Subagents come from the `Stop` hook's input
The hook reads `background_tasks` and looks for a running task of type `subagent`. A subagent runs inside the Claude process, so `ps` can't see it. Tasks of other types keep today's behaviour: shells are found with `ps`, which can also tell when they end.

The watch can't list subagents later, so it uses Herdr: working means Claude still waits for one. `done` needs the shells ended and two checks in a row reading idle or done: a subagent waiting on a prompt hasn't ended, and an unknown state says nothing. Two, because Herdr may lag right after `Stop` and between a subagent's end and the turn it starts.

Alternative considered: reading the session's transcript to follow each subagent. Its format is internal to Claude Code.

### An idle notification leaves `in background` alone
`idle_prompt` also records done, and its input has no `background_tasks`, so it would replace the label with `done`. When the pane already shows `in background`, the report started at `Stop` is still watching it, so the new one does nothing. An idle notification on any other pane reports as before: after an interrupted turn no `Stop` fired.

### Flags on the internal command
`hook agent-state` starts `hook herdr-state` with `--permission-prompt`, `--background-agents` or `--idle-prompt`. Flags say what the report needs and leave Claude Code's names in the hook. `HerdrStateHook` reads them from the hook's input, so `TaxilaneCli.kt`, 6 lines under its cap, only passes that input on.

### Barrier
Both are missing cases of a behaviour, not a design problem, so the barrier is the regression tests.

## Risks / Trade-offs

- [Herdr says working for 10 seconds while a permission prompt is on screen] → the label goes away early; Herdr's own blocked state, translated, shows as soon as it detects the prompt. Its rules for Claude recognise permission prompts and question dialogs as blocked.
- [Claude Code changes or drops `background_tasks`] → only shells decide, as today.
- [A background shell alone, resumed by its end] → not observed failing. If its turn fired no `UserPromptSubmit`, `done` could stay until the next hook event, as today.
- [A subagent's label outlives it] → about 10 seconds after Herdr stops showing working.
- [The `herdr-sidebar-config` change also edits `HerdrStateHook.kt`] → conflicts are resolved when updating with `develop`, and the tests run again.
