# Proposal

Issue: #363 (https://github.com/CiroFeliu/Taxilane/issues/363)

## Why

Run from a linked worktree, `taxilane hooks status` reads, and `taxilane hooks install --project` and `taxilane hooks uninstall --project` write, the main checkout's `.claude/settings.json` instead of the worktree's own. The CLI resolves the project settings path from the repository (`resolveRepository`, which returns the main checkout) rather than from the worktree it runs in. Claude Code reads the settings of the worktree a session runs in, so the status is wrong and the install lands where the session doesn't look.

## What Changes

- The project scope of `hooks status`, `hooks install --project` and `hooks uninstall --project` uses the `.claude/settings.json` at the top level of the working tree the command runs in (`git rev-parse --show-toplevel`): the worktree's in a linked worktree, the main checkout's in the main checkout, also from a subfolder.
- The guide's "rules twice" warning (`taxilane guide --status`), which checks whether the SessionStart hook is installed in the project settings, looks at the same file.
- Outside a repository the project scope is still omitted from `hooks status` and `--project` still fails, as today.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `claude-code-hooks`: the project scope is the current working tree's settings, not the main checkout's.

## Impact

- `cli/src/main/kotlin/dev/taxilane/cli/TaxilaneCli.kt`: the three places that build the project settings path.
- No change to `ClaudeCodeHooks.projectSettingsPath` or to the legacy/migrate code (#362 touches it in parallel).
