# Tasks

## 1. Workflows

- [x] 1.1 In `.github/workflows/test-suite.yml`, add a `tasks` field to each matrix entry, merge `Run tests` and `Verify coverage` into one step that runs `./gradlew $TASKS` and marks a `koverVerify` failure in its outputs, and gate the report steps on that output; verify with `actionlint` and by running the step's script locally against a forced coverage failure and a passing run
- [x] 1.2 Add `paths-ignore` to the `pull_request` trigger of `.github/workflows/tests.yml`, after confirming again that no test reads an ignored path; verify with `actionlint`
- [x] 1.3 Declare the optional `GRADLE_ENCRYPTION_KEY` secret in `test-suite.yml`, pass it as `cache-encryption-key` in both jobs, and pass it from `tests.yml` and `release.yml`; verify with `actionlint`

## 2. Docs

- [x] 2.1 Describe the single macOS invocation, the documentation-only skip and the configuration cache in `docs/process/release.md` and `docs/process/release.es.md`, and verify `mkdocs build --strict` passes

## Workflow follow-up

- Run `code-review high` on the uncommitted change and fix what holds up.
- Bring the branch up to date with `develop` (other changes may sync the same spec), archive the change, commit, push and open the pull request with base `develop` and assignee `CiroFeliu`.
- On the pull request's run, record the macOS job's duration against `develop`'s, check the job summary says the configuration cache was enabled, and say in the pull request whether "Reusing configuration cache" was seen or is left to verify after the merge.
