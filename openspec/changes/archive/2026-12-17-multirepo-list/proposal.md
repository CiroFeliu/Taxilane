# Proposal

## Why

No read command lists the multirepos Taxilane knows ([#435](https://github.com/CiroFeliu/Taxilane/issues/435)). `taxilane multirepo show` only works inside a multirepo, and `taxilane project list --json` doesn't say which multirepo a project belongs to, so a client that wants to group projects by multirepo (such as Little Airfield) would have to read `~/.taxilane/multirepos.json`, which isn't a contract.

## What Changes

- New `taxilane multirepo list [--json]`, which works from any directory and lists every multirepo in `~/.taxilane/multirepos.json`: its name, folder, whether it's approved on this machine, and each repository with its alias, path and the id of the registered project for it (or none).
- Known multirepos that can't be read (folder unreachable, declaration missing or invalid) are listed apart, with the reason, so a client can tell them from an empty list.
- `multirepo list` is the only `multirepo` subcommand besides `init` and `trust` that doesn't need a multirepo in the current directory.
- `docs/guide/cli.md` (and its Spanish translation) and `taxilane help` document the command and its JSON.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `multirepo-groups`: adds the requirement "List the multirepos from the command line", and the scenario "Not a multirepo" of "Show a multirepo from the command line" now leaves out `list` as well as `init` and `trust`.

## Impact

- `cli`: argument parsing (`MultirepoArguments.kt`), a new command file for the listing and its JSON, one dispatch line in `TaxilaneCli.kt`, help text in `CliHelp.kt`.
- `core`: `ResolveMultirepoUseCase` gets a validated listing that moves declarations breaking the declaration rules to the unavailable ones; the rest reuses what `doctor` already reads and the project registry.
- Docs: `docs/guide/cli.md` and `docs/guide/cli.es.md` (only the multirepo lines and the JSON table row).
