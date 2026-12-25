# Design

## Context

Measured on 2026-12-24 in a throwaway copy of `develop` (577872d7), with Gradle 9.9.4:

| | Every file | Jars only |
|---|---|---|
| Artifacts listed | about 800 | 295 |
| Lines of `verification-metadata.xml` | 3,480 | 1,484 |

- **Systems**: Compose 1.13 brings Skiko's native library as `skiko-awt-runtime-all`, one jar for every system. The `desktop-jvm-<system>` artifacts that differ are POMs without a jar. The only jar that depends on the system is `skiko-awt-runtime-<system>`, used by `composeHotReloadDevTools`, that is, by `hotRun` on a developer's machine.
- **Discovery**: `--write-verification-metadata sha256 help` resolves every resolvable configuration, plugins included. It misses what a task resolves while it runs: ProGuard with its dependencies and `gradle-plugin-internal-jdk-version-probe`, which only packaging uses. A full build without the build cache asks for nothing else.
- **Dependabot**: it doesn't update `verification-metadata.xml` (dependabot-core#1996, open since 2020). Its source does manage `distributionSha256Sum` in the wrapper, and regenerates a `.txt` compiled by `pip-compile` from its `.in`, hashes included.
- **Frequency**: from 2026-10-31 to 2026-12-24 Dependabot opened 8 pull requests for Gradle dependencies, 5 for the wrapper and 4 for the docs.
- **Docs tree**: 34 packages, all with a wheel for Linux and Python 3.13. The site builds in strict mode from the hashed file.
- **OpenSpec CLI**: none of its 66 packages has an install script, and it validates the 108 specs when installed with `--ignore-scripts`.

## Goals / Non-Goals

**Goals:** a build fails when a jar, the Gradle distribution or a docs package isn't the one recorded in the repository; updating a dependency stays one command.

**Non-Goals:** detecting a malicious version published by its own author (its checksum would be recorded like any other); PGP signatures; the JDK that Gradle's toolchains or `setup-java` download; a lockfile for the OpenSpec CLI's dependencies; pinning actions (#464).

## Decisions

### Adopt Gradle's dependency verification

What it protects from: a repository, a mirror or the CI cache serving a different file for a version already in use. It matters here because the result is signed and installed by other people. The cost is one command on about one Dependabot pull request a week, and a 1,500-line file nobody edits by hand.

Discarded: not adopting it and writing down why. It is a defensible choice, since published versions on Maven Central can't be changed and the attack is rare. It would leave the release build trusting every download, to save about a minute a week. If the command turns out to be a burden, deleting the file turns verification off.

### Check jars, not POMs or module files

`<verify-metadata>false</verify-metadata>`, which Gradle's guide recommends to start with. Every jar is still checked, and an altered POM that brings in another library fails, because that library's jar isn't listed. It halves the file and avoids a known failure: a file generated with a warm cache lacks parent POMs that a clean machine downloads (gradle/gradle#19228).

What is lost: an altered POM could still choose another version among the jars already listed, or drop a dependency.

### Checksums, not signatures

Discarded: PGP. Some plugins aren't signed and would need checksums anyway, and it adds a keyring and key servers to maintain.

### Sources and Javadoc are trusted

IDEs download them while importing the project, and they are never part of a build. Without this exception, opening the project in IntelliJ IDEA would fail. The same goes for `gradle-<version>-src.zip`, which Gradle downloads to show an IDE the sources of its Kotlin DSL.

### One command regenerates the file

`scripts/update-dependency-checksums.py`, with Python's standard library, as `scripts/mkdocs/` already does. It:

1. Keeps the current file aside and leaves only its configuration, so entries nothing uses any more disappear. Gradle never removes them.
2. Runs `./gradlew --write-verification-metadata sha256 help resolveEveryConfiguration :desktopApp:resolveUndiscoveredDependencies`. The first task comes from an init script and fails when a dependency can't be downloaded, which `help` alone ignores, leaving its jars out of the file. The second one, in `desktopApp/build.gradle.kts`, resolves what `help` misses without compiling anything: ProGuard, the jar Compose uses to check the JDK before packaging, and the hot reload jar of the other systems.
3. Compares the result with the previous file and with the committed one. If an artifact with the same group, name, version and file accepts a checksum neither of them had, `also-trust` entries included, it restores the previous file, names the artifact and fails.

Step 3 is needed because starting from an empty file would otherwise record an altered jar as good. The committed file counts because a run killed half way can leave the working one empty.

Discarded: Gradle's own command alone. It accumulates old entries, and forgetting ProGuard would only show up when packaging a release.

### Dependabot's pull requests are completed by hand

The maintainer or an agent runs the command on the pull request's branch and pushes. Dependabot stops rebasing that branch, so it is updated first with `@dependabot rebase`, or started again with `@dependabot recreate`.

Discarded: a workflow that commits the file. It needs a token that can write to the repository in a job that runs the updated plugins, commits made with `GITHUB_TOKEN` don't start the required checks, and nobody would look at what it records.

### The wrapper checks its distribution

`distributionSha256Sum` in `gradle-wrapper.properties`, with the value Gradle publishes for 9.9.4. Dependabot keeps it up to date.

### `requirements-docs.in` and a generated `requirements-docs.txt`

`pip-compile` with Python 3.13, the version CI uses, writes the whole tree with its hashes. The `.txt` keeps its name, so `pip install -r requirements-docs.txt` still works, and now checks hashes too. The command is in the file's header.

Discarded: `uv pip compile`, whose header Dependabot's `pip` updater doesn't recognise as `pip-compile`'s.

### The barrier

Verification is its own barrier: a dependency added without its checksum fails `Tests` on every system. The script's tests cover the comparison, and run in the scope job of `tests.yml`, next to the other script tests.

## Risks / Trade-offs

- [A new version of Compose resolves another jar only while packaging, which no pull request check does] → The release candidate workflow, which runs on every push to a release branch, fails and names the jar. It is then added to `resolveUndiscoveredDependencies`.
- [A task or system not measured here resolves a jar that isn't listed] → The pull request's checks run tests, coverage and static analysis on the three systems. Before merging, the release candidate workflow is run by hand on this branch, which packages for all of them, Intel Macs included.
- [The first file records whatever the repositories serve today] → Accepted, and inherent to checksums. The `kotlin-stdlib`, Compose and Skiko jars are compared with the checksums Maven Central publishes.
- [Two open pull requests that update dependencies conflict in the file] → Update the second with `develop` and run the command again; never merge the file by hand.
- [The docs tree is compiled on macOS and installed on Linux] → Checked: the resulting list is the one a Linux install needs. A package only Linux needed would make `--require-hashes` fail in the pull request.
