# Proposal

## Why

The shared provisioning step writes the `taxilane-provisioned` marker before it copies or links anything and ignores a failure to write it. When Herdr TUI's hook or `taxilane provision` fails partway through, the worktree stays marked. The Herdr app watch then skips the worktree as already provisioned, so it never gets its files. A marker that can't be written is also ignored without a word. In that case the watch provisions a worktree that was already provisioned and runs its post-creation commands a second time.

## What Changes

- The marker is still written before anything is copied, so the watch doesn't provision a checkout that another process is still provisioning. When `taxilane provision` (and every hook through it) fails before the post-creation commands, the marker is cleared. Creation already rolls back the whole worktree.
- A marker that can't be written fails the provisioning, as a provisioning record that can't be written already does (`taxilane new` rolls the worktree back).
- `ProvisioningRecordStore` gains `clearProvisioned` and drops its default `markProvisioned`/`isProvisioned` bodies. Only the explicit `NONE` store marks nothing.
- `FakeProvisioningRecordStore` and `NioProvisioningRecordStore` run one shared contract battery.

Out of scope: retrying a provisioning that the watch itself started and that failed. The spec says it isn't retried automatically, and that stays.

## Capabilities

### New Capabilities

### Modified Capabilities
- `herdr-app-integration`: a checkout whose earlier provisioning failed partway is provisioned by the watch.

## Impact

- `core`: `applyProvisionedFiles` in `WorktreeCreation.kt`, `ProvisionWorktreeUseCase`, `ProvisioningRecordStore`, `NioProvisioningRecordStore`, `FakeProvisioningRecordStore`, a new contract in `core/src/test/kotlin/dev/taxilane/contract/`.
- No CLI, desktop or docs change.
