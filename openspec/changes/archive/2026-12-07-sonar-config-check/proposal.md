# Proposal

## Why

The first `Quality` run on `develop` failed in `sonar` after about 19 minutes of tests because `cli`'s `sonar.tests` named a folder that doesn't exist (fixed in #376).
Nothing in the pull request checks reads SonarQube Cloud's configuration, so the next broken property will again only show up after merge, on `develop`.
Separately, 99% of the 3,893 lines the dashboard reports as duplicated are false positives: the duplicate detector normalises literals, so the English and Spanish translation tables and the CLI's help text look like copies of each other.

## What Changes

- A new check on pull requests that touch the build or the `Quality` workflow: it produces the exact configuration the scanner would receive, without the analysis token and without contacting SonarQube Cloud, and fails when any folder or file listed as sources or tests doesn't exist.
- The desktop app's translation tables (`desktopApp/src/main/kotlin/dev/taxilane/ui/i18n/`) and the CLI's help (`cli/src/main/kotlin/dev/taxilane/cli/CliHelp.kt`) are left out of the duplication measure, for the same reason they are exempt from the file length cap: they are pure data.
- `docs/process/quality-dashboard.md` and its Spanish translation describe both.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `quality-dashboard`: adds a requirement that pull requests changing the build check the analysis configuration without its secret, and one that pure-data files stay out of the duplication measure.

## Impact

- Root `build.gradle.kts`: `sonar.cpd.exclusions` and a verification task that reads the scanner's configuration dump.
- A new pull request workflow under `.github/workflows/`, path-filtered, with no secrets.
- `docs/process/quality-dashboard.md` and `docs/process/quality-dashboard.es.md`.
- No production code changes; the `Quality` workflow on `develop` keeps running as today.
