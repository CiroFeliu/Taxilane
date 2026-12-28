# Proposal

## Why

`taxilane status --all`, `taxilane status <path>` and `taxilane status` from a subfolder show a connected Android device as disconnected when the Android SDK is set only in a repository's `local.properties` (issue #561). The device listing looks for the SDK from the command's working directory, and the desktop app from the home folder, so `local.properties` is found only when that folder happens to be the one that holds it. When the SDK isn't found, the listing comes back empty without saying so, and every view turns "couldn't read" into "disconnected".

## What Changes

- The listing of physical Android devices looks for the SDK in the repositories the command is about (the one containing the folder or path asked about, the ones `--all` reads, the worktree acquiring a device) and in every registered project, instead of the working directory. The answer is the same from the repository's folder, from a subfolder, from outside and with `--watch`.
- The desktop app finds an SDK set only in a registered project's `local.properties`, which it never did: it looked from the home folder.
- When a platform's devices couldn't be read (no Android SDK found, or `adb devices` failed), its recorded devices are reported with an unknown connection and the reason, never as disconnected: in `taxilane status`, `taxilane device status`, `taxilane device list`, the resource pool lines, the reasons `taxilane device acquire` gives, and the desktop app's device rows. In JSON, `connected` is `null` for them and a new `connectionProblem` key says why (`sdk-not-found` or `adb-failed`, `null` otherwise).
- A machine without an Android SDK and without recorded Android devices keeps seeing nothing about Android, as today.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `physical-devices`: where the Android SDK is looked for when listing devices, and how a platform whose devices couldn't be read is reported (unknown connection instead of disconnected) by the listing, the worktree's status, the JSON results, the acquisition failure and the views.

## Impact

- `core`: the `PhysicalDevices` port receives the repositories to look in; `AndroidSdk` gains a lookup over several repositories; `PhysicalDeviceListing`, `DeviceSnapshot`, `PhysicalDevicesState`, `DeviceOverview`, `HeldDevice` and `DeviceBlock` carry the platforms that couldn't be read; `PhysicalDeviceLedger` and `ReadPhysicalDevicesUseCase` take the repositories; `hostEnginePorts` loses its `sdkRepository` parameter.
- `cli`: `Main.kt` no longer passes the working directory for the SDK; `status`, `device` and `pool` pass the repositories they read and print the unknown connection.
- `desktopApp`: the device rows of Machine and of the worktree's detail show the unknown connection; two new strings in English and Spanish.
- Docs: `docs/guide/cli.md`, `docs/guide/desktop-app.md`, `docs/architecture/domain.md` and the infrastructure page, in both languages.
- JSON: `connected` can be `null` in `taxilane status --json` and in `taxilane device status|acquire --json`, where it was always a boolean, and every device object gains `connectionProblem`.
