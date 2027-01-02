# Design

## Context

See proposal.md for the motivation. `ClaudeCodeHooks` keeps the hooks Taxilane wants in `DESIRED` and tells an installation apart by each hook's command, tool matcher and filter (`if`). Any other field of an installed hook, `timeout` included, is ignored when comparing and lost when the event is rewritten.

Claude Code's hooks reference (checked on 2026-12-28) says about `SessionEnd`:

- its hooks have a default timeout of 1.5 seconds, applied on exit, `/clear` and interactive `/resume`;
- a hook's own `timeout`, in seconds, gives it more time, and the overall budget rises to the highest per-hook `timeout` in the settings files, up to 60 seconds;
- a hook without its own `timeout` keeps the default even when another hook raised the budget;
- timeouts on hooks provided by plugins don't raise the budget. Taxilane writes its hooks to settings files, so this doesn't apply.

## Goals / Non-Goals

**Goals:**

- The `SessionEnd` hook Taxilane installs has 10 seconds.
- Existing installations read as outdated and are updated through the actions that already exist.
- A longer time limit set by hand is never shortened.

**Non-Goals:**

- Making `taxilane hook agent-state` start faster.
- Time limits for the other hooks: their default is 600 seconds.
- Setting `CLAUDE_CODE_SESSIONEND_HOOKS_TIMEOUT_MS`: it is an environment variable of the user's shell, not something Taxilane installs.
- Reproducing the cancellation. It was seen once under heavy load and the load is the likely cause, not a confirmed one.

## Decisions

- **A desired hook may carry a minimum time limit.** `DesiredHook` gains an optional `timeout` in seconds, set to 10 for `SessionEnd` only. Ten seconds is forty times the hook's start on an idle machine (about 0.25 s) and well under Claude Code's cap of 60. Alternative discarded: a time limit on every hook. The others already have 600 seconds, and it would mark every installation's every event as outdated for nothing.
- **The time limit counts as a minimum when comparing.** An installed hook satisfies a desired one when command, matcher and filter are equal and, if the desired one has a time limit, the installed one is at least as long. A desired hook without a time limit ignores the installed one's, as today, so a time limit set by hand on another hook doesn't make the installation outdated. Alternative discarded: exact equality, which would shorten a longer limit set by hand.
- **A shorter time limit is replaced.** With less than 10 seconds the cancellation the change fixes can come back, so it reads as outdated like a missing one. A user who wants less can't keep it, which is accepted: the hook does nothing but short file work.
- **Rewriting an event keeps the longest time limit above the minimum.** When `SessionEnd` is rewritten for another reason (a ShogunAi command, a duplicate), the new hook takes the highest time limit found among the Taxilane hooks it replaces when that is higher than 10, written with the number's original text. Alternative discarded: always writing 10, which would lose a limit set by hand in the one case where the hook isn't already current.
- **A hook that only lacks the time limit is changed in place.** Every installation of an earlier version goes through this update, so it must not cost the user anything: the hook's object gains `timeout` and keeps its other fields (a `shell` set by hand on Windows, for example) and its place among its neighbours. The event is rebuilt from scratch, as before, only when it still differs after that. Alternative discarded: rebuilding the event as for any other difference, which drops those fields. Found by the cross-provider review.
- **`taxilane guide status` looks at the `SessionStart` hook, not at the whole installation.** Its warning that Claude Code gets the rules twice asked whether every hook was current, so it would have gone quiet for every installation of an earlier version until updated. It now asks whether `SessionStart` is among the events to change. This is the one line of `TaxilaneCli.kt` the change touches. Found by the code review.
- **The time limit is read as a number.** A `timeout` that isn't a JSON number counts as missing. Fractions are compared as they are.
- **No new state or text.** Outdated hooks already offer "Update" in the desktop app and `taxilane hooks install` in the CLI, and the preview lists the event as replaced, with the same command on both sides, as it does for a changed filter. The CLI's hooks commands aren't touched.
- **Barrier.** A test in `ClaudeCodeHooksTest` fails when the `SessionEnd` hook in `DESIRED` has no time limit or one outside Claude Code's range (above 1.5 and up to 60), and another when the installed JSON lacks it.

## Risks / Trade-offs

- [Every user of an earlier version sees the hooks as outdated after upgrading] → It is the intended way to deliver the fix, and updating is one action.
- [Claude Code changes the default or the cap] → The limits are constants next to `DESIRED`, with the test above naming the range.
- [The cancellation had another cause] → The hook still gets forty times its usual start time. If it shows up again with the time limit in place, the issue is reopened with that evidence.
