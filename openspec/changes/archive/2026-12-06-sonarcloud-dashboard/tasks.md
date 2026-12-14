# Tasks

## 1. Gradle plugin and properties

- [x] 1.1 Add `sonarqube = "7.6.0.18749"` and the `org.sonarqube` plugin to `gradle/libs.versions.toml`, apply it in the root `build.gradle.kts`, and verify `./gradlew tasks --all` lists `sonar` on the root project
- [x] 1.2 Set the root `sonar` properties (`sonar.projectKey`, `sonar.organization`, `sonar.exclusions` for `**/build/generated/**`) and, in the `subprojects` block under the Kover plugin, each module's `sonar.coverage.jacoco.xmlReportPaths` pointing at its `build/reports/kover/report.xml`; verify with a properties dump (`./gradlew koverXmlReport sonar -Dsonar.scanner.dumpToFile=<scratchpad file>`) that every module carries its own existing report path and that `BuildInfo.kt` is excluded
- [x] 1.3 Check in the same dump that `src/testFixtures` (`core`) and `src/e2eTest` (`cli`) are in `sonar.tests` and not in `sonar.sources`; add them to `sonar.tests` in their module only if they aren't, and record the outcome in `design.md`
- [x] 1.4 Run the dump twice and verify the second run reports the configuration cache reused with no problems; if it fails, use `--no-configuration-cache` on the workflow's Gradle call only and record why in `design.md`
- [x] 1.5 Verify `./gradlew test koverVerify` still passes and the architecture tests report nothing about the build changes

Note on 1.2–1.4 and 4.1: the scanner's `-Dsonar.scanner.dumpToFile` needs the SonarQube Cloud organization to exist, so those checks were made on the properties the plugin computes, read with a throwaway init script on `./gradlew sonar --dry-run`, and on two `koverXmlReport sonar --dry-run` runs for the configuration cache (see design.md, "Checking the properties without SonarQube Cloud"). The scanner-side checks move to the Workflow follow-up's first analysis.

## 2. Quality workflow

- [x] 2.1 Create `.github/workflows/quality.yml`: `push` to `develop` and `workflow_dispatch`, `permissions: contents: read`, concurrency cancelling superseded runs, one `macos-latest` job conditioned on `github.repository == 'CiroFeliu/Taxilane'` and `github.ref == 'refs/heads/develop'`, checkout with `fetch-depth: 0` and `persist-credentials: false`, Corretto 21, `gradle/actions/setup-gradle@v6`, and `./gradlew koverXmlReport sonar` with `SONAR_TOKEN` only in that step's environment
- [x] 2.2 Add the token check: a step that prints that `SONAR_TOKEN` is missing and makes the analysis step skip, without failing the job; verify the conditions by reading the workflow against each scenario of the `quality-dashboard` spec (fork, feature branch, pull request, missing token, failed gate)
- [x] 2.3 Validate the workflow's syntax with `actionlint` if installed (otherwise by comparison with `test-suite.yml`'s action versions and keys) and verify it doesn't use `sonar.qualitygate.wait` and no other workflow references it

## 3. Quality profile and documentation

- [x] 3.1 Build the list of SonarQube Cloud Kotlin rule keys to deactivate in the "Taxilane Kotlin" profile, by reading `https://sonarcloud.io/api/rules/search?languages=kotlin` and comparing it with the detekt rules `feature/quality-guardrails` enforces; verify each key exists in that list and record the mapping in the documentation page
- [x] 3.2 Write `docs/process/quality-dashboard.md`: what it shows and where, informative and never required, when it runs and how to start it by hand, the one-time setup (organization, project, main branch renamed to `develop`, Automatic Analysis off in Administration > Analysis Method, the profile from 3.1 extending Sonar way and set as the project's Kotlin profile, a dedicated personal access token stored as the `SONAR_TOKEN` repository secret), and the follow-ups (detekt reports, CodeScene Community)
- [x] 3.3 Write its Spanish translation `docs/process/quality-dashboard.es.md`, add the page to `mkdocs.yml`'s Process section after "Release", and verify `mkdocs build --strict` passes and the page has no token, local path or personal data

## 4. Validation

- [x] 4.1 Run `./gradlew test koverVerify` and the properties dump once more on the final tree, and verify `openspec validate sonarcloud-dashboard --strict` passes

## Workflow follow-up

- Code review (`code-review high`) of the uncommitted change, fixes, tests again.
- Archive the change; when archiving, add a roadmap bullet (both languages) for importing detekt's reports into the dashboard once detekt is in `develop`, in the section that holds the quality guardrails work.
- Implementation commit, push, bring the branch up to date with `develop`, pull request to `develop`.
- Before or after merging, the maintainer does the one-time setup in SonarQube Cloud and creates `SONAR_TOKEN` (instructions in the documentation page).
- After the first push to `develop` with the token set: check the run published an analysis, that `core`'s generated `BuildInfo.kt` isn't listed among its files, that test fixtures and end-to-end tests appear as test files, the dashboard's main branch is `develop`, the coverage of each module matches `koverVerify`'s (if the desktop app's differs because of the composables, open a follow-up with `sonar.coverage.exclusions`), and the `Tests` check and branch protection are unchanged.
