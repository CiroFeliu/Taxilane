# Proposal

## Why

The macOS job of the `Tests` workflow runs the tests, `koverVerify`, detekt with type resolution and the ratchet one after another under a 20-minute timeout.
On macOS the tests now take 10 to 15 minutes and detekt 4 to 8, so the job has been cancelled for timeout with no failure of its own (PR #393, and `develop`'s runs on 7, 8 and 10 December), and the runs that pass finish at about 19 minutes.
Linux and Windows run only the tests and finish in 5 to 7 minutes.

## What Changes

- Static analysis (`detektAll detektBaselineCheck`) and the ratchet against the base branch move out of the macOS job into a new `Static analysis` job of the reusable test suite, on `ubuntu-latest`, that runs in parallel with the test matrix.
- The macOS job keeps the tests, `koverVerify` and the coverage reports it uploads when coverage fails.
- Every caller of the reusable test suite (`Tests` and `Release`) gets the new job without changes, with the same checkout ref and the same ratchet base as before.
- `docs/process/release.md`, `docs/architecture/overview.md` and their Spanish translations name the new job.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `continuous-integration`: static analysis and the ratchet run in their own job on Linux instead of the macOS job.

## Impact

- `.github/workflows/test-suite.yml`.
- `docs/process/release.md`, `docs/process/release.es.md`, `docs/architecture/overview.md`, `docs/architecture/overview.es.md`.
- No Gradle or production code changes. `develop` has no branch protection or rulesets, so no required check name changes.
