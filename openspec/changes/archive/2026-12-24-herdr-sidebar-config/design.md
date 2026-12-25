# Design

## Context

See proposal.md for the motivation. `HerdrConfigFile` already resolves the path as Herdr does (`HERDR_CONFIG_PATH`, `XDG_CONFIG_HOME`, `APPDATA` on Windows, `~/.config`), behind the `HerdrConfigSource` port. `NioFileManager.writeText` writes a temporary file and moves it over the path, which replaces a link. The colours run in the background on every state hook until their mark (`~/.taxilane/herdr-sidebar-colors`) exists, so anything that isn't marked is repeated often.

## Goals / Non-Goals

**Goals:**
- One place that knows where Herdr's config is.
- Never replace a user's link, nor overwrite a config Taxilane couldn't read.
- Retry without rewriting the user's config on every hook.

**Non-Goals:**
- Repairing what earlier versions did: a stray `config.toml`, a replaced link or a mark already written. A mark doesn't say which of those happened, and trying again on `added` would bring back a layout the user deleted. Deleting the mark makes Taxilane try again, and the docs say so.
- Changing `writeAtomically`, which also writes Taxilane's own data files, or `FileManager.copy`.

## Decisions

**`HerdrConfigSource` gains `configPath()`** and `HerdrSidebarColors` takes the port instead of a variable reader. Discarded: passing the resolved path as a string, which lets any caller build it by hand again.

**A separate `FileManager.writeTextThroughLink`, not a change of `writeText`.** The issue asks for writing over a link to update its target. Doing that in `writeText` would change every caller, and the code review showed it makes some of them unsafe: the environment file could overwrite a tracked file it links to, a link committed to a repository could redirect project-level commands to the user's global settings, and a linked file that can't be read would be lost. Each caller has to be checked before it moves to the new operation; this change moves only the sidebar colours. The contract battery covers both operations.

**The target keeps its permissions.** The atomic write's temporary file is private to the user, which would otherwise close a shared file.

**A broken link is replaced by a file.** Following it would let a link choose where a new file is created. The colours don't write over a broken link at all.

**Reload before reading and writing.** The colours first ask Herdr to reload the config as it is. If it doesn't answer, nothing is written nor marked, so retrying at each report never touches the user's file. The config is read after that answer, so what the user saves meanwhile isn't lost. Discarded: counting attempts in the mark, which adds a state and still rewrites the config each time.

**An error is an outage, not a rejection.** Herdr answers a config it can't use with a status and diagnostics in a normal response, so a failed or timed out command says nothing about the layout. The config is restored and the next report tries again. Only an answer that the config wasn't applied cleanly is final.

**Undoing the layout keeps the user's edits.** If the file is no longer what Taxilane wrote, only its block is removed.

**Taxilane's own block without a mark is an interrupted trial**, such as a session closed while Herdr reloaded. It is concluded with the reload already made: kept if applied, removed otherwise.

**Each reload waits at most 5 seconds**, like the rest of the report, because the report waits for the colours. The report can't go first: it may keep watching the pane for hours.

**A pending retry deletes the mark.** Another session's report may read the config while the layout is on trial, settle it on its own. Discarded: a lock file, for a race that only matters when Herdr stops answering in between.

**A config that can't be read or written is left alone without a mark**, since the cause can be temporary, such as a file held open by an editor on Windows. The write refuses a read-only target, which an atomic move would replace.

**The architecture rule looks at string literals.** Production code outside `HerdrConfigFile.kt` fails when it names `HERDR_CONFIG_PATH`, has a literal with `herdr/config.toml`, or has a `config.toml` literal right after a `herdr` one, at most two lines below. It has no exception list. A `config.toml` of another tool isn't reported.

## Risks / Trade-offs

- [Claude Code's `settings.json` and the instructions file are still replaced when they are links] → Existing behaviour, out of this issue; moving them needs the checks named above.
- [One more reload the first time] → A single short command, in the background.
- [A reload that never works, such as a Herdr without that command, is asked at every report] → One background command per report, with the config untouched.
