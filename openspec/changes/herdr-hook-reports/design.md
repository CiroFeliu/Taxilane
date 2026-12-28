# Design

## Context

See proposal.md for the four bugs. What shapes the approach:

- Each report to Herdr runs in its own background process (`taxilane hook herdr-state`), started by the `agent-state` or `session-start` hook. Two watches of one pane are two processes, so they can't share memory.
- Herdr's `agent list` and `pane get` show the pane's `display_agent` and `state_labels`, but not the sequence of the last report it accepted. Read from the running Herdr with read-only commands only.
- `TaxilaneCli.kt` is at its length cap (2967 lines), which is never raised.
- `core` must keep 100% of its lines and every branch covered, `cli` too.

## Goals / Non-Goals

**Goals:**

- Fix #565, #566, #567 and #568 with the barrier test each issue names.
- One rule for "this executable is Claude Code", used by the three places that ask.

**Non-Goals:**

- Recognising Claude Code installed through npm, whose process is `node`. It isn't recognised today either and no issue covers it.
- Changing the time written to the session record (`updatedAt`), which other features read.
- Changing the `idle_prompt` case: it still leaves a pane in background to the report that watches it.

## Decisions

### One rule for Claude's executable, in the domain

`isClaudeExecutable(command)` in `core/domain/model` accepts a last path segment `claude` or `claude.exe`, or a path whose two folders above the file are `claude/versions`. Both separators are accepted. `claudeAncestorPid` (`cli`) and `isLiveClaudeProcess` (`core`) call it, so `claudeAncestorPid` also gains `claude.exe`.

Alternative discarded: resolving `~/.local/bin/claude` and comparing it with the process's executable. It needs the file system and the user's home in a function that today only reads a string, and it fails when Claude Code updates itself while a session runs, since the link then points at a newer version.

Matching on the folders also covers Linux reporting `<path> (deleted)` after an update removed the running version's file.

### `compact` is the only source that continues a session

`SessionStart` clears unless `source` is `compact`. The clear exists to remove a label a dead session left behind; `startup` and `resume` are a process or conversation that starts, and `clear` and `fork` give the pane a new conversation whose state isn't the old label's. After a compaction the same turn goes on and its label is still true.

A missing or unknown `source` clears, as today: a stale label that stays is worse than a label cleared until the next event, which arrives within the same turn.

Alternative discarded: clearing only on `startup`. A session resumed or cleared in a pane would keep `done` from the conversation before.

### The sequence is taken where the command is dispatched

`hookAgentState` receives the arrival time as a parameter, read in the dispatch line of `TaxilaneCli.run` before the hook reads its input or runs Git. This keeps `TaxilaneCli.kt` at its length. The session record keeps the time it is written.

`hookSessionStart` already reads the time before any other work.

### The newest watch of a pane is written to a file

`HerdrWatchClaims` (`core/domain/usecase`, over the `FileManager` port) keeps one file per pane in `~/.taxilane/herdr-watches/`, named after the pane id reduced to `[A-Za-z0-9_.-]`, holding the sequence of the newest report that watches it.

- A report that starts a watch writes its sequence, unless the file already holds a higher one.
- Each check of a watch reads the file first; a higher sequence ends the watch with nothing reported, before listing processes.
- A watch that ends removes the file when it still holds its own sequence.
- A read or write that fails counts as "no newer watch": reporting never fails because of this file.

The reporter takes the claims as a constructor parameter; `herdrStateHook` builds them from `ports.fileManager` and `TaxilaneFiles`.

Alternatives discarded:

- Leaving a second `Stop` to the first watch, as `idle_prompt` does: a first watch that died would leave `in background` with nobody watching, and the second `Stop` may carry different conditions (a subagent that ended since).
- Comparing with the session record's `updatedAt`: an `idle_prompt` writes the record without reporting to Herdr, so the watch would stop with nobody taking over.
- Finding and stopping the older process: listing and killing processes from a hook is riskier than a file.
- Herdr's metadata tokens (`--token`): nothing read from Herdr shows them back, and trying it needs a write to the user's running Herdr.

The existing reproducing test shares one reporter between both reports. It is rewritten with one reporter per report over a shared `InMemoryFileManager`, which is what two processes are.

## Risks / Trade-offs

- [A watch killed before it ends leaves its file behind] → The file is a few bytes per pane id and the next watch of that pane overwrites it, since sequences are times and only grow.
- [Two reports write the file at the same time] → Read-compare-write isn't atomic; the worst case is the older sequence written last, so the older watch stays until the next report, as before this change.
- [A `fork` that should have kept the label] → It gets cleared and the next event of the session reports again.
- [Claude Code changes the layout of its native installation] → The process isn't found, as before this change; the rule lives in one function with its tests.
