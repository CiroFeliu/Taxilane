# Design

## Context

`replaceHooks` runs `hooks.replaceLegacy(path)`, which returns whether it rewrote the file, then adds the path to `outcome.changed` when the leftover is in a repository, then runs `hooks.install(path)` when hooks are updated, which returns the `HooksPreview` of what it wrote. Both results are thrown away.

## Goals / Non-Goals

**Goals:**
- The report names a repository's settings file only when this step wrote it.

**Non-Goals:**
- The rewrite of outdated user hooks after the cleanup (`updateRenamedUserHooks`) still isn't reported when the home folder is a Git repository. It was already left out before this change and touches neither `replaceHooks` nor its report.
- No change to `ClaudeCodeHooks` or to how leftovers are detected.

## Decisions

- **Decide from what the hooks step returns.** `replaceHooks` records a settings path as written when `replaceLegacy` returns `true` or `install` returns a non-empty `HooksPreview`, and lists it right away when the leftover is in a repository. Alternative discarded: comparing the file's text before and after, which duplicates what `ClaudeCodeHooks` already reports.
- **Mark the path as soon as it is written.** Deciding once after both steps would drop a file `replaceLegacy` already rewrote when `install` then fails, which the report listed before this change.
- **Remember written settings across leftovers.** When the home folder is a Git repository, the user settings are also the repository's, and detection lists them twice: first as user hooks, then as repository hooks. The first entry does the writing and isn't listed; the second finds nothing to write. The outcome keeps the settings paths written by any hooks entry, so the repository entry lists a file an earlier entry wrote. Alternative discarded: deduplicating hooks leftovers by path in detection, a wider change in another use case.
- **Test through a detection that disagrees with the file.** The unchanged case isn't reachable through the fixture's own detection, which only reports a leftover when the file has legacy commands. The test builds the use case with a detection that reads legacy hooks from one file manager while the hooks step reads settings already up to date from another, which stands for a file brought up to date after detection.

## Risks / Trade-offs

- [Conflict with PR #394, which touches the same use case and test] → the diff stays inside `replaceHooks` and adds one test at the end of the file.
