# Tasks

## 1. Coverage parity

- [x] 1.1 Compare macOS and Linux Kover reports on the same commit before #406 and record the result in design.md
- [x] 1.2 After #406, compare again on `develop` with Linux under `xvfb-run` and record the figures and the remaining differences in design.md

## 2. Workflow and docs

- [x] 2.1 Move the `Quality` job to `ubuntu-latest` and run its Gradle command under `xvfb-run -a`
- [x] 2.2 Update `docs/process/quality-dashboard.md` and `docs/process/quality-dashboard.es.md` (Linux job, virtual display, why the coverage matches) and verify `mkdocs build --strict` passes

## 3. Integration

- [x] 3.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`, and verify all pass
- [x] 3.2 Run the `Sonar configuration` check's command locally and verify it passes

## Workflow follow-up

- After merge, check that the `Quality` run on `develop` succeeds on Linux and that the dashboard's coverage per module matches the previous analysis, except the four `AwtAppDesktop` lines.
