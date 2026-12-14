# Design

## Context

`.github/workflows/test-suite.yml` is a reusable workflow called by `tests.yml` (pull requests to `develop` and `epic/**`, pushes to `develop` and `release/**`, manual runs) and by `release.yml` (with `inputs.ref`, before packaging).
Its matrix job runs on Linux, macOS and Windows with `timeout-minutes: 20`; only the macOS leg runs `koverVerify`, detekt and the ratchet.
Pull requests restore the Gradle cache read-only, so detekt's type resolution runs from scratch on every pull request.

## Goals / Non-Goals

**Goals:**

- The macOS job finishes well inside its timeout again.
- Every trigger keeps running the same checks, and a release still waits for all of them.

**Non-Goals:**

- Making the tests themselves faster or raising the timeout.
- Moving `koverVerify`: the coverage rules are measured on macOS.

## Decisions

### A separate job on Linux

detekt runs on JVM source sets with the shared `config/detekt/detekt.yml`; the only OS checks in the build (`desktopApp/build.gradle.kts`) gate the macOS notifier and the icon export, not the analysis.
`RatchetTest` compares files read from Git and from the working tree, with nothing OS-specific.
Linux runners start faster and run Gradle faster than macOS ones, and run in parallel with the matrix, so the slowest leg stays the macOS tests.
Alternative discarded: raising `timeout-minutes`, which hides the growth instead of removing the serial work.

### The ratchet goes with static analysis

It checks the detekt baselines and the file length caps, the same concern as `detektBaselineCheck`, and it needs `git fetch` of the base, which the test matrix doesn't.
It keeps the same `BASE_REF` expression, so it runs on open pull requests and is skipped with a log line elsewhere, including the `Release` call.

### Same checkout and cache as the matrix

The new job checks out `inputs.ref` and uses `setup-gradle` with the same `cache-read-only` rule, so `Release` analyses the release commit and only `develop` writes the cache.

## Risks / Trade-offs

- A finding that only appears with macOS's classpath would no longer be caught → none is expected (the analysis uses the JVM targets only), and the first run of this pull request on Linux checks the committed baselines hold.
- The check list of a pull request gains `Tests / Static analysis` → no branch protection names checks today.
