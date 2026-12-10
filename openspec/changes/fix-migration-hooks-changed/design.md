# Design

## Context

`replaceHooks` runs `hooks.replaceLegacy(path)`, which returns whether it rewrote the file, then adds the path to `outcome.changed` when the leftover is in a repository, then runs `hooks.install(path)` when hooks are updated, which returns the `HooksPreview` of what it wrote. Both results are thrown away.

## Goals / Non-Goals

**Goals:**
- The report names a repository's settings file only when this step wrote it.

**Non-Goals:**
- A home folder that is itself a Git repository lists its user settings twice among the leftovers (once as user hooks, once as repository hooks). The first entry rewrites the file without listing it, so with this change the second finds nothing to write and the file isn't named. Before, it was named by accident of the second entry. Deduplicating hooks leftovers by path is a separate change.
- No change to `ClaudeCodeHooks` or to how leftovers are detected.

## Decisions

- **Decide from what the hooks step returns.** `changed = replaceLegacy(path).getOrThrow()`, then `changed = changed or !install(path).getOrThrow().isEmpty` when hooks are updated, and the path is added once at the end when it is in a repository and `changed`. Alternative discarded: comparing the file's text before and after, which duplicates what `ClaudeCodeHooks` already reports.
- **The order of the report stays the same.** The path is added after both steps instead of between them; nothing else writes to `outcome.changed` inside `replaceHooks`, so the list keeps its order.
- **Test through a detection that disagrees with the file.** The unchanged case isn't reachable through the fixture's own detection, which only reports a leftover when the file has legacy commands. The test builds the use case with a detection that reads legacy hooks from one file manager while the hooks step reads settings already up to date from another, which stands for a file brought up to date after detection.

## Risks / Trade-offs

- [Conflict with PR #394, which touches the same use case and test] → the diff stays inside `replaceHooks` and adds one test at the end of the file.
