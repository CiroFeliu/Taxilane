## Why

A `git` read that runs out of time, as on a loaded machine, is taken as an answer about the multirepo. While checking the declared repositories it reads as "isn't a Git repository", so a healthy multirepo is rejected as invalid by every command that resolves it and `taxilane doctor` reports its repositories as missing. While looking for an enclosing repository it reads as "there is none", so the declaration passes without having been checked.

The CLI and the desktop app also disagree: `taxilane multirepo list` applies the declaration rules and the sidebar only parses the file, so a declaration that breaks a rule is invalid in one and available in the other.

Issue: #480

## What Changes

- A timeout, or any other failure to read, is told apart from an invalid declaration and from a folder that isn't a repository. Commands fail with the read's own error.
- One listing of the known multirepos, with the rules applied, used by `taxilane multirepo list` and the sidebar.
- A new reason for a multirepo that couldn't be read: `read-failed` in the JSON output, with the error as its detail, and its own text in the app. A declaration file that exists but can't be opened has this reason too, instead of `invalid-declaration`.
- `taxilane doctor` and the app's installation check warn that the multirepo or the repository couldn't be read, instead of failing.

## Capabilities

### New Capabilities

### Modified Capabilities
- `multirepo-groups`: a read that fails isn't an invalid multirepo, and `multirepo list` reports it as `read-failed`.
- `multirepo-desktop`: the sidebar applies the same rules as the CLI and shows the new reason.
- `multirepo-trust`: forgetting a multirepo whose declaration can't be opened says so.
- `installation-check`: a failed read is a warning.

## Impact

- `core`: `ResolveMultirepoUseCase`, `CheckMultireposUseCase`, `JsonMultirepoSource`, `KnownMultirepos`, `InstallationCheck` and its texts.
- `cli`: `multirepo list` and `multirepo trust --revoke`.
- `desktopApp`: `AppContainer.knownMultirepos` and the translations.
- `docs/guide/cli.md` and `docs/architecture/domain.md`, with their translations.
- A client that reads the JSON of `multirepo list` or `trust --revoke` can find the new reason.
