# Tasks

## 1. Command

- [x] 1.1 Parse `multirepo list` into `MultirepoAction.List` in `MultirepoArguments.kt`, rejecting positional arguments and options other than `--json` with exit code 2, and add it to the "needs an action" message; verify with new cases in `ParseArgumentsTest`.
- [x] 1.2 Add `ResolveMultirepoUseCase.validatedListing()` in `core` (verified by `ResolveMultirepoUseCaseTest`) and `MultirepoListCommand.kt` in `cli` with the listing (from `ResolveMultirepoUseCase.listing()` and the project registry), its JSON (`multirepos`, `unavailable`) and its text output, and dispatch it from `TaxilaneCli.multirepo` before the working directory's multirepo is resolved; verify with tests in `MultirepoCommandsTest` covering an approved multirepo with a registered and an unregistered repository, an unapproved one, each unavailable reason, no multirepos, text output, and running outside any multirepo.
- [x] 1.3 Add `multirepo list [--json]` to `taxilane help` in `CliHelp.kt`; verify the help test still passes.

## 2. Documentation

- [x] 2.1 Document `multirepo list` in `docs/guide/cli.md` and `docs/guide/cli.es.md`: the usage line, a bullet with its behaviour and JSON, `list` among the subcommands that work outside a multirepo, and its row in the `--json` table; edit only those lines. Verify with `mkdocs build --strict` (in CI: the `git-revision-date` plugin isn't installed locally).

## 3. Verification

- [x] 3.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.
- [x] 3.2 Run `./gradlew :cli:run --args="multirepo list --json"` from outside any multirepo and check the output matches the spec.

## Workflow follow-up

- `code-review high` on the uncommitted change, fix what holds up.
- Archive the change (`/openspec-archive-change multirepo-list`), check the roadmap, commit and push.
- Bring the branch up to date with `develop`, open the pull request against `develop` assigned to CiroFeliu with `Closes #435`, and move the issue to In review.
