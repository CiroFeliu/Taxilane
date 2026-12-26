# Proposal

## Why

The scope job of the `Tests` workflow decides whether a pull request only changes documentation, and it gets two cases wrong. With a very long list of changed files it fails instead of answering, so `Tests verdict` fails on every rerun (#506). And it counts the command line guide as documentation no test reads, although two tests read it, so a pull request that breaks them is merged in green and `develop` fails afterwards (#491).

## What Changes

- The scope job answers whatever the length of the list of changed files.
- A pull request that edits a page a test reads (today `docs/guide/cli.md` and `docs/guide/cli.es.md`) runs the test suite.
- A test fails when another test starts reading a documentation file and the scope job doesn't know, or when the scope job lists a file no test reads any more.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `continuous-integration`: what counts as documentation, and which pull requests skip the test suite.

## Impact

`.github/tests/docs-only.sh` and its test, a new architecture test in `core` with the script as an input of its `test` task, and the release and architecture pages in both languages. The workflows and the product don't change.

## Non-goals

- Running only the tests that read the edited page.
- Changing what the Docs workflow checks.
