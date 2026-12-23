## 1. Tell a failed read apart in core

- [ ] 1.1 Write failing tests for a timeout reading a declared repository, looking for the enclosing one, and in the installation check; verify they fail before the fix.
- [ ] 1.2 Add `repositoryAt`, `MultirepoUnavailability.ReadFailed` and the single validated `listing()` with its time limit, and make the parse-only one private; verify with `MultirepoReadFailureTest` and `ResolveMultirepoUseCaseTest`.
- [ ] 1.3 Throw `LocalFileUnreadable` from `JsonMultirepoSource` when the declaration can't be opened; verify with `JsonMultirepoSourceTest`.
- [ ] 1.4 Add `MultirepoProblem.ReadFailed` and use it in `CheckMultireposUseCase` and `InstallationReportText`; verify with their tests.

## 2. Use it in the CLI and the app

- [ ] 2.1 Use `listing()` in `multirepo list`, print `read-failed`, and move the reasons' texts out of `TaxilaneCli.kt`; verify with `MultirepoCommandsTest`, including a timeout.
- [ ] 2.2 Use `listing()` in `AppContainer.knownMultirepos` and add the English and Spanish texts; verify with the desktop tests, including a declaration that breaks a rule.

## 3. Documentation

- [ ] 3.1 Update `docs/guide/cli.md` and `docs/architecture/domain.md` with their translations; verify with `mkdocs build --strict`.

## 4. Validate

- [ ] 4.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.

## Workflow follow-up

- `code-review high` on the uncommitted change, fix what holds up, re-run the tests.
- Archive the change, then commit and push.
- Update with `develop`, then open the pull request against `develop` with `Closes #480`, assigned to CiroFeliu, and move #480 to In review.
