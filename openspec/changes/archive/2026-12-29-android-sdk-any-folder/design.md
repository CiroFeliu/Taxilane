# Design

## Context

See `proposal.md` for the motivation.

- `PhysicalDevices.list()` takes no argument. `AdbPhysicalDevices` gets one folder from a lambda fixed where the ports are assembled: the working directory in `cli/Main.kt`, the home folder in the desktop app's `DesktopSystem`. `LocalAndroidSdk.locate(folder)` reads `local.properties` only at that folder and its nested Gradle builds.
- The devices are the machine's, not a repository's: any SDK's `adb` lists the same ones. Only *finding* an `adb` depends on a repository.
- When `locate` throws or `adb devices` fails, `AdbPhysicalDevices.list` returns an empty `PhysicalDeviceListing`. `DeviceSnapshot.connected` then has no entry for the device and every text prints "disconnected".
- The emulator use cases already look for the SDK from `config.baseRepositoryPath`. Only the physical devices use the fixed folder.
- `TaxilaneCli.kt`, `WorktreeError.kt` and `AppContainer.kt` are at their length caps, and `PhysicalDeviceUseCases.kt` is at its cap of discarded failures (1).

## Goals / Non-Goals

**Goals:**

- The same device listing from any working directory, for a registered or an unregistered repository, in the CLI and the desktop app.
- "Couldn't read" and "disconnected" are different states all the way to the output.
- A test that reads one project from its folder, a subfolder and outside, at the adapter and at the CLI.

**Non-Goals:**

- Changing where the emulator use cases look for the SDK.
- Reporting a failed `devicectl` read for iOS. The model carries the platform, so it can be added later, but `DevicectlPhysicalDevices` isn't touched.
- Telling the user how to install or configure an SDK.

## Decisions

### The port receives the repositories to look in

`PhysicalDevices.list(folders: List<String>, lastResort: List<String>)`. `AdbPhysicalDevices` loses its lambda and `hostEnginePorts` its `sdkRepository` parameter; `DevicectlPhysicalDevices` ignores the argument.

`PhysicalDeviceLedger.listing(folders)` passes the folders it is given and, as the last resort, the worktrees that hold a device and every registered project's repository, so a machine-wide read (the desktop app, `taxilane device list` from the home folder) finds an SDK any of them declares. The last resort comes after the default location: a repository without `local.properties` reads its emulators with the default SDK, and its physical devices must not be read with another project's `adb`, whose server could restart the other's on every read (found in code review). The ledger gets two functions from the engine: `knownRepositories` (the project catalog, empty when it can't be read, a failure swallowed in the engine, not in the use case file) and `repositoryOf(worktreePath)` (the main repository of a worktree, `null` outside one).

Who passes what:

- `ReadPhysicalDevicesUseCase.invoke(repositories)` and `ifAnyHeld(repositories)`: no default value. `taxilane status` passes the folder asked about and the repositories it reads (one, or all with `--all`, resolved to their main worktree, so a subfolder works); `taxilane device list|status` and `taxilane pool` pass the working directory or the worktree and the repository containing it; the desktop app passes none.
- `AcquirePhysicalDeviceUseCase`, `connectedAndroidSerial` and `variablesFor` pass the worktree they are called for and its repository. The worktree goes first because its own `local.properties` is what the old lookup from the working directory found when an agent ran the command there (found in code review).

Alternatives discarded:

- *Keep the port and give the adapter a lambda that returns the registered projects plus the working directory's repository.* It fixes `--all` and the subfolder, but `taxilane status <path>` for an unregistered repository from outside still fails, and the lambda would again be state fixed at assembly.
- *Walk up from the working directory looking for `local.properties`.* It fixes only the subfolder.
- *Look in the repositories of the worktrees that hold leases.* Covers status but not `device list` or `acquire`, and derives a repository from an admin directory by string handling.

### One lookup over several repositories in the `AndroidSdk` port

`AndroidSdk.locateAmong(folders: List<String>, lastResort: List<String>): SdkLocation`, with `locate(repository)` as a default method of the port that calls it, implemented in `LocalAndroidSdk` by the same candidate list `locate` had: the two environment variables, each folder's `local.properties` (root and nested Gradle builds) in the order given, the default location, and each last resort's `local.properties`. The candidates are a lazy sequence, so a file is read only when nothing before it has the SDK, and a folder whose `local.properties` can't be read is skipped: one malformed file in a registered project must not hide a valid `ANDROID_HOME` (found in code review). With one repository its behaviour and its error text don't change. With several folders the `local.properties` candidates are labelled with their full path in `AndroidSdkNotFound.checked`.

