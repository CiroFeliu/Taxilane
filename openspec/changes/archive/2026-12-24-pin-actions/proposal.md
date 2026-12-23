# Proposal

## Why

`gradle/actions/setup-gradle` and every `actions/*` action are used by tag, and a tag can be moved: whoever moves it changes the code that runs in the jobs that build, sign and publish the installers. Three `curl -L` commands would also follow a redirect to plain `http`, and two of them download the checksums that end up in the Homebrew and Scoop packages (issue #464).

## What Changes

- Every action in `.github/workflows/` is referenced by its full commit SHA, with its version in a comment on the same line. That includes `actions/*`.
- The three `curl` commands in `release.yml` and `macos-installer.yml` only accept HTTPS, redirects included, with TLS 1.2 or later.
- A check of our own runs on every pull request, documentation-only ones included, and fails on an action that isn't pinned or a `curl` that isn't restricted to HTTPS.
- Dependabot groups the updates of all actions in one weekly pull request, since pinned actions get an update for every patch version.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `continuous-integration`: a new requirement for the check of pinned actions and another for the check of HTTPS-only downloads.
- `release-integrity`: the requirement on job privileges no longer exempts `actions/*` and `gradle/*` from the commit SHA, and a new requirement covers the downloads of a release.

## Impact

- `.github/workflows/`: every workflow with a `uses:` of an external action; only those lines, the three `curl` lines and a step of `tests.yml` change.
- `.github/tests/`: a new script and its test.
- `.github/dependabot.yml`: a group for the actions.
- `docs/process/release.md` and `.es.md`: the "Pinned actions" section.
- No change in the app, the CLI or what users install.
