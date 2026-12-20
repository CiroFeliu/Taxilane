# Proposal

## Why

The release process asks for a half-hour manual rehearsal on a clean macOS account before merging a release, and it is no longer done. What it found lately was wording and looks, which don't justify holding a release. The packaged smoke test already goes through the same path on clean runners of every operating system.

## What Changes

- The rehearsal stops being a step of the release process. It stays as a guide for before a demo, with the latest published release.
- A release pull request is merged once `Tests` and `Release candidate` are green on the branch's last commit.
- A failure that shows only in the installed app leaves a check in the packaged smoke test with its fix.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `packaged-smoke-test`: the rehearsal is for demos only, and a new requirement makes the smoke test grow with the failures it missed.

## Impact

- `docs/process/release.md`, `docs/process/clean-account-rehearsal.md` and their Spanish translations.
- `AGENTS.md`: one line in "Tests".
- No code or workflow changes.
