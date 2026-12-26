# Design

## Context

See proposal.md for the motivation. The root `build.gradle.kts` applies detekt 2.0.0-alpha.8 to the three modules, with one task per source set (`detektMain`, `detektTest`, `detektTestFixtures`, `detektE2eTest`) and one baseline each. `quality.yml` runs `./gradlew koverXmlReport sonar koverVerify --continue` on Linux.

Checked on 2026-12-26:

- **detekt's XML leaves the baseline out.** `./gradlew detekt` on `develop` writes eight XML reports with no finding, while the baselines hold 1,174 entries. Without a baseline the same tasks report 1,335 findings (a baseline entry can match several).
- **detekt's paths don't fit Sonar's.** detekt writes paths relative to the repository's root (`core/src/main/...`). SonarSource's importer looks a relative path up inside the module being analysed (`src/main/...`), and only logs a warning when it finds nothing, so every finding would be dropped silently. This was read in the `sonar-kotlin` sources and in the scanner engine of SonarQube 10.7; SonarQube Cloud's own engine isn't published.
- **With detekt's `basePath` set to the module's folder**, the 1,335 findings name files that exist inside their module.
- The importer accepts detekt 2's rule names (`detekt.<Rule>`). Its rule list lacks three of the rules in use (`UnusedImport`, `UnusedVariable`, `MayBeConstant`, 75 findings), which get default severity. All the others in use are code smells, none a bug.

## Goals / Non-Goals

**Goals:**

- The barrier (`detektAll`, `detektBaselineCheck`, the baselines) behaves exactly the same when nobody asks for full reports.

**Non-Goals:**

- Keeping filtered and full reports side by side in one build.

## Decisions

### A Gradle property asks for full reports

`-Ptaxilane.detektFullReports=true` changes the existing detekt tasks: no baseline, `ignoreFailures` on and `basePath` set to the module's folder. Only `quality.yml` runs detekt with it. The tasks keep their sources, classpath and configuration, so a finding on the dashboard is one the barrier also sees.

- Alternative: a second set of detekt tasks for the dashboard. Rejected: each one would copy the classpath, friend paths and compiler options the plugin gives the original, and drift from them unnoticed.
- Alternative: import the normal reports. Rejected: they are empty whenever the barrier is green, which is always on `develop`.
- Alternative: turn the baseline files into reports. Rejected: a baseline has no line numbers.

### The report paths are passed only with the property

Each module sets `sonar.kotlin.detekt.reportPaths` to the XML of its source sets that have sources, only when the property is on. An analysis without it imports nothing, instead of importing empty reports that read as "no findings".

### detekt runs before `sonar`, but `sonar` doesn't depend on it

`sonar` gets `mustRunAfter` on each module's detekt tasks, and the workflow names `detektAll` in its command. With the `--continue` it already has, a detekt crash leaves `sonar` running; the scanner warns about the missing report and the run ends red after publishing. With `dependsOn`, Gradle would skip the upload. The `Sonar configuration` job doesn't run detekt either, so it stays as quick as now.

### Test sources are included

About 280 of the findings are in test code. They are in the baselines like the rest, and the dashboard can filter them by file.

### Barrier

`sonarConfigCheck` fails when a module passes no detekt report, and `sonar-config.yml` passes the property. It can't check that SonarQube Cloud accepts the paths; that is seen in the first analysis (Workflow follow-up in tasks.md).

## Risks / Trade-offs

- [The dashboard's issue count jumps from about 95 to about 1,430] → expected, and stated in the documentation page; the maintainability rating is the figure to compare from then on.
- [Existing findings might count as new code in the first analysis and turn the quality gate red] → the gate blocks nothing; it is checked after merging.
- [SonarQube Cloud's engine resolves paths differently from the published one] → checked after merging in the scanner's log, which names every file it can't find.
- [External issues can't be marked as false positives or have their severity changed on the dashboard the way Sonar's own can] → they are managed in detekt, where the barrier is.
- [detekt adds time to the workflow] → about 40 seconds locally; the job allows 30 minutes.

## Migration Plan

Merging is enough: the next `Quality` run imports the reports. To go back, revert the change; the findings close in the next analysis.
