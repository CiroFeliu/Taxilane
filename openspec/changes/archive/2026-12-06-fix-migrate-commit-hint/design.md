# Design

## Context

- `MigrateLegacyLeftoversUseCase` cleans a `Hooks` leftover with `ClaudeCodeHooks.replaceLegacy`, which only rewrites `shogun hook ` prefixes. Hooks that ShogunAi installed before the `PreToolUse` entries (desktop-turn, build-turn) existed stay outdated after the rename.
- Every `ClaudeCodeHooks` write (`install`, `uninstall`, `replaceLegacy`) parses the file into a `JsonObject` and writes `render(...)`: kotlinx pretty printing with two spaces and a final newline. Any file with another indentation, inline arrays or objects, or no final newline comes back reformatted as a whole.
- `LegacyMigrationReport.renamedFiles` lists the legacy paths (`.shogunai.json`), and both the CLI and the desktop app print them as "Commit the renamed files". The report doesn't know which files were written.
- The same clean-up runs from three entry points: `invoke` (CLI `migrate`), `migrateMachine` (desktop "Migrate") and `replaceUserIntegrations` (silent desktop startup).
- Issue #363 (hooks status from a worktree) is being fixed in parallel and touches how the settings path is resolved; this change doesn't touch that resolution (`projectSettingsPath`, the CLI's `hooks status` paths).

## Goals / Non-Goals

**Goals:**
- A settings write changes only the text of the members it changes.
- After `migrate`, the migrated settings report `INSTALLED`.
- The hint names exactly what changed on disk in a repository.

**Non-Goals:**
- Preserving formatting inside a hook event array that changes: the changed array is re-rendered whole, with the file's indentation.
- Changing what the desktop app does silently at startup (still a rename only, per "Replace user-level integrations at startup").
- Relative paths in the hint: paths stay absolute, as today.

## Decisions

### Format-preserving writes through a JSON text patch
A new pure helper, `JsonTextPatch`, takes the original text and the new `JsonObject` and edits the text member by member: for objects present in both, it recurses; a member whose value differs and isn't an object on both sides gets its value span replaced by the new value rendered with the file's indentation at that depth; removed members are cut with their separator; added members are inserted before the closing brace. The indentation unit is the shortest leading whitespace among the file's indented lines (two spaces when a multi-line file has none), and the line ending is `\r\n` when the file uses it. The final newline is kept because the text outside the patched spans is untouched. A file written on one line stays on one line. When the text can't be scanned, the write falls back to a full render with two-space indentation, keeping the original's final newline or its absence. The patched text isn't parsed again: `ClaudeCodeHooks` only patches text it has just parsed as a valid object, and a reparse check would add a branch no input reaches, against `core`'s 100% branch coverage; the patch's tests compare whole texts instead. `ClaudeCodeHooks` routes all three writes through it.

Alternatives: (a) only detect indentation and re-render the whole file. Simple, but a file with inline blocks or keys in a style kotlinx doesn't produce (Claude Code itself writes `JSON.stringify` output, which matches; hand-edited files often don't) still gets a noisy diff, which is what the issue reports. (b) textual replacement of `"shogun hook …"` literals: fixes the rename only, not the hook update that now follows it.

### Migration brings the hooks up to date
The `Hooks` clean-up in `invoke` and `migrateMachine` runs `replaceLegacy` and then `install` on the same file. `replaceLegacy` first renames in place, so hooks keep their position; `install` then only touches the events that still differ. `replaceUserIntegrations` passes a flag so it keeps renaming only. Because startup already renamed the user hooks, a later migration no longer sees them as a leftover; so `invoke` and `migrateMachine` also install the user settings' hooks when they read as outdated (never when missing, and never when the file is invalid).

Alternative: run only `install`. It already treats `shogun hook` entries as Taxilane's and replaces them, but it moves them to the end of their event and re-renders every event that had a legacy command, where renaming first leaves the untouched groups in place.

### Report carries changed and removed files
`LegacyMigrationReport` gains `changedFiles` and `removedFiles`, filled by the use case right after each write, so a step that fails halfway still names what it already wrote: a rename adds the new file to `changedFiles` only when it wrote it (a new file already in place wins and is not touched) and adds the legacy path to `removedFiles` once deleted; a repository `Hooks` clean-up adds its settings path to `changedFiles` once the rename wrote it. User settings are never listed: they aren't in a repository. `renamedFiles` stays as it is, because `taxilane migrate --json` is read by scripts and removing a field would break them. The CLI and the desktop app print one sentence built from both lists.

## Risks / Trade-offs

- [The text patch misreads an unusual file (odd whitespace, escapes, duplicate keys)] → It only runs on text that already parsed as a JSON object, its tests cover escapes, nesting, strings holding brackets and every add/remove position, and anything it can't scan falls back to a full render.
- [Adding members into a one-line object produces mixed layout] → Still valid JSON and limited to the hooks Taxilane manages; settings Taxilane doesn't touch keep their text.
- [Bringing hooks up to date adds `PreToolUse` entries the user may not have had] → They are part of the current installation; `taxilane hooks install` would add the same, and `migrate` shows the plan before asking.
