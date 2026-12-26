## Why

A multirepo's declaration can come from a cloned repository, and its folder can have any name. `taxilane multirepo list`, `multirepo trust` and the app's review escape the control and invisible characters of names and paths, but other places print them as they are, so a name can hide text, reverse it or pass for another one. Some invisible characters, such as U+3164 or the variation selectors, aren't escaped or rejected anywhere.

Issue: #492

## What Changes

- Every place of the CLI and the app that shows a multirepo's name, or a path of it, shows its invisible characters escaped: `multirepo show` and the other `multirepo` commands, the hooks' context for agents, `doctor` and the installation check, the sidebar, the views, the dialogs and the errors.
- Errors escape the name or the path they carry, not the whole message, so Git's line breaks are kept.
- One definition of invisible character, used to escape and to validate. It adds the characters Unicode defines as invisible by default (variation selectors, Hangul fillers such as U+3164, the combining grapheme joiner) and the blank braille pattern U+2800.
- U+FE0F stays allowed only where an emoji needs it, as in `❤️` or `1️⃣`. Anywhere else it's an invisible character.
- A declaration, `env`, `envFile` or pool's variable that holds one of the added characters becomes invalid.
- `multirepo init`, `add-repo` and `worktrees-root` fail instead of writing a path that would be rejected.
- The diagnostic report and log keep hiding a path that is shown escaped, and the report hides the multirepo's name.

## Capabilities

### New Capabilities

### Modified Capabilities
- `input-validation`: what an invisible character is, for every value that rejects or escapes them.
- `multirepo-groups`: the commands and the agents' context escape names and paths; the declaration rejects the added characters.
- `multirepo-desktop`: the app escapes names and paths wherever it shows them.
- `worktree-environment`: templates and `envFile` reject every invisible character.
- `local-diagnostics`: a path shown escaped is hidden too.
- `architecture-rules`: the sources use the same definition, and a multirepo's name or path isn't put in a text unescaped.

## Impact

- `core`: `PrintableText.kt`, `Multirepo.kt`, `KnownMultirepos.kt`, `WorktreeEnvironment.kt`, `WorktreeError.kt`, `ResolveMultirepoUseCase`, `ConfigureMultirepoUseCase`, `GroupContext`, `InstallationReportText`, `Redactor` and the architecture tests.
- `cli`: `TaxilaneCli.kt` (within its length cap), `UnresolvedReasonText.kt`, `AppTargets.kt`, `LegacyText.kt`.
- `desktopApp`: the multirepo views and dialogs, the sidebar, and the error, installation and migration texts in both languages.
- `docs/guide/multirepo.md`, `docs/guide/configuration.md`, `docs/architecture/overview.md` and `docs/architecture/infrastructure.md`, with their translations.
- The JSON output doesn't change: it keeps the exact names and paths.
