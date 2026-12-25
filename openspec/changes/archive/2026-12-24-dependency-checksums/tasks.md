# Tasks

## 1. Update command

- [x] 1.1 Add the tests of the comparison (`scripts/test_update_dependency_checksums.py`: new version, removed artifact, unchanged file, same version with another checksum, which restores the previous file), see them fail, and add `scripts/update-dependency-checksums.py` until they pass
- [x] 1.2 Add to `desktopApp/build.gradle.kts` the task that resolves the packaging jars and the hot reload jar of the other systems
- [x] 1.3 Run the script's tests in the scope job of `tests.yml`

## 2. Gradle

- [x] 2.1 Generate `gradle/verification-metadata.xml` with the command, trusting sources and Javadoc, and compare the `kotlin-stdlib`, Compose and Skiko checksums with the ones Maven Central publishes
- [x] 2.2 Set `distributionSha256Sum` in `gradle-wrapper.properties` and check it with an empty Gradle home
- [x] 2.3 With one altered checksum, and with one removed, the build fails and names the artifact

## 3. Docs tools

- [x] 3.1 Add the `requirements-docs.in` cases to `docs-only-test.sh`, see them fail, and add the file to `docs-only.sh` and to the paths of `docs.yml`
- [x] 3.2 Move the five direct dependencies to `requirements-docs.in` and generate `requirements-docs.txt` with hashes
- [x] 3.3 In `docs.yml`, install with `--require-hashes --only-binary :all:` and the OpenSpec CLI with `--ignore-scripts`; `actionlint` passes

## 4. Documentation

- [x] 4.1 Explain in `docs/process/branching.md` and `.es.md` how to update a dependency, a Dependabot pull request and the docs tools, and what to do when a checksum doesn't match
- [x] 4.2 Name `requirements-docs.in` in `docs/process/release.md` and `.es.md`, and add the short rule to `AGENTS.md`

## 5. Verification

- [x] 5.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass with verification on
- [x] 5.2 In a clean Python 3.13 environment, the hashed install, `mkdocs build --strict` and the changelog hook's tests pass

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive with `/openspec-archive-change`, then the implementation commit and push, the update with `develop` (regenerating both files if #380 or #470 was merged), the pull request to `develop` with `Closes #467`, and the issue to In review.
- Before merging, run `Release candidate` by hand on the branch and check that every installer is packaged.
