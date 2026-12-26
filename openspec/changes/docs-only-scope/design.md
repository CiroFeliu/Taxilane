# Design

## Context

The scope job pipes the list of changed files into `docs-only.sh`, which exits at the first file that isn't documentation. Actions runs the step with `pipefail`, so when the rest of the list doesn't fit in the pipe's buffer, the SIGPIPE `printf` gets fails the step.

Two tests of `cli` read `docs/guide/cli.md` and `docs/guide/cli.es.md`: `StatusJsonReferenceTest`, the one #491 names, and `OverlapReasonTest`. No other test reads a file that counts as documentation. `BrandAssetExport` writes to `docs/assets`, but no test runs it on the repository.

## Decisions

### The script reads its whole input

`docs-only.sh` remembers that a file isn't documentation and answers when the list ends. The cause goes away for every caller, and `tests.yml` stays as it is.

Discarded: passing the list with a here-string in the workflow. It works too, but the script would keep failing for whoever pipes into it.

### Editing a page a test reads runs the whole suite

`docs-only.sh` answers `false` for the two guide pages, checked before the pattern that covers `docs/`. It reuses the path every other pull request takes, and `Tests verdict`, the check `develop` requires, already waits for it. The cost is low: of the last 300 commits on `develop`, 122 only changed documentation, and one of those touched the guide.

Discarded: running the tests in the Docs workflow. `develop` doesn't require that check, so a failure there wouldn't stop the merge. It would also need Java and Gradle in that workflow, and its own list of tests to run.

Discarded: counting all of `docs/guide/` as code. It would run the suite for pages no test reads.

### An architecture test keeps the list true

The list of pages in the script has to follow the tests. An architecture test in `core` compares it with the documentation files named in test sources that read from the repository's root (those that contain `Path.of("")`), and fails naming what is missing or left over. Requiring that expression leaves out the tests that only use such a path as sample data, like `OverlapDeclarationTest`.

`docs-only.sh` becomes an input of `core`'s `test` task, so editing the list alone doesn't leave the test up to date.

### The long list is tested with the workflow's own command

`docs-only-test.sh` takes the line that calls the script from `tests.yml` and runs it with `bash -eo pipefail` on 3,000 code files. A copy of the command could drift from the workflow. The case fails if that line isn't found exactly once.

## Risks / Trade-offs

- [A test that builds the path from pieces, or finds the root another way, escapes the architecture test] → Every test that reads the repository today uses `Path.of("")` and whole paths. The rule covers the way it is done here, not every possible one.
- [A typo fixed in the guide now waits for the whole suite] → Accepted, given how rarely those pages change alone.
