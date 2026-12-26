# Proposal

## Why

`HerdrPluginManifestTest` reads `integrations/herdr/herdr-plugin.toml`, but the file isn't an input of `cli`'s `test` task, so a change that only breaks the manifest leaves the task up to date and passes (#525). `AppIconResourceTest` has the same bug with the desktop app's packaging icons. The rule added for documentation pages misses both, because it only looks at documentation.

## What Changes

- Editing the Herdr plugin manifest runs `cli`'s tests again.
- Editing `icon.png` or `icon.ico` in `desktopApp/icons` runs the desktop app's tests again.
- An architecture test fails when a test names a file of the repository that isn't an input of the task that runs it.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `architecture-rules`: a new rule for the repository files tests read.

## Impact

The `test` tasks in `cli/build.gradle.kts` and `desktopApp/build.gradle.kts`, a new rule with its tests in `core`'s architecture tests, and the architecture page in both languages. The product doesn't change.

## Non-goals

- Changing which pull requests count as documentation, or `.github/tests/docs-only.sh`.
- Detecting reads the source doesn't spell out; `design.md` lists them.
