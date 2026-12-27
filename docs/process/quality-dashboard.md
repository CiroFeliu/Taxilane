# Quality dashboard

Taxilane's code quality figures (coverage, duplication, complexity, issues) are published to [SonarQube Cloud](https://sonarcloud.io/project/overview?id=CiroFeliu_Taxilane) after every change to `develop`, so their evolution over time can be followed.

## What it is and what it isn't

- It is a **history**: the dashboard keeps one analysis per push to `develop` and shows how each figure moves from one to the next.
- It is **informative only**: its quality gate never fails the workflow, it is not a required check, and pull requests, merges and releases never wait for it. Don't add it to branch protection.
- The **barriers** that stop new debt are elsewhere: the architecture tests, Kover's coverage rules (`./gradlew koverVerify`) and detekt with baselines that only shrink. When the dashboard and a barrier disagree, the barrier is the one that counts.

## What it shows

- **Coverage per module** (`core`, `cli`, `desktopApp`), read from the same Kover XML reports the coverage rules measure, produced in the same run.
  The analysis runs on Linux while the coverage rules are checked on macOS: code that depends on the operating system takes it as a parameter, so the suite covers every system's path on either.
  Its Gradle command runs under a virtual display (`xvfb-run`), so the desktop app's end-to-end tests reach the same code as on macOS, and the reports are the same on both except for the few lines of the desktop app that only forward macOS's About, Settings and Quit handlers and its reopen listener or ask for its Dock, which Linux doesn't have, and a branch of the desktop app whose coverage depends on timing in the end-to-end tests.
  Code that Kover leaves out of its rules (the desktop app's composables, `cli`'s entry point) may still count as lines to cover on the dashboard, so a module's figure there can be lower than `koverVerify`'s.
- **Duplication, complexity and size**, measured by SonarQube Cloud on the production sources.
- **Issues** found by the project's Kotlin quality profile (see [Quality profile](#quality-profile)).
- **detekt's findings** in production and test code, including the ones accepted in a baseline, shown as external issues of the `detekt` engine.
  The baselines hold over a thousand of them, so they are most of the open issues: their number should only go down.
  They are managed in detekt, not on the dashboard: they go away when the code is fixed.

