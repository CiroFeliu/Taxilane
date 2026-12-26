## Why

Before running a repository's commands, Taxilane shows them and asks for approval. It shows them as they are, so an invisible or control character, such as the bidirectional override U+202E, makes a command look different from the one that runs, and a line break can forge a line of the review. The declaration can come from a cloned repository.

Issue: #534

## What Changes

- Every text that asks for approval or reviews it shows the invisible characters of what the repository declares as `\u` escapes: `taxilane trust`, the prompt of `new` and `provision`, and the app's approval step and project settings. It covers the post-creation commands, the commands of the pools, the variables and the environment file.
- A line break inside a command is shown as `\u000a`. The command isn't rejected: a script passed to an interpreter can have one on purpose.
- The preview of `.taxilane.json` before saving it and the error of a declaration that can't be read are escaped too, and commands also show the spaces that pass for a normal one, such as `\u00a0`.
- The approval, the command that runs and the JSON output keep the exact values.
- The tests fail when a text of the CLI or the app shows a declared command without escaping it.

## Capabilities

### New Capabilities

### Modified Capabilities
- `repository-trust`: what is shown for approval has its invisible characters escaped.
- `architecture-rules`: a declared command isn't put in a text unescaped.

## Impact

- `core`: `ShellQuoting.kt`, `PrintableText.kt`, `WorktreeError.kt`, `PythonEnvironment.kt` and the architecture tests.
- `cli`: a new `ApprovalText.kt`, `TaxilaneCli.kt` (its length cap goes down), `CustomPoolText.kt`, `NodeDependenciesText.kt`, `PythonEnvironmentText.kt`.
- `desktopApp`: `CreateWorktreeDialog.kt`, `ProjectSettingsView.kt`, a new `RepositoryPreviewDialog.kt` and `ErrorDescription.kt`.
- `docs/guide/cli.md`, `docs/guide/configuration.md`, `docs/architecture/domain.md`, `docs/architecture/overview.md` and `docs/architecture/ui.md`, with their translations.
