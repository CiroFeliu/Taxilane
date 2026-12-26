# Tasks

## 1. Build

- [ ] 1.1 Make `sonarConfigCheck` fail when a module passes no detekt report, and verify it fails naming the three modules before 1.3
- [ ] 1.2 Add the `taxilane.detektFullReports` property to the detekt tasks; verify that with it the reports hold the baseline's findings and every file exists inside its module, and that without it `detekt detektBaselineCheck` passes and the baselines are untouched
- [ ] 1.3 Pass each module's reports in `sonar.kotlin.detekt.reportPaths` with the property on; verify with the configuration dump that every path is a written report, and that without the property the key is absent
- [ ] 1.4 Order `sonar` after detekt without depending on it; verify with a detekt task made to fail that `sonar` still runs under `--continue`, dumping its configuration instead of uploading

## 2. Workflows

- [ ] 2.1 Run `detektAll` with the property in `quality.yml`, and pass the property in `sonar-config.yml`; verify by running both commands locally with the dump and unreachable server URLs

## 3. Documentation and validation

- [ ] 3.1 Update the quality dashboard page in both languages: what it shows, how it runs, the local command, the text that still speaks of detekt as pending, and the follow-up; verify with `mkdocs build --strict`
- [ ] 3.2 Remove the roadmap bullet in both languages; verify no other line changed
- [ ] 3.3 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; verify they pass

## Workflow follow-up

- Run `code-review high`, archive the change and open the pull request to `develop`, listing the checks below as pending.
- After merging, check in the `Quality` run's log that the scanner imports eight reports with no "No input file found" warning.
- After merging, check on the dashboard that detekt's issues appear in the three modules, and whether the quality gate counts them as new code.