Test sources (`src/test`, `core`'s `src/testFixtures`, `cli`'s `src/e2eTest`) are analysed as test code, not as uncovered production code. Generated sources (`build/generated/**`, such as `core`'s `BuildInfo`) are left out.

The desktop app's translation tables (`desktopApp/src/main/kotlin/dev/taxilane/ui/i18n/`) and the CLI's help (`cli/src/main/kotlin/dev/taxilane/cli/CliHelp.kt`) are left out of the duplication measure only (`sonar.cpd.exclusions` in the root `build.gradle.kts`).
They are pure data, the same reason they are exempt from the file length cap: the duplicate detector ignores the text of literals, so the English and Spanish tables and the help's entries look like copies of each other.
They still count for size, issues and coverage.

Besides the modules' Kotlin, the analysis covers the Gradle build scripts and everything in `.github/`: workflows, issue templates, and the packaging and smoke test scripts (YAML, shell, PowerShell, Ruby and JSON).
Those files count for issues, such as an insecure workflow step, and for size.
`.github/` is left out of the coverage measure (`sonar.coverage.exclusions` in the root `build.gradle.kts`), because no Kover report can cover a script.

## New code period

SonarQube Cloud judges new code apart from the rest, and its quality gate only looks at new code.
The project's new code period is **Previous version**: it starts again when an analysis arrives with a different version.

- The version sent (`sonar.projectVersion`) is the one in `integrations/herdr/herdr-plugin.toml`, the only place on `develop` that declares the app's version.
- It is bumped on `develop` right before a release branch is cut (see [Release](release.md)), so the new code is what has been merged since then, for the next version.

## How the analysis runs

The `Quality` workflow (`.github/workflows/quality.yml`) runs on every push to `develop` (pull request merges included) and can be started by hand from the Actions tab (**Quality** → **Run workflow**, on `develop`).

- One Linux job checks out the full history (SonarQube Cloud needs it for blame and the new code period), then runs `xvfb-run -a ./gradlew detektAll koverXmlReport sonar koverVerify --continue -Ptaxilane.detektFullReports=true`: detekt, the tests, every module's Kover XML report, the upload to SonarQube Cloud, and the coverage rules.
  A module below its rules on Linux fails the run after the upload, so a macOS-only path that doesn't take the system as a parameter shows up as a red `Quality` run on `develop`; like any other failure of this workflow, it never blocks a change.
- `taxilane.detektFullReports` makes detekt ignore the baselines, accept every finding and write paths relative to each module, which is how SonarQube Cloud looks them up.
  Without it detekt's reports leave the baseline's findings out, so the build passes no detekt report to the analysis.
  The pull requests' detekt check never uses it.
- `sonar` runs after detekt but doesn't depend on it: if detekt crashes in a module, the analysis is published without that report and the run then fails.
- The scanner uploads the report and ends without waiting for the quality gate, so a failed gate can't fail the job.
- If another push arrives while an analysis is running, the running one is cancelled and only the latest commit is analysed.
- It never runs for pull requests, whatever their source, or for other branches, so no analysis secret is ever available to code from a pull request. A run started by hand on another branch skips the job.
- In a fork, the job is skipped. When the `SONAR_TOKEN` secret isn't set, the job logs that the token is missing and skips the analysis without failing.

## Configuration check on pull requests

A broken analysis property would otherwise only show up after merge, when the `Quality` run on `develop` fails.
The `Sonar configuration` workflow (`.github/workflows/sonar-config.yml`) catches it on the pull request instead.

- It runs on pull requests to `develop` or an `epic/**` branch that change a `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/`, `buildSrc/`, `integrations/herdr/herdr-plugin.toml`, `quality.yml` or the workflow itself.
- It runs the SonarQube Gradle plugin with `sonar.scanner.internal.dumpToFile`, which writes the configuration the scanner would receive and stops before contacting SonarQube Cloud, and then `sonarConfigCheck`, which fails listing every `sonar.sources` or `sonar.tests` path in it that doesn't exist, when the analysis has no `X.Y.Z` version, or when a module passes no detekt report.
- It needs no secret and never sees `SONAR_TOKEN`; the server and API URLs point at an unreachable local address, so it can't reach SonarQube Cloud whatever the plugin does.
- It is not a required check, since it only runs on the pull requests that touch those files.

To run it locally:

```bash
./gradlew sonar sonarConfigCheck -x test -x koverXmlReport -Ptaxilane.detektFullReports=true "-Dsonar.scanner.internal.dumpToFile=$PWD/build/sonar/scanner.properties" -Dsonar.host.url=http://127.0.0.1:9 -Dsonar.scanner.apiBaseUrl=http://127.0.0.1:9
```

## One-time setup

Only the maintainer can do these steps, in SonarQube Cloud and in the repository's settings:

1. **Organization**: sign in to SonarQube Cloud with GitHub and import the `CiroFeliu` GitHub account as an organization, on the free plan for open-source projects.
2. **Project**: analyse the `CiroFeliu/Taxilane` repository as a new project. Check that the project key and the organization key SonarQube Cloud shows match `sonar.projectKey` and `sonar.organization` in the root `build.gradle.kts`, and change the build if they don't.
3. **Main branch**: check in the project's **Branches** page that the main branch is `develop` (SonarQube Cloud takes GitHub's default branch when importing), and rename it there if it isn't. SonarQube Cloud keeps its full history only for the main branch, and `main` only receives releases.
4. **Analysis method**: in **Administration** → **Analysis Method**, turn **Automatic Analysis** off. The analysis runs from CI, which is the only way to include coverage.
5. **Quality profile**: keep the project on the default Kotlin profile, **Sonar way core**, and check that it still doesn't activate the rules listed [below](#quality-profile).
6. **Token**: create a personal access token in **My Account** → **Security**, used only for this purpose, and store it as the `SONAR_TOKEN` repository secret (**Settings** → **Secrets and variables** → **Actions**). The token grants what the maintainer's account can do, so regenerate it if it ever leaks. Never write it anywhere else.
7. Start the `Quality` workflow by hand on `develop`, or wait for the next push, and check that the analysis appears on the dashboard.

## Quality profile

The project uses SonarQube Cloud's default Kotlin profile, **Sonar way core**, with no custom profile.
It doesn't activate any of the rules that a barrier in the build already enforces, so the same finding isn't counted as debt twice.
Moving to **Sonar way extended** or **Sonar way comprehensive** would bring some of them back (`kotlin:S3776` in both, `kotlin:S107` in comprehensive): a profile that extends one of those must deactivate these rules:

| SonarQube Cloud rule | Already enforced by |
|---|---|
| `kotlin:S107` Functions should not have too many parameters | detekt's `LongParameterList` |
| `kotlin:S138` Functions should not have too many lines of code | detekt's `LongMethod` |
| `kotlin:S3776` Cognitive Complexity of functions should not be too high | detekt's `CyclomaticComplexMethod` |
| `kotlin:S104` Files should not have too many lines of code | detekt's `LargeClass` and the architecture tests' file length cap |

detekt's `TooManyFunctions`, `UnsafeCallOnNullableType` and `ThrowsCount` have no equivalent among SonarQube Cloud's Kotlin rules, so there is nothing to deactivate for them.
Complexity and duplication are measures, not rules: they stay on the dashboard whatever the profile.

## Follow-ups

- **CodeScene Community**: a free edition for open-source projects that reads the Git history through a GitHub App and shows hotspots (files that change often and are complex) and code health trends. It would complement SonarQube Cloud with a behavioural view, at the cost of a second dashboard; installing it is the maintainer's call.
