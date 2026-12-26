# Proposal

Issue: #466

## Why

Two pull requests can pass their checks separately and break `develop` together. On 2026-12-20, #440 and #441 were green, and merging both left `CliHelp.kt` with 401 lines, over its cap of 400: `develop` was red for about 45 minutes. `develop` has no protection, so nothing asks a pull request to be tested with what was merged before it.

The maintainer chose option 1 of the issue: branches up to date before merging, with the Tests checks required. A required check must always report, and today a documentation-only pull request skips the whole `Tests` workflow, so it would wait for its result forever.

## What Changes

- The `Tests` workflow starts on every pull request to `develop`, `epic/**` and `release/**`. A first job decides whether the pull request only changes documentation; if so, the test suite is skipped as it is today.
- A new last job, `Tests verdict`, always reports: it passes when the suite passed, or when it was skipped because only documentation changed, and fails in any other case. It is the single check `develop` requires.
- After the merge, and with the maintainer's confirmation, a repository ruleset on `develop` requires `Tests verdict` and an up-to-date branch. It is a GitHub setting, so it isn't part of the pull request.
- `docs/process/branching.md` and `docs/process/release.md`, with their Spanish translations, describe both.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `continuous-integration`: pull requests always get a `Tests verdict`, documentation-only ones included, and `develop` only accepts pull requests that are up to date and have it.

## Impact

- `.github/workflows/tests.yml` and two scripts with their tests in `.github/tests/`. `test-suite.yml`, which releases also use, doesn't change.
- Every merge into `develop` makes the other open pull requests update and run again before they can be merged.
- Open pull requests get the new check when they are updated with `develop`, which the rule asks for anyway.
- The pull request says `Part of #466`: `develop` is the default branch, so `Closes` would close the issue before the rule is on.
