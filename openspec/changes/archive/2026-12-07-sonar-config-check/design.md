# Design

## Context

The `Quality` workflow only runs on pushes to `develop`, because it needs `SONAR_TOKEN` and pull requests must never see that secret (`docs/process/quality-dashboard.md`).
The SonarQube Gradle plugin (`org.sonarqube` 7.6) computes each module's `sonar.sources` and `sonar.tests` from its source sets plus the values the root build sets; the scanner engine only validates those paths after it has been downloaded from the server, which needs the token.
The #376 bug came from the plugin's own default (`src/test/java`), which the build kept when it set `sonar.tests` by hand, so a check that only looked at the values our build writes would not have seen it.

## Goals / Non-Goals

**Goals:**

- A pull request check that would have failed on the commit before #376, with no secret and no call to SonarQube Cloud.
- Fewer false positives in the dashboard's duplication figure.

**Non-Goals:**

- Running a real analysis on pull requests, or making the check a required status (a path-filtered workflow can't be required without blocking pull requests that skip it).
- Validating every scanner property (exclusion patterns, report paths); only the paths the scanner rejects outright.
- Changing the quality gate or the quality profile.

## Decisions

### Use the scanner's own configuration dump, not a separate path check

`./gradlew sonar -Dsonar.scanner.internal.dumpToFile=<file>` makes the plugin compute the full configuration and write it as a properties file, then stop before bootstrapping the engine.
Tried locally on this branch: it succeeded with no `SONAR_TOKEN`, with `--offline`, and with `sonar.host.url` and `sonar.scanner.apiBaseUrl` pointing at an unreachable `127.0.0.1:9`, in about 3 seconds once the build is configured.
Run on the build from before #376 (`86ba5877^`), the dump lists `cli/src/test/java` and `core/src/test/java` under `:cli.sonar.tests` and `:core.sonar.tests`, the exact folders the failed run rejected; on the current build they are gone.
The documented `sonar.scanner.dumpToFile` (without `internal`) wrote nothing with this plugin version, so the internal name is the one used.

Alternative discarded: a build-side check that every folder our build passes in `sonar.sources`/`sonar.tests` exists. It reads only what the build writes, before the plugin merges in its defaults, so it would have passed on the #376 bug; reproducing the plugin's defaults in the check would duplicate its logic.

### A root verification task reads the dump

A `sonarConfigCheck` task in the root `build.gradle.kts` reads the dump file named by the same system property, takes the root project and every module listed in `sonar.modules`, and fails listing each `sonar.sources` or `sonar.tests` path that doesn't exist, resolving relative paths against that module's `sonar.projectBaseDir` as the scanner does.
It also fails when the root or a listed module has no `sonar.sources` key, so a plugin that changes how it prefixes module keys can't make the check pass while checking nothing.
The `sonar` task deletes the dump before it runs, so the check never reads a file left by an earlier run.
It also fails when the property isn't given or the dump file wasn't written, so a plugin upgrade that renames or drops the internal property makes the check fail loudly instead of passing on an empty configuration.
The workflow runs `./gradlew sonar sonarConfigCheck -x test -x koverXmlReport -Dsonar.scanner.internal.dumpToFile=… -Dsonar.host.url=http://127.0.0.1:9 -Dsonar.scanner.apiBaseUrl=http://127.0.0.1:9`, so neither tests nor coverage run and, whatever the plugin does, the scanner can't reach SonarQube Cloud. `sonarConfigCheck` must run after `sonar` (`mustRunAfter`).

Alternative discarded: a shell loop in the workflow. It keeps the logic out of the build, where it can't be run locally with the same command.

### A separate pull request workflow with no secrets

A new `Sonar configuration` workflow (`.github/workflows/sonar-config.yml`) runs on `pull_request` to `develop` and `epic/**` when one of these changes: `build.gradle.kts`, `*/build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/**`, `buildSrc/**`, `.github/workflows/quality.yml`, or the workflow itself.
It never references `secrets`, uses `permissions: contents: read` and `persist-credentials: false`, and runs on `ubuntu-latest`: the source set layout doesn't depend on the operating system, and it is the cheapest runner.

Alternative discarded: adding a `pull_request` trigger to `quality.yml`. Its job references `secrets.SONAR_TOKEN`, so the secret would be one condition away from pull request code.

### Duplication exclusions

`sonar.cpd.exclusions` in the root `sonar { }` block: `**/dev/taxilane/ui/i18n/**` and `**/dev/taxilane/cli/CliHelp.kt`.
The patterns start with `**/` because root properties are inherited by each module and matched against paths relative to the module as well as the project, so they match either way.
The reason is the one `FILE_LENGTH_EXEMPT_FOLDERS` gives for the same folder: pure data that grows with every feature, where the English and Spanish tables share their structure by design. `cpd.exclusions` only removes them from the duplication measure; they stay analysed for size, issues and coverage.
The check above doesn't validate exclusion patterns; the effect is confirmed on the dashboard after merge (duplicated lines should drop by about 3,850).

## Risks / Trade-offs

- [The internal dump property may change in a plugin upgrade] → The task fails when no dump is written, and `gradle/libs.versions.toml` is in the path filter, so the upgrade's own pull request shows it.
- [A broken path introduced by a change outside the filtered files (e.g. deleting a test folder a build script names)] → The build already keeps only existing extra test folders since #376; such a change would still fail on `develop`, as today. Widening the filter to every pull request would cost a Gradle configuration run on all of them for a rare case.
- [The check is not a required status] → It still shows as failed on the pull request, which is enough for a maintainer-reviewed repository.
