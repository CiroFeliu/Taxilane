# Proposal

## Why

SonarQube Cloud's quality gate has been red since the first analysis, so it can't tell a new problem from the known ones (#465).
Its new code period is `previous_version`, but every analysis is sent with the version `unspecified`, so the period still starts on 2026-12-06 although three versions were released since.
The scripts in `.github/` also count as 174 uncovered lines that no Kover report can cover.

## What Changes

- Every analysis carries the app's version, so the new code period starts again with each release.
- `.github/` is left out of the coverage measure, and is still analysed for issues, size and duplication.
- The configuration check on pull requests also fails when the analysis has no version.
- `docs/process/quality-dashboard.md` and its Spanish translation describe both, and what is analysed besides Kotlin.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `quality-dashboard`: adds the version of each analysis and the coverage exclusion of the repository's automation, and extends the configuration check to the version.

## Impact

- Root `build.gradle.kts`: two analysis properties and `sonarConfigCheck`.
- `.github/workflows/sonar-config.yml`: its path filter.
- `docs/process/quality-dashboard.md` and `docs/process/quality-dashboard.es.md`.
- No production code changes, and nothing changes in SonarQube Cloud's settings.
