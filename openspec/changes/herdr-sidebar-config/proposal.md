# Proposal

Issue: #477

## Why

Taxilane adds its sidebar colours to Herdr's `config.toml` from the first state hook, but it resolves that file's path on its own and ignores `XDG_CONFIG_HOME` and `APPDATA`. With either in use it creates a second `config.toml` that Herdr never reads, records the colours as added, and they never show up. The write also replaces a symlinked `config.toml` (a dotfiles repository) with a regular file, and a reload that fails once is recorded as a final rejection.

## What Changes

- The colours go to the config file Herdr reads, resolved only by `HerdrConfigFile`.
- Writing a text file over a symbolic link updates the link's target and keeps the link.
- A reload that fails (Herdr doesn't answer) is tried again at the next report, without leaving the layout in the config. Only a layout Herdr answers it can't apply is final.
- A config that exists but can't be read, or is a broken link, is left alone instead of being overwritten.
- Barriers: an architecture test that keeps Herdr's config path in `HerdrConfigFile`, and a file manager contract scenario for writing over a link.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-integration`: which config the sidebar colours go to, what happens to a linked or unreadable one, and when a failure is final.
- `architecture-rules`: Herdr's config path is resolved in one place.
- `test-double-contracts`: the file manager battery covers writing over a link.

## Impact

- `core`: `HerdrSidebarColors`, `HerdrConfigSource`, `HerdrConfigFile`, `NioFileManager` and the in-memory fake. `cli`: the wiring of the state hook.
- Every other user of `FileManager.writeText` keeps a linked file linked too: Claude Code's `settings.json` and the agents' instructions file.
- Docs: `agents`, `guide/configuration`, `architecture/infrastructure` and `architecture/overview`, in both languages.
