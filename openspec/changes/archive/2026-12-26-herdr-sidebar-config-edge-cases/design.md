# Design

## Context

`HerdrSidebarColors.addOnce()` runs in the background at every state report until `~/.taxilane/herdr-sidebar-colors` exists. It reloads Herdr's config as it is, adds the layout, reloads again and writes the outcome (`added`, `skipped` or `rejected`) in that mark. `HerdrStateHook` discards any exception it throws.

Reproduced with tests on a copy of the repository at 1.5.0's code:

- Read-only config, three reports: three reloads and no mark.
- Config Herdr rejects for another reason, fixed by the user before the second report: the mark is `rejected` and the layout never gets there.

## Goals / Non-Goals

**Goals:**

- A read-only config costs one log entry and no Herdr command.
- An error that isn't Taxilane's never makes the colours give up.
- Both recover on their own once the user fixes the cause.

**Non-Goals:**

- Repairing `rejected` marks left by earlier versions: they can't be told from a real rejection. `docs/agents.md` already says to delete the mark.
- Showing the problem in `taxilane doctor` or in the desktop app.
- Changing `HerdrClient`: its yes or no answer is enough.

## Decisions

**The file manager answers whether a path can be written.** `FileManager` gains `canWriteThroughLink(path)`, the question that goes with `writeTextThroughLink`. The real one follows the link and needs both the file and its folder to be writable, since the write is an atomic replacement, or the nearest existing ancestor to be a writable folder when the file is missing. Discarded: catching the failure of the write, which comes after the reload and can't tell a read-only file from one held open for a moment.

**`read-only` is a mark that doesn't close the matter.** The first report writes it and records the entry. Later reports find it, check the file again without any Herdr command, and go on as usual once it can be written. Discarded: a final mark, which would repeat the second bug with another cause; and a mark in memory, since each report is a new process.

**The mark is written before the log entry.** If the mark can't be written either, nothing is recorded, instead of one entry per report.

**A read-only config that already lays out the sidebar is `skipped`,** without a log entry: there is nothing to add. When what it has is Taxilane's own block, left by an interrupted trial or put there by the user, the mark is `read-only`, also without an entry, so the trial can still be concluded if the file becomes writable.

**The entry goes to the diagnostics log as `BACKGROUND_TASK`.** The hook has no terminal to write to. `NotificationSetup` exposes the log `HostNotificationSetup` already creates, with its redaction, and `HerdrSidebarColors` takes a function to call, so it doesn't know about logs. Discarded: a new kind, which earlier versions would drop when reading the log.

**A rejection before adding the layout ends the report without touching the mark.** The first reload already tells it. It may have seen the layout another session had on trial, so deleting the mark could erase that session's `rejected`. A config that customizes the sidebar is still `skipped`, whatever Herdr answers.

**After taking the layout back, the last reload decides whose fault it was.** If Herdr still rejects the config, the error isn't the layout's and there is no mark. This covers an interrupted trial and an error the user saves meanwhile. If it applies the config or doesn't answer, `rejected` stays final, as today.

**A write that fails on a writable config behaves as today:** no mark, and the next report tries again.

## Risks / Trade-offs

- [While Herdr rejects the config, each report asks it to reload once] → One short background command, as when Herdr doesn't answer. Remembering the rejected content would avoid it, at the price of a second state to keep.
- [A config with a permanent warning Herdr tolerates never gets the colours] → It didn't get them before either. The layout can be added by hand, as `docs/agents.md` explains.
- [Two sessions reporting at once can both record the entry] → One extra line in a bounded log.
- [An administrator can write read-only files, so the read-only tests don't apply to them] → Those tests are skipped there; the in-memory ones always run.
