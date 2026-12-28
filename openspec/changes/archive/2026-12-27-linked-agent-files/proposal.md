# Proposal

Roadmap: "Robustness", keeping Claude Code's `settings.json` and the agents' instructions file linked.

## Why

People who keep their agents' configuration in a dotfiles repository link `~/.claude/settings.json`, `~/.codex/AGENTS.md` or `~/.gemini/GEMINI.md` to it. Installing, updating or removing Taxilane's hooks or its guide block replaces that link with a regular file, so the dotfiles stop receiving changes without any notice. Following every link isn't safe either: a repository's `.claude/settings.json` or `AGENTS.md` may come from a third party, and a link in it could lead the write to any file of the user.

## What Changes

- User files (Claude Code's user settings, Codex's and Gemini's instructions) are written at the end of their link, wherever it is, and the link stays.
- Repository files (`--project`, `guide --file` inside a repository, and the migration of a repository's hooks) are written through their link only when it ends inside the same working tree and outside its `.git`. Otherwise nothing is written and the error names the file and where it leads. This also covers a linked `.claude` folder, which today already takes the write outside.
- A broken link, a chain that ends nowhere or a loop is left as it is, with an error, instead of being replaced by a new file.
- A file or link target that can't be written is left as it is, with an error, before asking for confirmation. Today a read-only `settings.json` is replaced.
- A file that exists but can't be read as text is left as it is. Today it is taken as empty and replaced, which loses its content.
- The confirmation says where a linked file leads, in the command line and in the desktop app.
- The migration names the file it really changed among the files to commit.

## Capabilities

### New Capabilities

- `agent-file-writes`: how Taxilane writes the settings and instructions files of agents when they are links, can't be written or can't be read.

### Modified Capabilities

- `legacy-name-migration`: the files to commit name a linked settings file's target.
- `test-double-contracts`: the file manager battery covers broken links, loops and chains when asking whether a path is inside a root, and real paths.

## Impact

- `core`: `ClaudeCodeHooks`, `AgentInstructionsBlock`, `MachineUninstall`, the legacy migration, a new query in the `FileManager` port with its adapter and fakes, and a new typed error.
- `cli`: `hooks` and `guide` commands. The guide block commands move out of `TaxilaneCli.kt`, which is at its length cap.
- `desktopApp`: the hooks section of Settings and the error texts in both languages.
- Docs: `docs/agents.md` and `docs/roadmap.md`, in both languages.
- No new dependency and no change to the `--json` documents' fields.
