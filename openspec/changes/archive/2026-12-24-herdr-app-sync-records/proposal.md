# Proposal

## Why

Two gaps in what is recorded while a worktree is being provisioned make the Herdr app sync act on wrong information:

- The provisioned mark is written before the work. If Taxilane is quit or killed during, say, `npm install`, the checkout counts as provisioned forever, is never completed and no failure is recorded (#476).
- A worktree removed with Taxilane while the sync is provisioning it isn't recorded as Taxilane's removal, because the sync doesn't track it yet. With branch deletion on, the next check deletes its merged branch although the user kept it. A removal that can't be recorded is also discarded silently (#479).

## What Changes

- The mark has two states: in progress, with the process that owns it, and done, written when provisioning ends. An in-progress mark whose process is gone doesn't count as provisioned, so the sync completes that checkout.
- The sync waits for a checkout another live process is still provisioning, instead of recording it as done.
- A cancelled creation or provisioning leaves no mark.
- Marks written by earlier versions keep counting as provisioned.
- Any removal by Taxilane inside the Herdr app's watched folder is recorded, tracked or not, and one recorded during a check survives that check.
- A removal that can't be recorded is reported: in the desktop app's diagnostics log, and as a warning on the command line.
- A new architecture rule stops use cases from discarding the result of `runSuspendCatching`.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-app-integration`: interrupted and ongoing provisionings, removals during a check, unrecorded removals.
- `repository-provisioning`: what the provisioned mark means and when it is written.
- `test-double-contracts`: the fake and the real record store agree on marks whose owner is gone.
- `architecture-rules`: discarded failures in use cases.

## Impact

- `core`: `ProvisioningRecordStore` and its implementation, worktree creation and provisioning, the Herdr app sync, `CloseHerdrAppSpacesUseCase`, `EngineOptions`.
- `cli` and `desktopApp`: only the wiring that receives the report.
- Docs: `docs/architecture/domain.md` and `overview.md`, with their translations.
- No setting, command or file name changes.
