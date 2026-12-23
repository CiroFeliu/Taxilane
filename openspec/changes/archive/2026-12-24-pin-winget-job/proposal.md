# Proposal

## Why

The `update-winget` job of a release pins `winget-releaser` to a commit, but that action runs `cargo-bins/cargo-binstall@main` and installs `komac` without a version (issue #481). Whoever controls either of them runs code in the job that later receives `WINGET_TOKEN`, a token that can write to the maintainer's public repositories.

## What Changes

- The job stops using `winget-releaser`. It runs `komac`, the tool that action wraps, directly: one fixed version, downloaded from its official release over HTTPS and checked against a checksum kept in this repository.
- The download is verified in a step that has no token. Only the step that opens the pull request receives it.
- Every release candidate installs that same `komac`, so a wrong version or checksum shows up before a release.
- A check on every pull request refuses actions that aren't from `actions/*` or `gradle/*`, since pinning any other action doesn't pin what it runs inside.
- What the job does for winget stays the same: it opens the pull request with the release's version and `.msi`, and skips it with a warning while the package isn't in `winget-pkgs`.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `windows-package-distribution`: new requirements for the verified tool of the winget job and for skipping a package that isn't in winget yet, which the job already does and the spec contradicts.
- `continuous-integration`: a new requirement for the check of who publishes the actions, and another for the release candidate installing the winget tool.

## Impact

- `.github/workflows/release.yml`: only the `update-winget` job.
- `.github/workflows/release-candidate.yml`: one new job. `.github/workflows/tests.yml`: the new check and tests in the `Scope` job.
- `.github/winget/`: a new install script. `.github/tests/`: its test, and the new check with its own.
- `docs/process/release.md` and `.es.md`: step 10, "Windows package managers", and how to update `komac`.
- `WINGET_TOKEN` doesn't change. No change in the app, the CLI or what users install.
