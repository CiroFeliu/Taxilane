# Proposal

## Why

`taxilane overlap` lists the files several worktrees change at once, but most of those files merge cleanly: two changes in distant parts of a file are no problem.
The person or the agent has to open both versions to know, so a real collision looks the same as a harmless one.
Git can answer it without touching any worktree.

## What Changes

- For each file it lists, `taxilane overlap` says whether merging the worktrees would conflict, pair by pair: it would conflict, it merges cleanly, or it can't tell, with the reason.
- The answer covers what each worktree holds now: commits, uncommitted changes and new files.
- Nothing in the worktrees or the repository changes: no index, file, ref, object or hook run.
- `--json` gains `merge` and `pairs` on each file. Every existing field stays as it is.
- The text output keeps its lines and adds the answer below each file's worktrees.
- Telling needs Git 2.38. With an older one the files are still listed and the answer is that it can't tell.
- The workflow guide's rule tells agents to say which shared files would conflict.

The mark in the control tower is out of this change and stays in the roadmap.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `worktree-overlap`: each shared file tells whether merging its worktrees would conflict, in the text and JSON outputs.
- `agent-workflow-guide`: the overlap rule asks to tell the person which shared files would conflict.

## Impact

- `core`: a new forecast in files of its own, called by `ReadWorktreeOverlapUseCase`; new fields in `WorktreeOverlap.kt`; `FileManager` gains `createTemporaryDirectory`.
- `cli`: `OverlapCommand.kt` and the help text.
- `WorkflowRules.kt`: the text of one rule.
- Docs: the CLI reference, the domain page and the roadmap, in both languages.
- No new dependency. `MergedChanges.kt` isn't edited.
