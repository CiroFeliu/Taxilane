# Design

## Context

`PrepareHotMcpLaunchUseCase` reuses `launch.json` when `server.argfile` exists, no build file listed in it is newer than it, and its Java executable and jars still exist.
Gradle writes `launch.json` itself, through the init script, and the use case writes `server.argfile` afterwards.

## Goals / Non-Goals

**Goals:**
- An interrupted run never leaves a launch that later runs take as valid.
- A change in Taxilane, its init script or the build logic reads the launch again.
- Launches kept by earlier versions are replaced without an error.

**Non-Goals:**
- Avoiding a second Gradle run when two sessions read the same launch at the same time.
- Watching files Gradle reads outside the repository, such as `~/.gradle/gradle.properties`.

## Decisions

### The argument file is derived on every run
Every run computes the argument file from the kept launch and writes it when its content differs.
Writing only on a difference leaves the file alone while other sessions start from it.
Alternative discarded: storing in the argument file the fingerprint of its `launch.json`: Java's argument files allow comments, but it adds a second format to parse to save a string comparison.

### The kept launch is Gradle's launch plus a fingerprint, written by the use case
Gradle writes the bare launch to a file of its own per run, `launch.json.<uuid>`; the use case then deletes it and writes `launch.json` with `{"fingerprint": …, "launch": {…}}`.
Sharing `launch.json` with Gradle would let two sessions starting together read each other's format and fail.
A bare launch, left by an earlier version, doesn't decode as a kept launch, so it is stale by construction: no field with a default value, no migration.
Alternative discarded: passing the fingerprint to the init script so Gradle writes it: the build files aren't known before Gradle runs.

### What the fingerprint covers
A SHA-256 of the reader's own fingerprint (Taxilane's version and the init script's text) and of the path and modification time of every watched file: the build files the launch lists, and every file under its build logic folders.
Comparing for equality instead of "newer than the launch" also notices files that are added, deleted, or replaced by an older copy.
The root candidates (settings, `gradle.properties`, wrapper properties) are listed even when missing, so creating one is noticed too.
The reader exposes its fingerprint through the port, because the use case can't depend on `BuildInfo` or on the adapter.
Alternative discarded: hashing contents: it reads every source of the included builds each time an agent session starts.

### Which build logic files are watched
The init script lists `buildSrc` and the folder of every build in the composite, nested ones included (each build records its folder on the root build, because `gradle.includedBuilds` only has the direct ones); the use case walks them on every run, so new files count.
The walk follows symbolic links, except those back to a folder it is already in, and skips names starting with a dot and, outside a `src` folder, `build` and `node_modules`: Gradle writes there on every build, which would make the launch stale each time. Inside `src`, a package named `build` is still watched; a folder with a build script of its own counts as a project again, wherever it is.
Included builds that hold ordinary libraries are watched as well: Gradle's public API doesn't tell them from build logic, and an unneeded read costs one Gradle configuration, while a missed one runs the wrong server.

### Barrier
The regression tests are the barrier: an old argument file next to a newer launch, a launch by another reader, a bare launch, and changed, added and deleted build logic sources.
The reader's fingerprint is tested to change with the version and with the script, so neither can drop out of it.

## Risks / Trade-offs

- [Editing any file of an included build reads the launch again on the next session] → one Gradle configuration, only when something changed.
- [A build file edited while Gradle reads the launch can be missed] → the window existed before; it closes with the next edit, or by deleting `build/taxilane/hot-mcp/`.
- [`git switch` back and forth changes modification times] → an unneeded read, never a stale launch.
