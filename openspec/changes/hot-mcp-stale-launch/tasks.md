# Tasks

## 1. Regression tests

- [ ] 1.1 In `PrepareHotMcpLaunchUseCaseTest`, add the tests for an argument file older than the launch, a launch by another reader, a bare launch, and build logic files changed, added and deleted; see them fail
- [ ] 1.2 In `GradleHotMcpLaunchReaderTest`, add the tests for the reader's fingerprint (version and script) and for the build logic folders in the init script; see them fail

## 2. Implementation

- [ ] 2.1 Add the build logic folders to `HotMcpLaunch` and the init script, and the fingerprint to the `HotMcpLaunchReader` port and its Gradle adapter
- [ ] 2.2 Keep the launch with its fingerprint and derive the argument file on every run in `PrepareHotMcpLaunchUseCase`, with the watched files in a file of their own

## 3. Documentation

- [ ] 3.1 Update `docs/guide/cli.md`, `docs/guide/headless-app.md` and `docs/architecture/cli.md` with their Spanish translations; `mkdocs build --strict` passes

## 4. Verification

- [ ] 4.1 Run the command against a real Gradle build with `buildSrc` and an included build: first run, second run without Gradle, a changed convention plugin, a bare launch and an old argument file
- [ ] 4.2 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass
