## Why

Two JSON outputs added since 1.4.1 have shapes that would be hard to live with once a release publishes them, because the CLI's contract is that later versions only add fields.

- `taxilane multirepo list --json` reuses names of the other `multirepo` commands with another type. `repos[].project` is a project id or `null`, and a boolean in `multirepo show --json`. `unavailable` is a list, and a string in `multirepo trust --revoke --json`.
- `taxilane overlap --json` says why it can't tell whether a file would conflict with an English sentence or Git's own message. A script can't tell an old Git from a merge driver without matching text.

Neither shape is in a published version, so correcting them now breaks nobody.

## What Changes

- `multirepo list --json`: `repos[].project` becomes `repos[].projectId`, and the list `unavailable` becomes `unavailableMultirepos`. Its entries keep `path`, `reason` and `detail`.
- `overlap --json`: the `reason` of a pair that is `unknown` becomes a stable label (`git-too-old`, `merge-driver`, `moved-or-deleted` or `check-failed`), and each pair gains `detail`.
- When Git's version can't be read, `overlap` says so instead of taking it for an old Git, in both outputs.
- The rest of the text output of both commands stays as it is, and so does every field 1.4.1 published.
- A test fails when a field changes type between the JSON outputs of related commands, and another when a reason of `unknown` has no label of its own or isn't in the guides.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `multirepo-groups`: the field names of `multirepo list --json`.
- `worktree-overlap`: the reason of an `unknown` pair is a label with a detail.
- `command-line-tool`: a field has one type across the JSON outputs of related commands.

## Impact

- `cli`: `MultirepoListCommand.kt` and `OverlapMergeText.kt`; tests of both commands and a new contract test.
- Docs: `docs/guide/cli.md` and its translation.
- `core`: `OverlapMergeForecaster.kt`.
- No change in the desktop app, dependencies or stored data.
- A client written against a build of `develop` has to read the new names.
