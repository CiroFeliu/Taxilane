# Tasks

## 1. Regression tests, seen failing first

- [x] 1.1 In `HerdrSidebarColorsTest`, "a read-only config causes no second reload" and "an already rejected config is left alone and without a mark"
- [x] 1.2 In the same file: a read-only config that becomes writable gets the colours, one that already lays out the sidebar is `skipped` without an entry, and an unrelated error during the trial or after an interrupted one leaves no mark
- [x] 1.3 In `HerdrSidebarConfigTest`, the read-only case with real files expects no reload and a single notice, also through a link

## 2. Whether a path can be written

- [x] 2.1 Add the read-only and missing file scenarios to `FileManagerContract`, with a hook to make a file read-only in each implementation
- [x] 2.2 Add `canWriteThroughLink` to `FileManager`, `NioFileManager`, `InMemoryFileManager` and `FakeFileManager`, with a test in `NioFileManagerTest` for a writable file in a read-only folder

## 3. Sidebar colours

- [x] 3.1 In `HerdrSidebarColors`, check that the config can be written before the first reload, with the `read-only` mark and a single notice
- [x] 3.2 End without a mark when Herdr rejects the config as it is, or still rejects it without the layout
- [x] 3.3 Adapt the existing tests that use a Herdr that rejects everything as if it rejected the layout

## 4. Diagnostics log

- [x] 4.1 Expose the log in `NotificationSetup` and record the notice from `HerdrStateHook.kt`
- [x] 4.2 Test in the CLI that several reports with a read-only config leave one entry

## 5. Docs and validation

- [x] 5.1 Update `docs/agents.md` and `docs/agents.es.md`
- [x] 5.2 `./gradlew test koverVerify`, `./gradlew detekt detektBaselineCheck` and `RatchetTest` against `origin/develop`, through `taxilane build run`
- [x] 5.3 `code-review high` on the uncommitted change, and fix what holds up
