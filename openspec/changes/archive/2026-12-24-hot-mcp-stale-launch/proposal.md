# Proposal

Issue: #478

## Why

`taxilane mcp hot-reload` keeps the launch it reads through Gradle and reuses it while it looks current, but it can miss that it isn't:

- `launch.json` and `server.argfile` aren't linked. If Taxilane dies after Gradle writes a new `launch.json` and before the argument file is rewritten, every later run starts the old server from the old argument file.
- The kept launch doesn't record which init script or version of Taxilane produced it, so a corrected init script doesn't reach the worktrees that already have a launch.
- Only build scripts are watched, not the sources of `buildSrc` and included builds. Raising the Hot Reload version in a convention plugin keeps the old server.

## What Changes

- The argument file is derived from the kept launch on every run, so it can't lag behind it.
- The kept launch carries a fingerprint of what it depends on: Taxilane's version, the init script, the build files, and the files of the build logic (`buildSrc` and included builds). A launch whose fingerprint doesn't match is read again.
- A launch kept by an earlier version has no fingerprint: it counts as stale and is read again once, without failing.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `hot-reload-mcp-launcher`: when a kept launch is stale, and how the argument file follows it.

## Impact

- `core`: `PrepareHotMcpLaunchUseCase`, `HotMcpLaunch`, the `HotMcpLaunchReader` port and `GradleHotMcpLaunchReader` with its init script.
- `docs/guide/cli.md`, `docs/guide/headless-app.md` and `docs/architecture/cli.md`, with their Spanish translations.
- The first run in each worktree after updating Taxilane reads the launch through Gradle once.
