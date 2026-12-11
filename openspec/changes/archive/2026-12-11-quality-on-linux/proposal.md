# Proposal

## Why

The `Quality` workflow runs `./gradlew koverXmlReport sonar` on `macos-latest` for every push to `develop`, at the same time as the macOS job of `Tests`, which runs the same test suite.
That is two macOS runners per merge doing the same tests, and the macOS job of `Tests` waits about five minutes in the queue on every run (runs 48634990722 and 48662564061: Linux and Windows start at once, macOS five minutes later).
The analysis only needs the coverage reports, and the code that depends on the operating system takes it as a parameter, so the suite covers every system's path wherever it runs.

## What Changes

- The `Quality` workflow's analysis job runs on `ubuntu-latest` instead of `macos-latest`, with its Gradle command under a virtual display (`xvfb-run`) so the desktop app's end-to-end tests reach the same code as on macOS; triggers, guards and token handling stay the same.
- The coverage it sends to SonarQube Cloud is checked to be the same as on macOS, the system Kover's rules are checked on, with the comparison recorded in `design.md`. It relies on `fix/desktop-os-paths-coverage` (#406), which made the desktop app's macOS-only paths take the system as a parameter.
- `docs/process/quality-dashboard.md` and its Spanish translation say the analysis runs on Linux and why its coverage matches the coverage rules.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `quality-dashboard`: the coverage requirement states that the published coverage is the one the coverage rules measure, whatever system the analysis runs on.
- `quality-dashboard`: a new requirement that the analysis checks the coverage rules on its own reports after publishing them, failing the workflow without blocking any change.

## Impact

- `.github/workflows/quality.yml` (runner and the `xvfb-run` prefix).
- `docs/process/quality-dashboard.md` and `docs/process/quality-dashboard.es.md`.
- `Tests`, `test-suite.yml`, the build scripts and production code are unchanged.
