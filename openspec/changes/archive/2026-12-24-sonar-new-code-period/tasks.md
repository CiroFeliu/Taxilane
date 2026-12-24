# Tasks

## 1. Analysis configuration

- [x] 1.1 Make `sonarConfigCheck` fail when the root `sonar.projectVersion` is missing or isn't `X.Y.Z`, and verify it fails on the current build, which sends `unspecified`
- [x] 1.2 Set `sonar.projectVersion` in the root `build.gradle.kts` from the Herdr plugin's manifest, and verify the check passes and the dump shows the manifest's version
- [x] 1.3 Set `sonar.coverage.exclusions` to `.github/**` and verify the dump shows it
- [x] 1.4 Add the manifest to the path filter of `.github/workflows/sonar-config.yml` and verify the check fails when the manifest's version line is broken, restoring it afterwards

## 2. Documentation

- [x] 2.1 Document the version, the coverage exclusion, what is analysed besides Kotlin and the extended check in `docs/process/quality-dashboard.md` and `docs/process/quality-dashboard.es.md`, and verify `mkdocs build --strict` passes

## 3. Integration

- [x] 3.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`, and verify all pass

## Workflow follow-up

- Review, archive, commit, push and open the pull request with base `develop`.
- After merge, check that the analysis carries the version and that `.github/` has no lines to cover.
- After the next release, check that the new code period starts at its version.
