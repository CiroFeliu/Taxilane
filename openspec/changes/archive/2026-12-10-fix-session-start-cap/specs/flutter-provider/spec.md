## MODIFIED Requirements

### Requirement: Tell the agent how to run Flutter on the worktree's devices
For a repository that declares the provider, the session context SHALL say to run `flutter pub get` after `pubspec.yaml` or `pubspec.lock` change, never to use `flutter emulators --launch`, and, with a device provider, to pass the device with `-d` to `flutter`, naming `fvm flutter` with `.fvmrc`. `taxilane guide resources` SHALL say to start the device with Taxilane and pass it with `-d` to `flutter run`, `flutter test` and `flutter drive`, naming only the declared device providers.

#### Scenario: Android and iOS
- **WHEN** the user runs `taxilane guide resources` in a worktree of a repository that declares the `flutter`, `emulator` and `ios-simulator` providers
- **THEN** the output says to run `taxilane emulator start` and then `flutter run -d "$ANDROID_SERIAL"`, and `taxilane simulator start` and then `flutter run -d "$IOS_SIMULATOR_UDID"`

#### Scenario: Only Android
- **WHEN** the repository declares `flutter` and `emulator` but not `ios-simulator`
- **THEN** the guide's rule names `ANDROID_SERIAL` and the session context doesn't mention the iOS simulator

#### Scenario: Session start
- **WHEN** a session starts in a worktree of a repository that declares the `flutter` and `emulator` providers
- **THEN** the dependencies line says to run `flutter pub get` after `pubspec.yaml` or `pubspec.lock` change, and the devices line says to pass `-d "$ANDROID_SERIAL"` to `flutter` and never to use `flutter emulators --launch`

#### Scenario: FVM
- **WHEN** the repository has `.fvmrc`
- **THEN** the context and the guide say `fvm flutter`, and the guide says to use it for every Flutter command

#### Scenario: Guide
- **WHEN** the user runs `taxilane guide resources` in a worktree of a repository that declares the provider
- **THEN** the output includes the full Flutter rule
