# Design

## Context

`AtomicWrite.kt` holds `writeAtomically(target, text, privateFile)`: it creates the parent folder, writes a temporary file named after the target, moves it with `REPLACE_EXISTING` and `ATOMIC_MOVE`, and deletes the temporary file when an `IOException` is thrown.
`VersionedJsonFile` and `JsonMultirepoSource` already use it.
Sixteen other places in `core/src/main/kotlin/dev/taxilane/infrastructure/` use `ATOMIC_MOVE` themselves:

| File | Content | Differences from the helper |
|---|---|---|
| `JsonComposeProjectRegistry`, `JsonDerivedDataSizeStore`, `JsonOrcaWorkspaceStore` | JSON | no trailing newline, fixed temp prefix |
| `NioBuildTurnStore`, `NioCustomPoolLeaseStore`, `NioDesktopTurnStore`, `NioDeviceWaitQueue`, `NioPhysicalDeviceStores`, `NioEnvironmentStateStore`, `NioProvisioningRecordStore` | JSON + `\n` | hidden temp prefix |
| `RepositoryProvisioningFiles` | JSON + `\n` (from `render`) | private copy shadowing the helper's name |
| `FileAgentSessionStore` | JSON | no trailing newline; its reader lists `*.json` |
| `FileAppRequestChannel` | JSON | unique file name, move without `REPLACE_EXISTING`; its reader lists `*.json` |
| `NioFileManager.writeText` | the user's text, verbatim | must not append a newline |
| `RenderedNotificationImages` | PNG through `ImageIO` | binary; `ImageIO` can fail with non-`IOException` errors, which its caller catches |
| `NioUserFolderStore.move` | moves an existing folder | not a write |

## Goals / Non-Goals

**Goals:**

- One implementation of atomic writes and moves, which leaves no temporary file behind after any failure.
- A barrier that stops the pattern being copied again.
- No change in what users' own files contain.

**Non-Goals:**

- Changing the locking of machine files or the stores' formats beyond the trailing newline.
- Touching `cli` or `desktopApp`: neither uses `ATOMIC_MOVE` today.

## Decisions

### A writing step as a function, with the text form on top

`writeAtomically(target: Path, privateFile: Boolean = false, write: (Path) -> Unit)` does the work: create the parent, create the temporary file, set private permissions when asked, call `write` with the temporary file, move it into place.
The current `writeAtomically(target, text, privateFile)` keeps its signature and behaviour (trailing newline) and calls the function form.
`NioFileManager` writes verbatim text with `writeAtomically(file) { Files.writeString(it, text) }`, and `RenderedNotificationImages` writes its PNG with `ImageIO.write` in the function.
Alternative discarded: separate `writeBytesAtomically` and `writeTextVerbatim` helpers. `ImageIO` writes to a file, not to bytes, so a bytes variant would render the image into memory first; one function form covers both cases with less code.

### Clean up after any failure

The helper marks the move as done and deletes the temporary file in a `finally` when it isn't, instead of catching `IOException`.
`ImageIO` can fail with `IllegalArgumentException` or a `LinkageError` (missing graphics libraries), which the old copy and the current helper would leave behind.
Catching `Throwable` would trip detekt's `TooGenericExceptionCaught`; the `finally` covers every failure without catching it.

### Hidden temporary files

The temporary file is named `.<target name><random>.tmp`, the convention nine of the copies already use.
It keeps the readers that list a folder (`FileAgentSessionStore` lists `*.json`, `FileAppRequestChannel` lists `*.json`) away from half-written files, since the name ends in `.tmp`, and keeps a leftover from a crash out of the user's sight in repositories.
No reader or test depends on the old temporary names: the only test that looks at them (`RepositoryProvisioningFilesTest`) checks that no `.tmp` file is left.

### Trailing newline for every JSON store

The JSON stores that wrote without a trailing newline now get one from the text form.
Their readers decode JSON with kotlinx.serialization or `Json.parseToJsonElement`, which ignore trailing whitespace, and older Taxilane versions read the files the same way, so the change is compatible both ways.
Keeping them without a newline would need a second text form only to preserve an accident.

