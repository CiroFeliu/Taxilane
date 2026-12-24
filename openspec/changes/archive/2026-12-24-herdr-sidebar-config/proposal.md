# Proposal

Issue: #477

## Why

Taxilane adds its sidebar colours to Herdr's `config.toml` from the first state hook, but it resolves that file's path on its own and ignores `XDG_CONFIG_HOME` and `APPDATA`. With either in use it creates a second `config.toml` that Herdr never reads, records the colours as added, and they never show up. The write also replaces a symlinked `config.toml` (a dotfiles repository) with a regular file, and a reload that fails once is recorded as a final rejection.

## What Changes

- The colours go to the config file Herdr reads, resolved only by `HerdrConfigFile`.
- The file manager gains a write that goes through a symbolic link, updating its target and keeping the link and the target's permissions; the colours use it.
- A reload that fails (Herdr doesn't answer) is tried again at the next report, without leaving the layout in the config. Only a layout Herdr answers it can't apply is final.
- A config that exists but can't be read, or is a broken link, is left alone instead of being overwritten.
- Barriers: an architecture test that keeps Herdr's config path in `HerdrConfigFile`, and a file manager contract scenario for writing through a link.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-integration`: which config the sidebar colours go to, what happens to a linked or unreadable one, and when a failure is final.
- `architecture-rules`: Herdr's config path is resolved in one place.
- `test-double-contracts`: the file manager battery covers writing through a link and over it.

## Impact

- `core`: `HerdrSidebarColors`, `HerdrConfigSource`, `HerdrConfigFile`, `NioFileManager` and the in-memory fake. `cli`: the wiring of the state hook.
- `FileManager.writeText` doesn't change, so no other file Taxilane writes is affected.
- Docs: `agents`, `guide/configuration`, `architecture/infrastructure` and `architecture/overview`, in both languages.
