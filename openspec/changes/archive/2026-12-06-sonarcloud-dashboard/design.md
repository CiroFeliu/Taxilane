# Design

## Context

CI today has one test workflow (`tests.yml` calling `test-suite.yml`): the three systems run `./gradlew test`, and the macOS job also runs `koverVerify`, producing Kover's XML reports only when a rule fails.
The build is Gradle 9.9.3 with the configuration cache and the build cache on (`gradle.properties`), Kotlin 2.4.21, three Kotlin JVM modules (`core`, `cli`, `desktopApp`) with Kover 0.9.11.
`core` adds a generated source folder (`build/generated/buildInfo`) to `main`; `cli` adds an `e2eTest` source set, and its `test` task depends on `e2eTest`; `core` has `testFixtures`.
Kover excludes `testFixtures` and `e2eTest` everywhere, and the desktop app's composables by annotation.

Facts checked on 2026-12-06 against SonarSource's documentation:

- The `org.sonarqube` Gradle plugin is at `7.6.0.18749` (2026-11-13). It supports Gradle's configuration cache since `7.2.0` (fix in `7.2.1`); with the default JRE auto-provisioning it needs Gradle 5+ and Java 11+.
- It adds a dependency from `sonar` on `test` when the Java plugin is applied; every other report must be produced before `sonar` runs.
- SonarQube Cloud lists Kotlin 2.4.21 as fully supported.
- External reports: `sonar.kotlin.detekt.reportPaths`, `sonar.kotlin.ktlint.reportPaths`, and only in CI-based analysis, not Automatic Analysis.
- Public, OSI-licensed repositories get SonarQube Cloud for free with the features of the paid plan; on that plan the GitHub Actions guide uses a personal access token stored as `SONAR_TOKEN`.
- Automatic Analysis is turned off per project in Administration > Analysis Method.

## Goals / Non-Goals

**Goals:**

- A history of `develop`'s figures with no effect on any existing check, pull request or release.
- The same coverage figures Kover measures, so the two never tell different stories about the same commit.
- Nothing in the repository that is secret or machine-specific.

**Non-Goals:**

- Pull request decoration, branch analysis or a required check: barriers stay in the tests workflow.
- Importing detekt's reports (follow-up, see below).
- Changing Kover's rules or any module's build beyond the `sonar` properties.
- Badges in the README or the docs: a link from the documentation page is enough until the figures are worth showing.

## Decisions

### A separate `Quality` workflow on pushes to `develop`

`.github/workflows/quality.yml` runs on `push` to `develop` and on `workflow_dispatch`, with `permissions: contents: read` and `concurrency` cancelling a superseded run on the same ref.
Alternative: a step in `test-suite.yml`'s macOS job. Rejected: that workflow is shared by pull requests and releases, so the step would need conditions to skip it there, and a failing analysis would turn the test check red, which the spec forbids. The cost of a separate workflow is running the tests twice per merge, on CI minutes that are free for a public repository.
Alternative: `workflow_run` after `Tests`. Rejected: it can't reuse the test run's build outputs either (different job), and it complicates the trigger for no gain.
Cancelling superseded runs loses intermediate data points when merges land minutes apart; the history keeps one point per burst, which is enough for a trend.

### One macOS job

The job runs on `macos-latest`, the system the Kover rules are measured on, so the dashboard's coverage matches `koverVerify`'s exactly; tests that only run on one system don't move the figure.
Steps, copied from `test-suite.yml`: `actions/checkout@v7` with `fetch-depth: 0` (SonarQube Cloud needs the history for blame and the new code period) and `persist-credentials: false`; `actions/setup-java@v6` with Corretto 21; `gradle/actions/setup-gradle@v6` (cache writable, since the workflow only runs on `develop`).
Then one Gradle call: `./gradlew koverXmlReport sonar`. `koverXmlReport` runs the tests and writes `<module>/build/reports/kover/report.xml`; `sonar` depends on `test`, which is already up to date.
The plugin only orders `sonar` after `Test` and JaCoCo report tasks, and Kover's report task is neither, so the root build makes `sonar` depend on the `koverXmlReport` task of every module that applies Kover: with Gradle running tasks in parallel, the order on the command line alone wouldn't stop the scanner from reading a report before it is written.
The token goes to that step only, as the `SONAR_TOKEN` environment variable.

### Skipping in forks and without a token

