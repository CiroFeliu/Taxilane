# Spec Delta

## ADDED Requirements

### Requirement: Find the Android SDK from any folder
When listing physical Android devices, the system SHALL look for the Android SDK in `ANDROID_HOME`, `ANDROID_SDK_ROOT`, the `local.properties` of the folder, worktree and repositories the command or view is about, the default location and, as a last resort, the `local.properties` of the worktrees that hold a device and of every registered project, in that order. A connected device SHALL be reported as connected whatever the working directory of the command.

#### Scenario: From the repository's folder, a subfolder and outside
- **WHEN** the SDK is set only in `sdk.dir` of `~/projects/main-repo/local.properties`, a worktree of that repository holds a connected device, and the user runs `taxilane status --json` in `~/projects/main-repo`, in `~/projects/main-repo/app`, and `taxilane status --json ~/projects/main-repo` from the home folder
- **THEN** the three outputs report the device with `"connected": true`

#### Scenario: Every registered project
- **WHEN** `~/projects/main-repo` is registered with the SDK only in its `local.properties`, and the user runs `taxilane status --all --json` or `taxilane device list` from the home folder
- **THEN** the connected device is reported as connected

#### Scenario: Watching
- **WHEN** the user runs `taxilane status --watch ~/projects/main-repo` from the home folder with the SDK only in that repository's `local.properties`
- **THEN** every refresh reports the connected device as connected

#### Scenario: Desktop app
- **WHEN** the SDK is set only in the `local.properties` of a registered project and a device is connected
- **THEN** the desktop app lists the device as connected

#### Scenario: SDK declared only in the worktree
- **WHEN** the SDK is set only in the `local.properties` of the worktree that holds a connected device, and the user runs `taxilane status --json` in the main repository's folder
- **THEN** the device is reported with `"connected": true`

#### Scenario: Another project's SDK doesn't replace the default one
- **WHEN** an SDK exists in the default location and a registered project declares another one in its `local.properties`
- **THEN** devices are listed with the SDK of the default location, the one the emulators of a repository without `local.properties` use

#### Scenario: Unreadable local.properties
- **WHEN** a registered project's `local.properties` can't be parsed and `ANDROID_HOME` points to an SDK
- **THEN** devices are listed with that SDK

#### Scenario: Acquiring from a worktree
- **WHEN** an agent in a worktree of `~/projects/main-repo`, which isn't registered and has the SDK only in its `local.properties`, runs `taxilane device acquire --android` with a lent device connected
- **THEN** the device is acquired

### Requirement: Devices that couldn't be read have an unknown connection
When a platform's devices couldn't be read, because no Android SDK was found or `adb devices` failed, the system SHALL report that platform's recorded devices with an unknown connection and the reason, and SHALL NOT report them as disconnected. A device with an unknown connection SHALL NOT be acquirable and SHALL stay held by its holder.

#### Scenario: Status of the holder
- **WHEN** `TASK-1` holds the A55 and no Android SDK is found
- **THEN** `taxilane status` prints `android-device(A55, connection unknown: Android SDK not found)` for it, and `taxilane status --json` gives its device `"connected": null` and `"connectionProblem": "sdk-not-found"`

#### Scenario: Device status
- **WHEN** `TASK-1` holds the A55, `adb devices` fails, and the agent runs `taxilane device status`
- **THEN** the output says the A55 is held with an unknown connection because adb failed, with its lease expiry, and with `--json` its `connected` is `null` and its `connectionProblem` is `adb-failed`

#### Scenario: Device list
- **WHEN** the A55 is recorded, no Android SDK is found and the user runs `taxilane device list`
- **THEN** the output says the Android devices couldn't be read because the Android SDK wasn't found, and doesn't say that no device is connected

#### Scenario: All recorded devices
- **WHEN** the A55 is recorded, no Android SDK is found and the user runs `taxilane device list --all`
- **THEN** the A55 is printed with an unknown connection and when it was last seen, not as disconnected

#### Scenario: Acquiring
- **WHEN** the A55 is the only recorded Android device, no Android SDK is found and an agent runs `taxilane device acquire --android`
- **THEN** the command fails saying the A55's connection couldn't be read because the Android SDK wasn't found and to set `ANDROID_HOME` or `sdk.dir`, and asks neither to connect it nor to wait with `--wait`

#### Scenario: Desktop app
- **WHEN** `TASK-1` holds the A55 and no Android SDK is found
- **THEN** the worktree's detail and Machine show the A55 with an unknown connection, not as disconnected

#### Scenario: The other platform is unaffected
- **WHEN** no Android SDK is found and a held iPhone is unplugged
- **THEN** the iPhone is reported as disconnected

### Requirement: Machine-readable connection problem
In JSON, a device whose platform couldn't be read SHALL have `connected` as `null`, where the output has that key, and `connectionProblem` as `sdk-not-found` or `adb-failed`. For every other device `connectionProblem` SHALL be `null`.

#### Scenario: Unread platform
- **WHEN** `TASK-1` holds the A55, no Android SDK is found and the agent runs `taxilane device status --json`
- **THEN** `android.connected` is `null` and `android.connectionProblem` is `sdk-not-found`

#### Scenario: Readable platform
- **WHEN** `TASK-1` holds the connected Pixel 8 and the agent runs `taxilane device status --json`
- **THEN** `android.connected` is `true` and `android.connectionProblem` is `null`

## MODIFIED Requirements

### Requirement: Discover connected physical Android devices
The system SHALL list the physical Android devices from `adb devices -l`, over USB and wireless debugging, reading each one's `ro.serialno`, manufacturer, model, marketing name and Android version once per connection. Emulators SHALL NOT be listed. A device listed as `unauthorized` or `offline` SHALL be reported with that state and SHALL NOT be acquirable.

#### Scenario: USB device
- **WHEN** `adb devices -l` lists `R5CT10ABCDE device model:SM_A556B`
- **THEN** a physical Android device with identity `R5CT10ABCDE`, manufacturer, model `SM-A556B`, marketing name and Android version is listed as connected by USB

#### Scenario: Wireless debugging
- **WHEN** `adb devices -l` lists `adb-R5CT10ABCDE-xYz._adb-tls-connect._tcp device` whose `ro.serialno` is `R5CT10ABCDE`
- **THEN** it is listed as the same device `R5CT10ABCDE`, connected over the network, with that transport serial

#### Scenario: Emulator ignored
- **WHEN** `adb devices -l` lists `emulator-5556`
- **THEN** it isn't listed as a physical device

#### Scenario: Unauthorized
- **WHEN** a device is listed as `unauthorized`
- **THEN** it is reported as waiting for the user to allow debugging on the device, and it can't be acquired

#### Scenario: No Android SDK
- **WHEN** the machine has no Android SDK and no Android device is recorded
- **THEN** no Android physical device is listed, no error is reported for it, and no output mentions Android devices
