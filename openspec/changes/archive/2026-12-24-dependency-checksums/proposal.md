# Proposal

Issue: #467

## Why

Taxilane publishes signed installers built from about 300 third-party jars, and nothing checks that the jar a build downloads is the one a previous build used. The docs tools have the same gap: only five direct dependencies are pinned, and the other 29 packages are whatever PyPI serves that day.

The issue asks to decide first whether Gradle's dependency verification is worth its cost. It was measured for this proposal (see the design): one file generated on one machine serves macOS, Linux and Windows, and each dependency update needs one extra command. The proposal is to adopt it, checking jars only.

## What Changes

- Gradle checks the SHA-256 of every jar it downloads, plugins included, against `gradle/verification-metadata.xml`. A jar that is missing from the file or doesn't match fails the build.
- The Gradle wrapper checks the SHA-256 of the Gradle distribution it downloads.
- One command regenerates the file after a dependency update. It refuses to replace the checksum of a version that was already listed.
- `requirements-docs.txt` becomes a generated file with the whole tree and its hashes, from a new `requirements-docs.in` with today's five direct dependencies. CI installs it with `--require-hashes --only-binary :all:`.
- CI installs the OpenSpec CLI with `--ignore-scripts`.
- `docs/process/branching.md` and its translation explain how to update a dependency, Dependabot's pull requests included. `AGENTS.md` gets the short rule.

## Capabilities

### New Capabilities

- `dependency-verification`: which downloaded dependencies are checked against committed checksums, and how those checksums are updated.

### Modified Capabilities

- `continuous-integration`: `requirements-docs.in` counts as documentation, like `requirements-docs.txt`.

## Impact

- New `gradle/verification-metadata.xml` (about 1,500 lines), `requirements-docs.in`, and an update script with its tests in `scripts/`.
- `gradle/wrapper/gradle-wrapper.properties`, `desktopApp/build.gradle.kts` (one task), `requirements-docs.txt`, `docs.yml`, one step in `tests.yml`, and the script that decides what is documentation. The root `build.gradle.kts` doesn't change.
- Dependabot's Gradle pull requests fail until someone runs the command on them. Its wrapper and docs pull requests don't need it.
- #380 (Kotlin 2.5.0) and #470 (`mkdocs-material`) cross this change: whichever is merged second regenerates its file.
