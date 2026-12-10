# Proposal

## Why

The macOS job of the `Tests` workflow is the slowest leg of every run, and part of its time is repeated work: `./gradlew test` and `./gradlew koverVerify` are two Gradle invocations, so the task graph is calculated twice and `:desktopApp:desktopE2eTest`, which is never up to date, runs twice (about 25 s, of which about 20 s are the second `desktopE2eTest`, in run 48634990722).
Every Gradle invocation in CI also starts with "Calculating task graph as no cached configuration is available", because `setup-gradle` doesn't save the configuration cache without an encryption key.
And a pull request that only changes documentation or OpenSpec artifacts still runs the whole matrix on three operating systems, although no test reads those files.

## What Changes

- The macOS job runs the tests and the coverage verification in a single Gradle invocation (`./gradlew test koverVerify`); Linux and Windows keep `./gradlew test`.
- The Kover reports are still uploaded only when the coverage verification fails, not when a test fails.
- Pull requests whose changed files are all documentation (`docs/**`, `mkdocs.yml`, `requirements-docs.txt`, `scripts/mkdocs/**`, `openspec/**`, `.github/release-notes/**` and Markdown files anywhere) don't run the `Tests` workflow. Pushes to `develop` and `release/**`, manual runs and releases still run everything.
- Both jobs of the reusable test suite pass the repository secret `GRADLE_ENCRYPTION_KEY` to `setup-gradle` as `cache-encryption-key`, so the configuration cache is saved on `develop` and restored by later runs. Without the secret (forks) the runs behave as today.
- `docs/process/release.md` and its Spanish translation describe the new behaviour.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `continuous-integration`: documentation-only pull requests no longer run the test suite, and the coverage reports are uploaded only on a coverage failure.

## Impact

- `.github/workflows/test-suite.yml`, `.github/workflows/tests.yml`, `.github/workflows/release.yml`.
- `docs/process/release.md`, `docs/process/release.es.md`.
- No Gradle or production code changes. `develop` has no branch protection or rulesets, so a skipped check doesn't block any pull request.
