# Tasks

## 1. Reproduce

- [x] 1.1 Write `desktopApp` test `AgentLineEnvironmentInLogTest` against the current ports (real `CliOrcaClient`, `CliHerdrAppClient`, both launchers, log, redactor and report; eight made-up values, both shells, every failure) and verify it fails because values reach the report
- [x] 1.2 Write the command line tests (`open --orca` and `open --herdr-app` timing out) and verify they fail because the value is on standard error

## 2. The launch line

- [x] 2.1 Add `AgentLaunchLine`, `HIDDEN_VALUE` and `EnvironmentCommand.launchLine` with unit tests (both shells, quotes, empty value, no variables, `toString`) and verify they pass
- [x] 2.2 Move the value remover out of `HerdrEnvironmentValues` to `HiddenValues.kt`, with the forms for a launch line, unit tests, and verify `HerdrEnvironmentValuesTest` still passes

## 3. Hide the values at the source

- [x] 3.1 Change `OrcaClient.createTerminal` and `HerdrAppClient.newSpace`/`newTab` to take the launch line, and update `FakeOrcaClient`, `FakeHerdrAppClient` and their callers
- [x] 3.2 Build every error of `CliOrcaClient` and `CliHerdrAppClient` with the shown command and the cleaned explanation, add the cases to their tests (command, detail and message for each failure) and verify they pass
- [x] 3.3 Raise `OrcaAgentNotStarted` and `HerdrAppError.AgentNotStarted` with the shown line, add the cases to the launchers' tests and verify they pass
- [x] 3.4 Adapt the tests of section 1 to the new ports and verify they pass

## 4. Docs

- [x] 4.1 Update `docs/architecture/infrastructure.md` and `infrastructure.es.md` (`CliOrcaClient`, `CliHerdrAppClient`)

## 5. Validate

- [x] 5.1 Run `./gradlew test koverVerify` and `./gradlew detekt detektBaselineCheck` and verify they pass
- [x] 5.2 Run the ratchet against `origin/develop` and verify it passes
- [x] 5.3 Review the change (`code-review high` and the cross review for private data), fix what holds up and verify the tests still pass

## Workflow follow-up

- Archive the change in the same branch before the pull request; remove the roadmap bullet it completes and add the follow-up for `TerminalLaunchFailed`.
- Open the pull request against `develop` with `Closes #574`, once pull request #573 is merged and `develop` is merged into the branch.
