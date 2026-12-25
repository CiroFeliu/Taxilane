# Proposal

## Why

Herdr's sidebar shows labels from Taxilane that no longer match the agent:

- `needs you` stays while Claude works. A permission prompt resolved between two of Taxilane's 5-second checks is never seen blocked, so the label waits for the next hook event. One pane showed it for more than 30 seconds.
- `done` shows while Claude waits for a subagent it left in the background. Taxilane only looks for background shells, so a turn that ended with a subagent running reads as finished.

## What Changes

- After a permission prompt, `needs you` goes away once Herdr shows the agent working in two checks in a row, about 10 seconds. Other notifications keep today's rule, since Herdr can say working while a dialog waits for the user.
- A turn that ends with a subagent running in the background shows `in background` instead of `done`, until the subagent reports back or Herdr stops showing the agent working.
- `in background` with Herdr saying working is confirmed as right and doesn't change: Herdr counts waiting for a background subagent as working.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-integration`: when `needs you` ends after a permission prompt, and `in background` for subagents.

## Impact

- `HerdrAgentStateReporter` in `core`; `HerdrStateHook.kt` and one call in `TaxilaneCli.kt` in `cli`. The internal `hook herdr-state` command gains three flags.
- `docs/agents.md` and its Spanish translation.
- No change to the hooks users have installed, to the desktop app or to `taxilane status`.