The job runs only when `github.repository == 'CiroFeliu/Taxilane'` and `github.ref == 'refs/heads/develop'`; in a fork, or when started by hand on another branch, it is skipped, which GitHub reports as a skipped job, not a failure. The branch condition keeps a manual run on a feature branch from publishing a branch analysis.
A first step checks whether the secret is set (exposed as a job-level `env` and compared with an empty string, since `secrets` can't be used in `if:`) and prints a notice that the token is missing; every other step, checkout and setup included, carries the same condition, so a run without a token costs seconds and succeeds. This also covers the time between merging this change and the maintainer creating the secret.

### Plugin and properties in the root build

The plugin is added to `gradle/libs.versions.toml` (`sonarqube = "7.6.0.18749"`, plugin id `org.sonarqube`) and applied in the root `build.gradle.kts` (not `apply false`), which is where the plugin expects it for multi-module builds.
Root `sonar` properties: `sonar.projectKey`, `sonar.organization`, `sonar.host.url` left at its default (`https://sonarcloud.io`), `sonar.exclusions` for `**/build/generated/**` (`core`'s generated `BuildInfo`).
In the existing `subprojects` block, under `plugins.withId("org.jetbrains.kotlinx.kover")`, each module sets `sonar.coverage.jacoco.xmlReportPaths` to its own `build/reports/kover/report.xml` (Kover writes JaCoCo's XML format), so a module that stops applying Kover stops pointing at a report.
The plugin only classifies the `main` and `test` source sets: the computed properties showed `core`'s `src/testFixtures` and `cli`'s `src/e2eTest` in neither `sonar.sources` nor `sonar.tests`, so they wouldn't have been analysed at all.
The same `subprojects` block appends the Kotlin source folders of the `testFixtures` and `e2eTest` source sets, where a module has them, to that module's `sonar.tests`, inside the `properties` action, which the plugin runs after computing its defaults, so source sets created later in a module's build script are included.
`cli`'s `src/launchers` holds shell launchers copied into the distribution, not Kotlin, and stays out.

### Checking the properties without SonarQube Cloud

`-Dsonar.scanner.dumpToFile` doesn't work before the setup: the scanner asks the server for its plugin list before writing the dump, and fails with "Not authorized or organization not found" while the organization doesn't exist.
Instead, the properties the plugin computes were read with a throwaway init script (kept outside the repository) that prints the root `sonar` task's properties on `./gradlew sonar --dry-run`.
They showed each module with its own existing `build/reports/kover/report.xml`, the project key and organization, `sonar.exclusions` at the root (inherited by every module, so `core`'s `build/generated/buildInfo`, which the plugin adds to `sonar.sources`, is excluded), and the test folders above.
The project key and organization are the values SonarQube Cloud assigns when importing the repository (expected `CiroFeliu_Taxilane` and `cirofeliu`); the maintainer confirms them in the first setup step and the build uses whatever SonarQube Cloud shows. They are public identifiers, not secrets.

### The quality gate never waits

`sonar.qualitygate.wait` stays at its default (`false`): the scanner uploads the report and the workflow ends without waiting for the gate, so a failed gate can't fail the job.
The gate is not added to branch protection, and with no pull request analysis there is no pull request check to require.
The documentation page states both, so nobody makes it required later by mistake.

### `develop` as SonarQube Cloud's main branch

SonarQube Cloud keeps its full history (activity graphs, new code period) for the main branch.
Since `main` only receives releases, the maintainer renames the project's main branch to `develop` during setup; otherwise every analysis would land as a short-lived branch with no history.

### Configuration cache

The plugin supports the configuration cache since `7.2.0`, so the workflow uses the build's settings as they are.
Checked locally without a token: two runs of `./gradlew koverXmlReport sonar --dry-run` stored and then reused the configuration cache, with no configuration cache problems (the problems report only lists Gradle deprecations from other plugins). A real run of `koverXmlReport sonar` also stored the entry and reached the scanner, which stopped only at the server's authorization. The workflow uses the build's settings as they are.

### A trimmed Kotlin quality profile, set up by the maintainer

Quality profiles live in SonarQube Cloud, not in the repository, so this change documents the profile instead of applying it.
The profile ("Taxilane Kotlin") extends Sonar way and deactivates only the Kotlin rules that detekt, as configured in `feature/quality-guardrails`, already enforces as a barrier (long parameter lists, long methods, large classes, cyclomatic complexity, too many functions, unsafe calls on nullable types, too many throws). The rule list was read from SonarQube Cloud's public API (`api/rules/search?languages=kotlin`, which needs an `organization` parameter; a public organization was used, since the project's doesn't exist yet) and compared with the seven rules `quality-guardrails` names: `LongParameterList` → `kotlin:S107`, `LongMethod` → `kotlin:S138`, `CyclomaticComplexMethod` → `kotlin:S3776` (cognitive complexity, the closest measure: Kotlin has no cyclomatic complexity rule), `LargeClass` → `kotlin:S104` (file length, also enforced by the architecture tests' file length cap). `TooManyFunctions`, `UnsafeCallOnNullableType` and `ThrowsCount` have no Kotlin rule in SonarQube Cloud. The documentation page holds the table.
Complexity and duplication are measures, not rules, so they stay in the dashboard whatever the profile.
Alternative: keep Sonar way unchanged. Rejected: once detekt is in, the same finding would be counted as debt twice, once as a baseline entry and once as a Sonar issue, and the issue count would stop meaning anything.
Until detekt reaches `develop`, the trimmed rules simply aren't counted anywhere outside the dashboard; that is accepted for the few weeks between the two changes.
Outcome during setup: SonarQube Cloud has replaced "Sonar way" with three built-in tiers, and the default Kotlin one the project uses, Sonar way core, activates none of the four rules (Sonar way extended activates `kotlin:S3776`, Sonar way comprehensive `kotlin:S107` and `kotlin:S3776`). No custom profile was created: the default already avoids the double count, and the documentation keeps the table for anyone who moves the project to a larger tier.

### detekt's reports in a follow-up

detekt isn't in `develop` yet: `feature/quality-guardrails` adds it with tasks per source set writing XML into `build/reports/detekt/`.
Preparing `sonar.kotlin.detekt.reportPaths` now would point at files that don't exist and couple this change to task names that may still change in that branch's review.
Instead, the follow-up (a roadmap bullet added when archiving) adds the detekt tasks before `sonar` in the workflow and the report paths per module, once detekt is merged.

### CodeScene Community as a follow-up option, not now

CodeScene's free community edition for open-source projects reads the git history through a GitHub App, without touching CI, and shows hotspots (files that change often and are complex) and code health trends.
That is complementary to SonarQube Cloud (behavioural analysis rather than static figures) but it is a second dashboard to look at, and installing a GitHub App is the maintainer's call.
It is mentioned in the documentation page as a possible later addition and is not part of this change.

### Documentation

`docs/process/quality-dashboard.md` and `.es.md`, listed in `mkdocs.yml`'s Process section after "Release": what the dashboard shows and where (the project's public SonarQube Cloud URL), that it is informative and never required, how the workflow runs and how to start it by hand, the one-time setup steps, the trimmed profile's rules, and the follow-ups (detekt, CodeScene).
The page contains no token, no local path and no personal data.

## Risks / Trade-offs

- [The dashboard's coverage differs from Kover's because the composables excluded by annotation in Kover count as lines to cover in SonarQube Cloud] → the first analysis after merging (Workflow follow-up in tasks.md) compares each module's figure with `koverVerify`'s (the desktop app's composables, and `cli`'s `MainKt`, which Kover excludes by class); if they differ, the composable files are listed in `sonar.coverage.exclusions` by path in the desktop app's module, or the difference is documented if paths can't express it. Kover stays the barrier either way.
- [Kotlin analysis and Kover's XML report disagree on lines in generated or inline code] → the dashboard is a trend; the comparison above shows the size of the gap once.
- [The personal access token belongs to the maintainer's account and grants what that account can do] → the documentation recommends a dedicated token used only for this secret, regenerated if leaked; scoped organization tokens are a paid-plan feature.
- [Running the full test suite a second time per merge] → free minutes for a public repository; concurrency cancels bursts.
- [Merge conflict with `feature/quality-guardrails` in the root `build.gradle.kts` and `libs.versions.toml`] → both add independent blocks; whichever lands second resolves it keeping both.
- [SonarQube Cloud changes its free offer for open source] → the analysis is informative and isolated in one workflow; turning it off is deleting the workflow and the plugin.

## Migration Plan

1. Merge with the secret absent: the workflow runs on `develop` and skips the analysis, saying the token is missing.
2. The maintainer does the one-time setup (organization, project, main branch `develop`, Automatic Analysis off, default Kotlin profile checked, `SONAR_TOKEN`) and starts the workflow by hand.
3. Rollback: delete `quality.yml` and the plugin; the SonarQube Cloud project can be deleted from its administration page.

GitHub only offers `workflow_dispatch` for workflows already on the repository's default branch (`develop`), and the job only analyses `develop`, so the first real analysis is the first push to `develop` after merging. Before merging, the change is validated without a token (properties dump, configuration cache, workflow syntax); the checks that need a real analysis are listed in tasks.md's Workflow follow-up and done right after the merge.

## Open Questions

- The exact project key and organization key SonarQube Cloud assigns (confirmed by the maintainer in setup; the expected values are in the build until then).
