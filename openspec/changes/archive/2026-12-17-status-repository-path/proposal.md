## Why

`taxilane status [--json]` only reads the repository of the current directory, so a client that can't set the working directory of a process it starts has to wrap the call in a shell (`sh -c 'cd "$1" && shift && exec "$@"'`). Godot's `OS.execute_with_pipe`, used by Little Airfield, is one such client.

Issue: #433

## What Changes

- `taxilane status [--json] [<path>]` reads the repository containing `<path>` instead of the current directory, with the same output as running it inside `<path>`.
- A relative `<path>` is resolved against the current directory; any folder of the repository (its main checkout, a linked worktree or a subfolder) gives the same result.
- A multirepo folder given as `<path>` prints its groups, as running `status` there does.
- A `<path>` that doesn't exist, isn't a folder or isn't inside a Git repository fails with a message naming it on standard error, nothing on standard output and exit code 1.
- More than one path is a usage error with exit code 2.
- The reading of one repository's status no longer depends on the process's working directory, so `taxilane status --all` (#432) can read several repositories in one process.
- `taxilane help status` and `docs/guide/cli.md` (and its Spanish translation) document the argument.

## Capabilities

### New Capabilities

### Modified Capabilities
- `command-line-tool`: `taxilane status` takes an optional path to the repository it reads.

## Impact

- `cli`: the `status` parser and `CliCommand.Status` (an optional path), and the status command, moved out of `TaxilaneCli.kt` (at its length cap) into a file of its own that reads a repository given by directory.
- `docs/guide/cli.md`, `docs/guide/cli.es.md`, `CliHelp.kt`.
- No change in `core` or the desktop app; the desktop app's executable gets the argument through the same parser.
