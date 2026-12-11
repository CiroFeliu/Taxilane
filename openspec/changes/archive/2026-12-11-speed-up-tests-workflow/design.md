# Design

## Context

`.github/workflows/test-suite.yml` is a reusable workflow (`workflow_call`) called by `tests.yml` and by `release.yml` (with `inputs.ref`, before packaging).
Its matrix job runs `./gradlew test` on Linux, macOS and Windows, and on macOS a second step runs `./gradlew koverVerify`; the steps that generate and upload the Kover reports run when that second step fails (`steps.coverage.outcome == 'failure'`).
`gradle.properties` enables the configuration cache, and `setup-gradle@v6` caches the Gradle User Home with `cache-read-only` everywhere but `develop`.
`setup-gradle` saves and restores the configuration cache only when it receives `cache-encryption-key`, and it exports that key as `GRADLE_ENCRYPTION_KEY` for the later steps, which is what Gradle reads to decrypt the entries.
The repository secret `GRADLE_ENCRYPTION_KEY` already exists.

## Goals / Non-Goals

**Goals:**

- Remove the repeated Gradle work on the macOS job without losing the coverage reports on a coverage failure.
- Skip the matrix only when no test can observe the change.
- Reuse the configuration cache across runs, and keep forks working without the secret.

**Non-Goals:**

- `cli/build.gradle.kts` (forks and caching of `:cli:e2eTest`) and `.github/workflows/quality.yml`, which other changes in progress own.
- The double detekt analysis (`detektAll` plus `detektBaselineCheck`) of the `Static analysis` job.

## Decisions

### One step per leg, its tasks in the matrix

Each matrix entry gets a `tasks` field (`test koverVerify` on macOS, `test` on Linux and Windows), and a single `Run tests` step runs `./gradlew $TASKS`.
In one invocation `koverVerify` runs after the test tasks it depends on, so the graph is calculated once and `desktopE2eTest` runs once.
Alternative discarded: an `if: runner.os` pair of steps with different commands, which duplicates the step and its log handling.

### The step marks a coverage failure itself

The step tees Gradle's output to a log in `RUNNER_TEMP`, and when that log contains Gradle's `Execution failed for task '…:koverVerify'` (a module's or a root one) it writes `coverage=failure` to the step's outputs, then exits with Gradle's status.
The report steps run on `failure() && steps.tests.outputs.coverage == 'failure'`.
Without `--continue`, Gradle stops at the first failing task, so a failing test means `koverVerify` never runs and no report is generated or uploaded, as today; generating the reports after a failing test would also rerun the failing test tasks, which are never up to date after a failure.
Alternatives discarded: uploading the reports on any failure of the macOS step (it reruns failing tests to build reports nobody needs, and makes a test failure take longer to report), and reading a Kover result file (its name and location are internal to the plugin and change between versions, while the failed-task line is Gradle's stable output).

### `paths-ignore` on the pull request trigger only

`tests.yml`'s `pull_request` trigger ignores `docs/**`, `mkdocs.yml`, `requirements-docs.txt`, `scripts/mkdocs/**`, `openspec/**`, `**/*.md` and `.github/release-notes/**`; the workflow is skipped only when every changed file matches.
No Gradle test reads those paths: the architecture tests (`SourceTree`, `RatchetTest`) scan only `*.kt`, `*.gradle.kts`, `ArchitectureExceptions.kt` and the detekt baselines; the only test that reads a file outside its module is `HerdrPluginManifestTest` (`integrations/herdr/herdr-plugin.toml`, not ignored); the Markdown and `docs/` paths that appear in other tests are in-memory or sandbox fixtures; and no Gradle script reads documentation.
`requirements-docs.txt` and `scripts/mkdocs/**` are added to the proposed list because they only feed the documentation build, which the `Docs` workflow checks.
Pushes to `develop` and `release/**`, `workflow_dispatch` and the `Release` call keep no filter, so every merged commit and every release is still tested.

### The encryption key is passed explicitly by each caller

`test-suite.yml` declares an optional `GRADLE_ENCRYPTION_KEY` secret under `workflow_call.secrets`, and both jobs pass it as `cache-encryption-key`.
`tests.yml` and `release.yml` pass that one secret explicitly instead of `secrets: inherit`, so the test suite only sees the secret it needs.
Nothing else sets `GRADLE_ENCRYPTION_KEY`: `setup-gradle` exports it for the Gradle steps.
On a fork, or any run without the secret, the input is empty, `setup-gradle` treats it as absent, skips the configuration cache and reports why in the job summary; the run is otherwise unchanged.

## Risks / Trade-offs

- [A future test reads a file under an ignored path] → a documentation-only pull request that breaks it is caught on the push to `develop`; the ignored paths are listed in the spec so a test that needs one of them shows up in review.
- [GitHub evaluates path filters against the first 300 changed files only] → a pull request whose first 300 changed files are all documentation skips the workflow even if a later file is code; the push to `develop` still runs everything, and such a pull request is rare enough not to justify a filter job inside the workflow.
- [A coverage failure still runs a second Gradle invocation to build the reports, rerunning `desktopE2eTest`] → it already did before this change and only happens on a failing run; folding the reports into the main invocation would build them on every passing run.
- [Gradle changes the failed-task line] → the reports simply aren't uploaded, the check still fails; the first coverage failure after a Gradle upgrade shows it.
- [The configuration cache is invalidated by inputs that differ between runs] → the build only loses the reuse, never correctness; the reuse is verified on `develop` after the merge, since pull requests restore the cache read-only.
- [A skipped `Tests` check on a documentation pull request] → no branch protection or ruleset requires it today; if one is added, it must account for skipped runs.

## Migration Plan

Merging the pull request is the whole rollout. The first push to `develop` writes the configuration cache entries; the next run restores them. Rolling back is reverting the workflow files.