Trying `locate` once per repository from the adapter was discarded: with no repository at all it would never check the environment variables or the default location, and it would need a made-up folder (today's home folder) to do so.

`FakeAndroidSdk` implements it, and records the repositories asked.

### A listing says which platforms it couldn't read

`PhysicalDeviceListing.unread: Map<DevicePlatform, DeviceReadProblem>`, with `DeviceReadProblem` an enum of `SDK_NOT_FOUND` ("Android SDK not found") and `TOOL_FAILED` ("adb failed"). `AdbPhysicalDevices` fills it instead of returning an empty listing. `plus` merges the maps.

It travels as `DeviceSnapshot.unread` and `PhysicalDevicesState.unread`, and each `DeviceOverview` and `HeldDevice` gets `connectionProblem: DeviceReadProblem?`, set only when the device isn't in the listing and its platform is unread. Texts ask the device, not the state.

`DeviceBlock.Unread(device, problem)` is the reason an acquisition gives for such a device, instead of `Disconnected`. `DeviceSnapshot.isAcquirable` already excludes it (no connected entry), and the takeover rule already never takes a device that isn't connected.

`adb devices` failing is included, not only the missing SDK: it is the same line of code and the same false claim, and one more enum entry.

An enum and not the error's message: `AndroidSdkNotFound`'s message lists every place checked, too long for a status note, and the texts need a short reason in two languages in the desktop app.

A new `@Serializable` class isn't added, so `core`'s maximum of missed branches doesn't move.

### What the outputs say

| Output | Before | After |
|---|---|---|
| `status` note | `android-device(A55, disconnected)` | `android-device(A55, connection unknown: Android SDK not found)` |
| `status --json`, `device status|acquire --json` | `"connected": false` | `"connected": null, "connectionProblem": "sdk-not-found"` (or `"adb-failed"`) |
| `device list --all --json`, `pool --json` devices | `"connection": null` | the same, plus `"connectionProblem"` |
| `device status`, pool lines, holder notes | `disconnected` | `connection unknown: <reason>` |
| `device list --all` line | `disconnected, last seen …` | `connection unknown: <reason>, last seen …` |
| `device list` with recorded devices of an unread platform | `no physical device connected` | `Android devices couldn't be read: <reason>` after the connected ones, and no "no physical device connected" line |
| `device acquire` failure | `A55 isn't connected (last seen …); connect it. Wait for one with --wait` | `A55's connection couldn't be read: <reason>`, followed by `Set ANDROID_HOME, or sdk.dir in the repository's local.properties` or `Check that adb runs` instead of the `--wait` advice when nothing else blocks |
| Desktop, worktree detail | "Disconnected" chip | "Connection unknown: Android SDK not found" (or "adb failed") warning chip |
| Desktop, Machine | "Last seen …" chip | the same warning chip, and **Forget** stays offered |

`connectionProblem` is a new key of every device object in JSON, `null` when the connection is known, so the shape is the same in both cases. `device list --json` without `--all` stays an array of the connected devices: its shape can't carry a note, and `--all --json` gives `"connection": null` with the problem.

### Files at their caps

- `WorktreeError.kt` (456): the text of `PhysicalDeviceUnavailable` and `holdNote` move to a new `PhysicalDeviceTexts.kt` in the same package, and the cap goes down to the new length.
- `TaxilaneCli.kt` (2967): the three reads change in place; each passes `listOfNotNull(engine.resolveRepository(folder).getOrNull())` or the project's repository inline. No line is added.
- `AppContainer.kt` (932): `DesktopSystem` loses a line.
- `PhysicalDeviceUseCases.kt` keeps its single discarded failure.

### Tests

- `AndroidSdkOutsideRepositoryTest` (already written, failing) is rewritten for the new port: a real `LocalAndroidSdk` over `InMemoryFileManager` with the SDK only in `local.properties`, read through `AdbPhysicalDevices` for the repository, and through the ledger with the project registered and no repository given.
- A CLI test with the real adapters over the in-memory file system runs `status --json` from the repository's folder, from a subfolder, with a path from outside, with `--all`, and `--watch` for two refreshes: this is the barrier the issue asks for, and it covers that the working directory no longer decides.
- `hostEnginePorts` no longer has the parameter that caused the bug, so the compiler is the barrier against wiring a fixed folder again; `HostEnginePortsTest` loses that argument.
- `FakePhysicalDevices` records the repositories it was asked with. No contract battery exists for `PhysicalDevices` (its adapters are tested against fixtures of `adb` and `devicectl` output), and this change doesn't add one: the new argument is covered by the adapter test and the ledger tests.

## Risks / Trade-offs

- [`connected` can be `null` in JSON where it was a boolean] → A script that tests `== false` stops treating an unreadable device as unplugged, which is the point; one that expects a boolean type sees `null` only when the SDK or adb is broken. Documented in the CLI guide.
- [Two registered projects declare different SDKs] → They are only a last resort, after the default location; then the first found wins, in catalog order. Any of them lists the same devices; different `adb` versions restarting each other's server is an existing risk of having two SDKs, not a new one.
- [Reading `local.properties` of every registered project on each device read] → A few small file reads per project, only when devices are read at all (someone holds or waits for one, or a device command runs), and the environment variables and the first match still win. `nestedGradleBuildFolders` lists one folder per repository, as the desktop app already did for the whole home folder.
- [The project catalog can't be read] → The device read goes on with the repositories it was given; the catalog's own commands keep reporting the failure.
- [Change wider than the two lines of the issue] → The port change is the design decision the issue leaves open; the unknown state is its second expected behaviour. iOS and the emulators are left out.
