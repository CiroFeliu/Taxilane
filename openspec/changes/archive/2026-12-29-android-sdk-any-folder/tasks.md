# Tasks

## 1. Find the SDK among several repositories

- [x] 1.1 Add `locateAmong` to `AndroidSdk`, `LocalAndroidSdk` and `FakeAndroidSdk`, with `locate` delegating to it; verify with `LocalAndroidSdkTest` cases for two repositories, none, the order of the candidates and the labels of `AndroidSdkNotFound`, and that the existing cases pass unchanged
- [x] 1.2 Update the `AndroidSdk` and `LocalAndroidSdk` sections of the architecture pages in both languages; verify with `mkdocs build --strict`

## 2. The port receives the repositories and says what it couldn't read

- [x] 2.1 Rewrite `AndroidSdkOutsideRepositoryTest` for `list(repositories)` and see it fail to compile, then fail
- [x] 2.2 Change `PhysicalDevices.list` to take the repositories, add `DeviceReadProblem` and `PhysicalDeviceListing.unread`, and make `AdbPhysicalDevices` use `locateAmong` and report a missing SDK and a failed `adb devices`; update `DevicectlPhysicalDevices`, `FakePhysicalDevices` and `hostEnginePorts`; verify with 2.1 and with `AdbPhysicalDevicesTest` cases for both problems
- [x] 2.3 Remove `sdkRepository` from `hostEnginePorts`, `cli/Main.kt`, `DesktopSystem` and the test ports; verify with `HostEnginePortsTest` and that `AppContainer.kt` stays within its cap

## 3. The ledger and the use cases

- [x] 3.1 Give `PhysicalDeviceLedger` `knownRepositories` and `repositoryOf` from `TaxilaneEngine`, make `listing` take the repositories, and pass them from `ReadPhysicalDevicesUseCase`, `AcquirePhysicalDeviceUseCase`, `connectedAndroidSerial` and `variablesFor`; verify with ledger tests that a registered project's repository and the worktree's repository reach the source, and that an unreadable catalog doesn't fail the read
- [x] 3.2 Carry `unread` through `DeviceSnapshot` and `PhysicalDevicesState`, add `connectionProblem` to `DeviceOverview` and `HeldDevice`, and `DeviceBlock.Unread`; verify with use case tests that a held device of an unread platform keeps its lease, isn't taken over, isn't acquirable, and that the other platform's devices are unaffected
- [x] 3.3 Move the texts of `PhysicalDeviceUnavailable` and `holdNote` to `PhysicalDeviceTexts.kt`, add the unread reason, and lower the cap of `WorktreeError.kt`; verify with the error text tests and `RepositoryArchitectureTest`
- [x] 3.4 Update the physical devices paragraphs of `docs/architecture/domain.md` and its Spanish page; verify with `mkdocs build --strict`

## 4. Command line

- [x] 4.1 Write the CLI test with the real adapters over the in-memory file system: `status --json` from the repository's folder, a subfolder, a path from outside, `--all` and `--watch`, with the SDK only in `local.properties`; see it fail
- [x] 4.2 Pass the repositories from `status`, `device` and `pool` inline, without adding a line to `TaxilaneCli.kt`; verify with 4.1
- [x] 4.3 Print the unknown connection in the status note and JSON, `device status`, `device list`, the pool lines, the holder notes and the acquisition failure; verify with `DeviceTextTest` and `DeviceCommandsTest` cases for each row of the design's table, and for the iOS device that stays disconnected
- [x] 4.4 Update `docs/guide/cli.md` and its Spanish page (the note, `connected: null`, `connectionProblem`, where the SDK is looked for); verify with `mkdocs build --strict`

## 5. Desktop app

- [x] 5.1 Add the "connection unknown" strings in English and Spanish and show them in the worktree detail's device row and in Machine's device row; verify with `PhysicalDeviceRowsUiTest` and `PhysicalDevicesViewUiTest`
- [x] 5.2 Pass no repository from the desktop app's reads and verify with `PhysicalDevicesWatchTest` or `MachineResourcesLoadsTest` that the read still happens once per refresh
- [x] 5.3 Update `docs/guide/desktop-app.md` and its Spanish page; verify with `mkdocs build --strict`

## 6. Integration

- [x] 6.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`, and verify they pass
- [x] 6.2 Order the lookup as folders, default location, last resort; pass the worktree itself; read `local.properties` lazily and skip unreadable ones; replace the `--wait` advice when only an unread platform blocks (code review findings); verify with `LocalAndroidSdkTest`, `UnreadPhysicalDevicesTest` and `AndroidSdkAnyFolderTest`
- [x] 6.3 Run `code-review high` on the change, fix what holds up and verify the tests still pass

## Workflow follow-up

- Archive the change in the same branch and check the roadmap in both languages.
- Open the pull request against `develop` with `Closes #561` and move the issue to "In review".
