# Spec Delta

## ADDED Requirements

### Requirement: Find the Android SDK from any folder
When listing physical Android devices, the system SHALL look for the Android SDK in `ANDROID_HOME`, `ANDROID_SDK_ROOT`, the `local.properties` of the repositories the command or view is about and of every registered project, and the default location, in that order. The result SHALL NOT depend on the working directory of the command.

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

#### Scenario: Acquiring from a worktree
- **WHEN** an agent in a worktree of `~/projects/main-repo`, which isn't registered and has the SDK only in its `local.properties`, runs `taxilane device acquire --android` with a lent device connected
- **THEN** the device is acquired

### Requirement: Devices that couldn't be read have an unknown connection
When a platform's devices couldn't be read, because no Android SDK was found or `adb devices` failed, the system SHALL report that platform's recorded devices with an unknown connection and the reason, and SHALL NOT report them as disconnected. In JSON their `connected` SHALL be `null`. A device with an unknown connection SHALL NOT be acquirable and SHALL stay held by its holder.

#### Scenario: Status of the holder
- **WHEN** `TASK-1` holds the A55 and no Android SDK is found
- **THEN** `taxilane status` prints `android-device(A55, connection unknown: Android SDK not found)` for it, and `taxilane status --json` gives its device `"connected": null`

#### Scenario: Device status
- **WHEN** `TASK-1` holds the A55, `adb devices` fails, and the agent runs `taxilane device status`
- **THEN** the output says the A55 is held with an unknown connection because adb failed, with its lease expiry, and with `--json` its `connected` is `null`

#### Scenario: Device list
- **WHEN** the A55 is recorded, no Android SDK is found and the user runs `taxilane device list`
- **THEN** the output says the Android devices couldn't be read because the Android SDK wasn't found, and doesn't say that no device is connected

#### Scenario: All recorded devices
- **WHEN** the A55 is recorded, no Android SDK is found and the user runs `taxilane device list --all`
- **THEN** the A55 is printed with an unknown connection and when it was last seen, not as disconnected

#### Scenario: Acquiring
- **WHEN** the A55 is the only recorded Android device, no Android SDK is found and an agent runs `taxilane device acquire --android`
- **THEN** the command fails saying the A55's connection couldn't be read because the Android SDK wasn't found, and doesn't ask the user to connect it

#### Scenario: Desktop app
- **WHEN** `TASK-1` holds the A55 and no Android SDK is found
- **THEN** the worktree's detail and Machine show the A55 with an unknown connection, not as disconnected

#### Scenario: The other platform is unaffected
- **WHEN** no Android SDK is found and a held iPhone is unplugged
- **THEN** the iPhone is reported as disconnected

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
