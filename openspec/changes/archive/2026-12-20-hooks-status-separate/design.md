# Design

## Context

See proposal.md for the motivation. `ClaudeHooksState.refresh()` runs `hooks.status(path)` and `tool.status()` one after the other in one `withContext` and then sets both. `toolStatus` is null until the first read, and `toolReady` treats null as ready.

`refresh()` has four callers. Preferences and the worktree view launch it and forget it. The tour's `toolAvailable` and the smoke test read `toolStatus` and `status` right after it returns.

## Goals / Non-Goals

**Goals:**
- Each status is set when its own read finishes.
- An unread tool is a state of its own, neither ready nor in need of attention.

**Non-Goals:**
- Making the tool's status faster, or changing PowerShell's timeout.
- Ordering a refresh against an installation or removal of the tool that overlaps it (see Risks).

## Decisions

**`refresh()` launches both reads in a `coroutineScope` and returns when both finish.** Each child reads on `Dispatchers.IO` and sets its own state. The tour and the smoke test rely on both being read when it returns, so they don't change. Discarded: two public functions (`refreshHooks`, `refreshTool`), which every caller would have to pair.

**A null `toolStatus` means "being checked".** `toolReady` becomes false for null, so `canChangeHooks` and `request()` refuse to install or update, and `toolNeedsAttention` is true only for a status that was read and isn't usable. Discarded: a separate `toolLoading` flag, a second source of truth for what null already says.

**A re-read keeps the last status.** `refresh()` doesn't clear what is shown, as today. Clearing it would disable "Install" for up to a minute each time Preferences opens on a slow machine.

**The tool's part of the section shows its label and one line of text while unread.** A new text, `commandLineToolChecking`, next to the other tool texts. "Install the command-line tool first" depends on `toolNeedsAttention` instead of `!canChangeHooks`. The hooks' "Install" stays visible but disabled, so the section doesn't move when the status arrives.

**A failed read is shown, not thrown.** `PowerShellUserPath` throws when PowerShell can't start or times out, and the exception escaped `refresh()`, which closed Preferences and would now leave an unread tool "being checked" forever. `refreshTool()` keeps it in `toolReadError`, apart from `toolError`, which belongs to installing and removing, and keeps the last status. The section shows it with a retry that reads only the tool. Found in the code review.

**The notice waits for the tool's status.** `suggestsInstalling` also requires a read `toolStatus`. The notice appears when it does today. Discarded: showing it earlier with a disabled button, which interrupts the user with something they can't act on, and whose message may change under them.

**Barrier.** Tests with a tool status that doesn't answer until the test lets it, in the state and in the UI. They fail if the reads are joined again or if an unread tool counts as ready. No architecture rule fits: it's the behaviour of one class.

## Risks / Trade-offs

- [A re-read that started before the tool was installed or removed can finish after it and show the old status until the next read] → It already happens today and this change doesn't make it more likely. Left out.
- [The slow read has no progress or cancel] → The text says what is being waited for, PowerShell's timeout bounds it, and a timeout is shown with a retry.
