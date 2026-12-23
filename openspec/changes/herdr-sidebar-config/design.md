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

**`NioFileManager.writeText` resolves the link, not the use case.** With an existing target it writes atomically over `toRealPath()`. Every user file Taxilane edits gets the same treatment, and the contract battery can check it. Discarded: resolving it in `HerdrSidebarColors`, which would leave the same bug in Claude Code's settings.

**A broken link is still replaced by a file.** It has no target to update, and following it would let a link committed to a repository choose where a new file is created, since some callers write only when the path doesn't exist. The colours don't write over a broken link at all.

**Reload before writing.** The colours first ask Herdr to reload the config as it is. If Herdr doesn't answer, nothing is written nor marked, so retrying at each report never touches the user's file. If the reload after the write fails, the config is restored and nothing is marked either. Discarded: counting attempts in the mark, which adds a state and still rewrites the config each time.

**Only an answer is final.** Herdr answering that it didn't apply the config cleanly still restores the file and records `rejected`.

**A config that can't be written is recorded as `skipped`.** It is managed by something else (a read-only store), and trying on every hook would reload Herdr for nothing. A config that can't be read is left alone without a mark: noticing it costs one read.

**The architecture rule looks at string literals.** Production code outside `HerdrConfigFile.kt` fails when it names `HERDR_CONFIG_PATH`, has a literal with `herdr/config.toml`, or has a `config.toml` literal within two lines of a `herdr` one. It has no exception list. A `config.toml` of another tool isn't reported.

## Risks / Trade-offs

- [Writing through a link reaches files outside the folder that holds it] → Only when the target already exists, and only for files the user asked to edit or that Taxilane already checks to be inside the worktree. Reads already followed the link, so the old behaviour copied the target's content into the repository.
- [One more reload the first time] → A single short command, in the background.
- [A reload that never works, such as a Herdr without that command, is asked at every report] → One background command per report, with the config untouched.
