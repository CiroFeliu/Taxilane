# Proposal

Issue: #382 (https://github.com/CiroFeliu/Taxilane/issues/382)

## Why

Replacing the launcher ShogunAi installed ignores where the new `taxilane` command ended up. On macOS and Linux, when no writable folder is on the `PATH`, the new link falls back to `~/.local/bin`, which isn't on the `PATH`, and the legacy `shogun` links are deleted anyway: neither command works from the shell any more. On Windows the migration never says the terminal must be restarted to pick up the new folder.

## What Changes

- On macOS and Linux, the legacy `shogun` links are replaced only when the new `taxilane` command is in a folder on the `PATH`. Otherwise they are left untouched and the launcher step fails with a reason that names the folder where `taxilane` was installed and asks to add it to the `PATH` and migrate again.
- On Windows, when the new folder isn't yet on the `PATH` the running process sees, the migration reports that the terminal and Claude Code must be restarted.
- `taxilane migrate` prints that line, `taxilane migrate --json` gains a `restartNeeded` field, and the desktop app's leftovers notice shows it after migrating.
- Out of scope: the hooks step of the migration (#384).

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `legacy-name-migration`: new requirement on replacing the launcher: the legacy links are kept when the new command isn't on the `PATH`, and the migration reports when a restart is needed.

## Impact

- `core/src/main/kotlin/dev/taxilane/domain/usecase/CommandLineTool.kt`, `MigrateLegacyLeftoversUseCase.kt`, `engine/LegacyLeftovers.kt`, `domain/model/LegacyLeftover.kt` and their tests.
- `cli/src/main/kotlin/dev/taxilane/cli/LegacyText.kt` and `LegacyTextTest`.
- The desktop app's leftovers notice and its English and Spanish strings.
- No change to installing the `taxilane` command from the desktop app's settings.
