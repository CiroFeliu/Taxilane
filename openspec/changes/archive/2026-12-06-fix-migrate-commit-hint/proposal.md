# Proposal

Issue: #362 (https://github.com/CiroFeliu/Taxilane/issues/362)

## Why

`taxilane migrate` leaves a repository in a state that contradicts what it reports:

- Its closing hint asks to commit `.shogunai.json`, the file it just deleted, and never names `.taxilane.json` or `.claude/settings.json`, which it wrote.
- It rewrites `.claude/settings.json` with its own JSON layout, so the diff to commit touches every line instead of the hook commands it renamed.
- It only renames `shogun hook` commands, so a repository whose hooks came from an older ShogunAi release still reads as outdated in `taxilane hooks status --project` right after `migrate` says nothing is left.

## What Changes

- The migration report lists the files to commit: the files it wrote (`.taxilane.json`, `.taxilane-multirepo.json`, the repository's `.claude/settings.json`) and the legacy files it removed. The CLI hint and the desktop app's notice say "Commit <written files> and the removal of <legacy files>.", and the plan shown before confirming says the hooks are also brought up to date. `taxilane migrate --json` gains `changedFiles` and `removedFiles`; `renamedFiles` stays, with its current meaning, so scripts reading it keep working.
- Writing a Claude Code settings file (migrating, installing or uninstalling hooks) keeps its formatting: every setting and every hook event the write doesn't change keeps its exact text, and the events it changes are written with the file's own indentation.
- `taxilane migrate` and the desktop app's "Migrate" action bring the hooks they migrate up to date with the current version (the same result as `taxilane hooks install` for that file), so no hooks are left outdated. The silent replacement of the user hooks at the desktop app's startup still only renames the commands; the next migration brings those renamed user hooks up to date when they read as outdated.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `legacy-name-migration`: the migration brings migrated hooks up to date and reports the changed and removed files to commit.
- `claude-code-hooks`: writing a settings file keeps its formatting.

## Impact

- `core`: `ClaudeCodeHooks` (format-preserving writes through a new JSON text splicer), `MigrateLegacyLeftoversUseCase` (hooks update, changed and removed files), `LegacyMigrationReport`.
- `cli`: `LegacyText` hint and JSON fields.
- `desktopApp`: the leftovers notice's commit hint and its English and Spanish strings.
- Docs: `docs/guide/cli.md` and `docs/guide/cli.es.md` (`migrate --json` fields).
