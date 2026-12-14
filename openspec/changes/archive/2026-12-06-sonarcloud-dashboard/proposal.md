# Proposal

## Why

The maintainer wants to see how Taxilane's technical and design debt (duplication, complexity, coverage, issues) evolves over time, not only whether a change passes.
The barriers that stop new debt already exist or are on their way (architecture tests, Kover's coverage rules, detekt with baselines that only shrink in `feature/quality-guardrails`); what is missing is a history of the figures, and SonarQube Cloud keeps one for free for public repositories.

## What Changes

- A new GitHub Actions workflow, `Quality`, analyses `develop` with SonarQube Cloud on every push to `develop` and on demand (`workflow_dispatch`), and never on pull requests: pull requests from forks get no secrets, and the dashboard follows the integration branch only.
- The analysis runs the tests and Kover's XML reports first, so SonarQube Cloud shows the same coverage the Kover rules measure, per module.
- The `org.sonarqube` Gradle plugin is applied in the root build, with the project key, the organization and each module's Kover report path; nothing else in the build changes.
- The analysis is informative only: its quality gate never fails the workflow, is never a required check, and a failed or skipped analysis blocks nothing.
- A documentation page (English and Spanish) explains what the dashboard shows, where it is, how its analysis runs, and the one-time setup in SonarQube Cloud that only the maintainer can do (organization, project, main branch `develop`, Automatic Analysis off, `SONAR_TOKEN` secret, trimmed Kotlin quality profile).
- Importing detekt's reports into the dashboard is left as a follow-up, once detekt is in `develop`.

## Capabilities

### New Capabilities

- `quality-dashboard`: the external, historical view of the code base's quality figures: when the analysis runs, what it includes (sources, tests, coverage), that it never blocks a change, and that it exposes no secret to untrusted code.

### Modified Capabilities

None. The `continuous-integration` requirements (tests, coverage rules, release gates) are untouched: the quality analysis runs in its own workflow and doesn't change any existing check.

## Impact

- `.github/workflows/quality.yml` (new).
- `build.gradle.kts` (root) and `gradle/libs.versions.toml`: the `org.sonarqube` plugin and its properties.
- `docs/process/quality-dashboard.md` and `.es.md` (new), `mkdocs.yml` navigation.
- External: a SonarQube Cloud organization and project on the free plan for open-source projects, and a `SONAR_TOKEN` repository secret, both created by the maintainer.
- `feature/quality-guardrails` also edits the root `build.gradle.kts` (detekt): a small merge conflict is expected in whichever lands second.
