# Tasks

## 1. Barrier

- [ ] 1.1 Add the `TestInputs` rule and its unit tests in `core`'s architecture tests, one per scenario of the spec that the rule decides; verify with `./gradlew :core:test --tests '*TestInputsTest'`
- [ ] 1.2 Run the rule on the repository from `RepositoryArchitectureTest` before touching the build scripts; verify it fails for exactly the manifest and the two icons
- [ ] 1.3 Describe the rule in `docs/architecture/overview.md` and `docs/architecture/overview.es.md`; verify with `mkdocs build --strict`

## 2. Inputs

- [ ] 2.1 Declare the manifest as an input of `test` in `cli/build.gradle.kts`; verify that `HerdrPluginManifestTest` fails without `--rerun` after setting `version = "broken"` in the manifest, and restore it
- [ ] 2.2 Declare the two icons as inputs of `test` in `desktopApp/build.gradle.kts`; verify that `AppIconResourceTest` runs again after changing an icon, and restore it
- [ ] 2.3 Verify that the repository's architecture tests pass with both declarations

## 3. Integration

- [ ] 3.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`, and verify they pass

## Workflow follow-up

- Review the change with `code-review`, archive it and open the pull request to `develop` with `Closes #525`.