### `FileAppRequestChannel` uses the helper too

Its file names are unique (creation time plus a random UUID), so `REPLACE_EXISTING` never applies and the helper's move behaves exactly like the old one.
This keeps the rule without exceptions.

### `moveAtomically` for `NioUserFolderStore`

`NioUserFolderStore.move` renames an existing folder in one step; it isn't a write and has no temporary file.
It moves into `AtomicWrite.kt` as `moveAtomically(from: Path, to: Path)`, so the rule can name a single file and needs no exception list.
Alternative discarded: an exception entry for `NioUserFolderStore`. It would be the list's only entry forever, and an exception list that the ratchet doesn't check could grow silently.

### Creating the parent folder is optional

The helper creates the target's folder by default, as the old copies of the machine stores did.
`NioEnvironmentStateStore` (a worktree's Git admin folder) and `RepositoryProvisioningFiles` (the repository's folder) never created it: a write after the worktree or the repository was removed must fail, not bring back a folder holding a single file.
Both pass `createParent = false`, and each has a regression test that removes the folder and checks the write fails without recreating it.

### The rule: `AtomicMoves` in `DesignRules`

A new rule object scans the code lines (`scanned.code`, so strings and comments don't count) of every production source of every module for `ATOMIC_MOVE`, and reports each line outside `core/src/main/kotlin/dev/taxilane/infrastructure/AtomicWrite.kt` with "moves a file atomically by hand; use writeAtomically or moveAtomically from AtomicWrite.kt".
It catches the atomic option, not every hand-written temporary file: a copy that moves without `ATOMIC_MOVE` would pass.
Flagging `Files.createTempFile` as well would need an exception for `DevicectlPhysicalDevices`, whose temporary file is an output for `devicectl`, not a write, so the gap is left to review.
It has no exception list, so the ratchet needs no change: adding an exception would mean editing the rule itself, which review sees.
It goes in `DesignRules.kt` (188 lines, under the 400 cap) with its unit tests in `DesignRulesTest.kt`, and runs from `RepositoryArchitectureTest`.

### Regression tests

The bug is reproduced through each store's public API by putting a non-empty folder where its file goes: the move fails with `DirectoryNotEmptyException`, and the test asserts that the folder holds no `.tmp` file afterwards.
Written before the migration, each test fails on the old code (the temporary file stays) and passes after it.
`FileAppRequestChannel` is the exception: its target name is random, so a test can't block it. Its cleanup is covered by the helper's tests and the rule guarantees it uses the helper.
`NioDeviceWaitQueue`, `NioEnvironmentStateStore` and `RepositoryProvisioningFiles` are exceptions too: they read the file they are about to replace (and the environment store its machine index) before writing, so a folder in its place makes the read fail before any temporary file exists, and no portable setup lets the read succeed while the move fails. Their tests written this way passed on the old code, so they were left out; like `FileAppRequestChannel`, their cleanup is covered by the helper's tests and the rule.
The helper gets new tests for the function form, for a failure inside the writing step that isn't an `IOException`, and for `moveAtomically`.

## Risks / Trade-offs

- [The newline changes the bytes of five JSON files] → All readers parse JSON; no test compares their raw text without a newline, which the migration will confirm.
- [`NioFileManager.writeText` received relative paths and resolved the parent with `toAbsolutePath()`] → It passes the absolute path to the helper, whose `target.parent` would otherwise be null.
- [Deleting the temporary file in `finally` can itself throw and hide the original error] → `deleteIfExists` on a file the helper just created in the same folder only fails if the folder became unwritable; the helper deletes it with `runCatching` so the original error is the one reported.
- [Two problems found in review are older than this change and stay out of it] → Writing over a symlink replaces the link with a regular owner-only file (`createTempFile` creates it `rw-------`), which the old copies did too; and `RenderedNotificationImages` ignores `ImageIO.write` returning false when no PNG writer exists, which no test can reach. Both are follow-ups.
