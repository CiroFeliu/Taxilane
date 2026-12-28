# Tasks

## 1. Reproduce

- [ ] 1.1 Run `HerdrEnvironmentInLogTest` on the unchanged code and verify it fails because the URL-shaped value reaches the report
- [ ] 1.2 Extend it to the four kinds of failure (can't start, timeout, error exit, unexpected answer) and to `splitPane` and `createTab`, and verify it still fails for the right reason

## 2. Hide the values at the source

- [ ] 2.1 Add `HerdrEnvironmentValues` in its own file with unit tests (shown argv, values removed from a text, overlapping and empty values, no environment) and verify they pass
- [ ] 2.2 Build every `HerdrCommandFailed` of `CliHerdrClient` through it, add the cases to `CliHerdrClientTest` (command, detail and message without values for each failure) and verify they pass together with `HerdrEnvironmentInLogTest`
- [ ] 2.3 Add a command line test that a failed `open --herdr` prints no value on standard error, and verify it passes

## 3. Validate

- [ ] 3.1 Run `./gradlew test koverVerify` and `./gradlew detekt detektBaselineCheck` and verify they pass
- [ ] 3.2 Run the ratchet against `origin/develop` and verify it passes
- [ ] 3.3 Review the change (`code-review high` and the cross review for private data), fix what holds up and verify the tests still pass

## Workflow follow-up

- Archive the change in the same branch before the pull request, and check the roadmap.
- Open the pull request against `develop` with `Closes #559`.
