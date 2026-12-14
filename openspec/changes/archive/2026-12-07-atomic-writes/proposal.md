# Proposal

## Why

Fourteen infrastructure files in `core` write their files atomically by copying the same three lines by hand (create a temporary file, write it, move it with `ATOMIC_MOVE`), and none of them deletes the temporary file when writing or moving fails.
A full disk or a permission error therefore leaves `*.tmp` files behind in `~/.taxilane`, in Git admin folders and in repositories, and SonarQube Cloud flags two of the copies as a duplicated block.
`core` already has a shared `writeAtomically` that cleans up after a failure, but nothing stops new code from copying the pattern again.

## What Changes

- The shared helper in `AtomicWrite.kt` becomes the only place that moves files atomically:
  - a form that takes the writing step as a function, for content that is not text with a trailing newline (verbatim text, PNG images);
  - it deletes the temporary file after any failure of the writing step or the move, not only after an `IOException`;
  - its temporary files are hidden (named `.<target>…tmp`), as most of the hand-written copies already did;
  - a `moveAtomically(from, to)` for moving an existing file or folder in one step.
- Every hand-written copy is migrated: `FileAgentSessionStore`, `FileAppRequestChannel`, `JsonComposeProjectRegistry`, `JsonDerivedDataSizeStore`, `JsonOrcaWorkspaceStore`, `NioBuildTurnStore`, `NioCustomPoolLeaseStore`, `NioDesktopTurnStore`, `NioDeviceWaitQueue`, `NioEnvironmentStateStore`, `NioFileManager`, `NioPhysicalDeviceStores`, `NioProvisioningRecordStore`, `RepositoryProvisioningFiles`, `RenderedNotificationImages`, and `NioUserFolderStore`'s folder move.
- Bug fix: a write that fails leaves no temporary file behind, in every file Taxilane writes atomically. Each migrated store gets a regression test, written first and seen failing.
- Behaviour kept on purpose: `NioFileManager.writeText` keeps writing the text verbatim (no newline appended), because it writes users' files.
- Small format change: the JSON files of the compose registry, derived data sizes, Orca workspaces, agent sessions and app requests now end with a newline, like the other machine files. Their readers parse JSON and ignore it.
- New architecture rule: production code uses `StandardCopyOption.ATOMIC_MOVE` only in `AtomicWrite.kt`. The rule has no exception list.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `machine-data-files`: a failed write leaves no temporary file behind.
- `architecture-rules`: atomic moves happen only in the shared helper.

## Impact

- `core/src/main/kotlin/dev/taxilane/infrastructure/`: `AtomicWrite.kt` and the sixteen files listed above.
- `core/src/test/kotlin/dev/taxilane/infrastructure/`: regression tests for each migrated file and new helper tests.
- `core/src/test/kotlin/dev/taxilane/architecture/`: the new rule and its tests.
- No change to public APIs, ports or the CLI's output.
