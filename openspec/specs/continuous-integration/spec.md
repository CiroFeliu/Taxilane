# continuous-integration Specification

## Purpose
Runs the automated test suite in CI on every branch and pull request that feeds a release, so regressions are caught at the change that introduced them.

## Requirements

### Requirement: Tests run on every pull request to develop
The system SHALL run the full test suite in CI for every pull request targeting `develop` that changes at least one file other than documentation, and report the result on the pull request. Documentation is the files under `docs/`, `openspec/`, `scripts/mkdocs/` and `.github/release-notes/`, `mkdocs.yml`, `requirements-docs.in`, `requirements-docs.txt` and Markdown files anywhere, unless a test reads them. Pull requests to `epic/**` and `release/**` branches follow the same rule.

#### Scenario: Pull request with passing tests
- **WHEN** a pull request targeting `develop` is opened or updated and every test passes
- **THEN** the CI check for that pull request succeeds

#### Scenario: Pull request with a failing test
- **WHEN** a pull request targeting `develop` is opened or updated and at least one test fails
- **THEN** the CI check for that pull request fails visibly

#### Scenario: Pull request that only changes documentation
- **WHEN** a pull request targeting `develop` changes only pages under `docs/` that no test reads and an OpenSpec change
- **THEN** the test suite does not run for that pull request

#### Scenario: Pull request that changes documentation and code
- **WHEN** a pull request targeting `develop` changes a page under `docs/` and a Kotlin source
- **THEN** the full test suite runs for that pull request

#### Scenario: Pull request that turns a source into documentation
- **WHEN** a pull request targeting `develop` only moves a Kotlin source to a page under `docs/`
- **THEN** the full test suite runs for that pull request

#### Scenario: Pull request with a very long list of changed files
- **WHEN** a pull request targeting `develop` changes 3,000 Kotlin sources
- **THEN** the full test suite runs for that pull request

### Requirement: Tests run on pushes to integration and release branches
The system SHALL run the full test suite in CI for every push to `develop` and to any `release/**` branch.

#### Scenario: Push to develop
- **WHEN** a commit is pushed to `develop` (including a pull request merge)
- **THEN** CI runs the full test suite on that commit

#### Scenario: Push to a release branch
- **WHEN** a commit is pushed to a `release/**` branch
- **THEN** CI runs the full test suite on that commit before the release pull request is merged

### Requirement: Superseded runs are cancelled
The system SHALL cancel an in-progress test run when a newer commit is pushed to the same branch or pull request.

#### Scenario: Two quick pushes to the same pull request
- **WHEN** a second commit is pushed to a pull request while the test run for the first commit is still in progress
- **THEN** the first run is cancelled and only the run for the latest commit completes

### Requirement: Tests run on every target operating system
The test workflow SHALL run the full test suite on Linux, macOS and Windows for every run it already performs, and a failure on any of them SHALL fail the check.

#### Scenario: Windows-only failure
- **WHEN** a pull request to `develop` breaks a test only on Windows
- **THEN** the check fails and names the Windows job

### Requirement: A release builds only after its tests pass
The release workflow SHALL run the full test suite on the release commit, on every target operating system, before any installer is built or any release is created, whichever event started it. It SHALL then run the packaged smoke test on every installer it built, and SHALL create the tag, the draft release and the attestations, publish the release and update the package manifests only after the smoke test passes on every operating system.

#### Scenario: Release from a pushed tag
- **WHEN** a `vX.Y.Z` tag is pushed and a test fails on that commit
- **THEN** no installer is built and no release is created

#### Scenario: Release from a merged pull request
- **WHEN** the release pull request is merged and every test and every smoke test passes
- **THEN** the installers are built, smoke tested and published as before

#### Scenario: Smoke test fails on one operating system
- **WHEN** the release pull request is merged, every test passes and the smoke test of the `.msi` fails
- **THEN** no tag is created, no release is created or published and no package manifest is updated

### Requirement: A Cask smoke test GitHub never ran doesn't block a release
The release workflow SHALL treat the smoke test as passed when its only job that didn't pass is the Homebrew Cask job on macOS Apple Silicon and GitHub cancelled that job without ever giving it a runner. The run SHALL then show a warning that the Cask wasn't smoke tested on Apple Silicon. Any other job that didn't pass, or that job cancelled after starting on a runner, SHALL keep blocking the release.

#### Scenario: No Apple Silicon runner for the Cask
- **WHEN** every smoke test job passes except the Homebrew Cask job on macOS Apple Silicon, which was cancelled without a runner
- **THEN** the tag and the release are created and published, the package manifests are updated, and the run shows a warning that the Cask wasn't smoke tested on Apple Silicon

#### Scenario: The Apple Silicon Cask job fails on its runner
- **WHEN** the Homebrew Cask job on macOS Apple Silicon starts on a runner and fails or is cancelled
- **THEN** no tag is created, no release is created or published and no package manifest is updated

#### Scenario: Another smoke job gets no runner
- **WHEN** a smoke test job other than the Homebrew Cask job on macOS Apple Silicon is cancelled without a runner
- **THEN** no tag is created, no release is created or published and no package manifest is updated

### Requirement: Tests enforce coverage thresholds
The test workflow SHALL verify every module's coverage threshold together with the tests on its macOS job, the system the thresholds are measured on, and a module below its threshold SHALL fail the check. When the coverage verification fails, the run SHALL keep every module's coverage reports as an artifact; a failing test SHALL NOT produce that artifact.

#### Scenario: Pull request that lowers coverage
- **WHEN** a pull request to `develop` adds production code to `cli` that no test runs
- **THEN** the macOS job of the check fails, naming the coverage rule of `cli` that was violated, and the run keeps the coverage reports

#### Scenario: Pull request that keeps coverage
- **WHEN** a pull request to `develop` passes every test and every module meets its threshold
- **THEN** the check succeeds

#### Scenario: Pull request with a failing test on macOS
- **WHEN** a pull request to `develop` breaks a test that runs on macOS
- **THEN** the macOS job fails naming the test, and the run keeps no coverage reports

### Requirement: Documentation checked on pull requests that touch it
The system SHALL build the documentation site in strict mode and run the changelog hook's tests in CI for every pull request that changes `docs/`, `mkdocs.yml`, `requirements-docs.in`, `requirements-docs.txt`, `scripts/mkdocs/` or `.github/release-notes/`, whatever its base branch, and report the result on the pull request. A warning from the build, including a link to a page or an anchor that does not exist, SHALL fail the check.

#### Scenario: Pull request with a broken anchor
- **WHEN** a pull request edits a page under `docs/` so that it links to a heading that does not exist on the target page
- **THEN** the documentation check fails and its log names the page and the link

#### Scenario: Pull request that breaks the changelog hook
- **WHEN** a pull request changes `scripts/mkdocs/changelog_hook.py` so that one of its tests fails
- **THEN** the documentation check fails

#### Scenario: Pull request with valid documentation
- **WHEN** a pull request changes `docs/` or `.github/release-notes/`, the site builds without warnings and the hook's tests pass
- **THEN** the documentation check succeeds

#### Scenario: Pull request that touches no documentation
- **WHEN** a pull request changes only Kotlin sources
- **THEN** the documentation check does not run

### Requirement: Specs validated in strict mode on pull requests
The system SHALL run `openspec validate --specs --strict` in CI, with the OpenSpec version used locally, for every pull request that changes `openspec/`, whatever its base branch, and report the result on the pull request. Any warning, such as a requirement whose text is longer than 500 characters, SHALL fail the check.

#### Scenario: Pull request with an overlong requirement
- **WHEN** a pull request archives a change that leaves a requirement of `openspec/specs/` with more than 500 characters of text
- **THEN** the documentation check fails and its log names the spec and the requirement

#### Scenario: Pull request with valid specs
- **WHEN** a pull request changes `openspec/` and every spec passes strict validation
- **THEN** the check succeeds

#### Scenario: Pull request that touches no specs or docs
- **WHEN** a pull request changes only Kotlin sources
- **THEN** the documentation check does not run

### Requirement: Pull requests run the ratchet check against their base
On a pull request that runs the test suite, the `Static analysis` job SHALL compare the change with its merge-base with the pull request's base branch and fail when it raises or adds a file length cap or an exception count, or adds an entry to a static analysis baseline. On pushes, where there is no base to compare with, the check SHALL be skipped and say so in the log. A documentation-only pull request runs neither the test suite nor this check.

#### Scenario: Pull request that loosens a cap
- **WHEN** a pull request to an `epic/**` branch raises a file length cap
- **THEN** the `Static analysis` job fails naming the file and both caps, compared with that epic branch

#### Scenario: Base tightened during the run
- **WHEN** another pull request that lowers a cap is merged into `develop` after a run has checked out its commit, or before that run is re-run
- **THEN** the ratchet of that run reports nothing for that cap

#### Scenario: Push to develop
- **WHEN** a commit is pushed to `develop`
- **THEN** the ratchet step is skipped and its log says there is no base branch to compare with

#### Scenario: Documentation-only pull request
- **WHEN** a pull request to `develop` changes only pages under `docs/`
- **THEN** neither the `Static analysis` job nor the ratchet runs

### Requirement: Static analysis runs in its own job
The test workflow SHALL run the static analysis of every module in a `Static analysis` job on Linux, in parallel with the test jobs, and a new finding or a stale baseline entry SHALL fail the check.

#### Scenario: Pull request with a new finding
- **WHEN** a pull request to `develop` adds a function with more parameters than the static analysis allows
- **THEN** the `Static analysis` job of the check fails, naming the file, the line and the rule

#### Scenario: Pull request without findings
- **WHEN** a pull request to `develop` adds no finding and leaves no stale baseline entry
- **THEN** the static analysis step succeeds

#### Scenario: Release
- **WHEN** a release runs the test suite on its release commit
- **THEN** the `Static analysis` job analyses that commit and packaging waits for it

### Requirement: Every pull request gets a tests verdict
The system SHALL report a check named `Tests verdict` on every pull request targeting `develop`, an `epic/**` branch or a `release/**` branch. It SHALL pass only when every job of the test suite passed, or when the suite was skipped because the pull request only changes documentation. In any other case, including a cancelled job or a failure to tell what the pull request changes, it SHALL fail.

#### Scenario: The suite passes
- **WHEN** a pull request changes a Kotlin source and every job of the test suite passes
- **THEN** `Tests verdict` passes

#### Scenario: One job of the suite fails
- **WHEN** the Windows job fails and the others pass
- **THEN** `Tests verdict` fails

#### Scenario: Documentation-only pull request
- **WHEN** a pull request changes only pages under `docs/` that no test reads
- **THEN** `Tests verdict` passes without running the test suite

#### Scenario: The run is cancelled
- **WHEN** the run of a pull request's latest commit is cancelled before the suite ends
- **THEN** `Tests verdict` doesn't pass

#### Scenario: The changed files can't be read
- **WHEN** the job that reads the pull request's changed files fails
- **THEN** the test suite is skipped and `Tests verdict` fails

### Requirement: Pull requests to develop are merged up to date
The repository SHALL only let a pull request into `develop` when its branch contains the latest commit of `develop` and its `Tests verdict` passed. The rule SHALL apply to every pull request, whoever opens it, and SHALL NOT restrict the merge method. Pull requests to `epic/**`, `release/**` and `main` SHALL NOT be held by it.

#### Scenario: Another pull request was merged first
- **WHEN** two pull requests to `develop` have passed and one of them is merged
- **THEN** the other can't be merged until it is updated with `develop` and its `Tests verdict` passes again

#### Scenario: Documentation-only pull request
- **WHEN** a pull request that only changes documentation is up to date with `develop`
- **THEN** it can be merged

#### Scenario: Back-merge of a release
- **WHEN** the pull request that brings a release branch back is up to date with `develop` and its `Tests verdict` passed
- **THEN** it can be merged with a merge commit

#### Scenario: Step of an epic
- **WHEN** a pull request to an `epic/**` branch is behind that branch
- **THEN** the rule of `develop` doesn't stop its merge

### Requirement: Pull requests can't add an action from another publisher
The system SHALL fail the `Tests verdict` of a pull request when a workflow references an action that isn't published by `actions` or `gradle`, even when it is pinned to a commit. Workflows and actions of this repository, referenced by a relative path, SHALL be exempt. The failure SHALL name the file, the line and the reference.

#### Scenario: Pinned action from another publisher
- **WHEN** a pull request adds `uses: vedantmgoyal9/winget-releaser@` followed by a full commit SHA
- **THEN** `Tests verdict` fails and the log names the file, the line and that reference

#### Scenario: Action from an accepted publisher
- **WHEN** a workflow uses `actions/checkout` or `gradle/actions/setup-gradle`
- **THEN** the check passes

#### Scenario: Workflow of this repository
- **WHEN** a workflow calls `./.github/workflows/test-suite.yml`
- **THEN** the check passes

### Requirement: Pull requests can't add an unpinned action
The system SHALL fail the `Tests verdict` of a pull request when a workflow references an external action, whoever publishes it, by anything other than a full commit SHA with its version in a comment on the same line. Workflows and actions of this repository under `.github/` SHALL be exempt. The failure SHALL name the file, the line and the reference.

#### Scenario: Action referenced by tag
- **WHEN** a pull request to `develop` adds `uses: gradle/actions/setup-gradle@v6` to a workflow
- **THEN** `Tests verdict` fails and the log names the file, the line and that reference

#### Scenario: GitHub's own action referenced by tag
- **WHEN** a pull request adds `uses: actions/checkout@v7` to a workflow
- **THEN** `Tests verdict` fails

#### Scenario: Pinned action without its version
- **WHEN** a pull request adds an action by its full commit SHA with no version comment
- **THEN** `Tests verdict` fails

#### Scenario: Pinned action
- **WHEN** a pull request adds an action by its full commit SHA followed by a comment such as `# v7.0.1`
- **THEN** the check passes

#### Scenario: Workflow of this repository
- **WHEN** a workflow calls `./.github/workflows/test-suite.yml`
- **THEN** the check passes

#### Scenario: Local action outside the checked folder
- **WHEN** a pull request adds `uses: ./tools/setup` to a workflow
- **THEN** `Tests verdict` fails, since the actions it uses inside wouldn't be checked

### Requirement: Pull requests can't add a download that accepts plain HTTP
The system SHALL fail the `Tests verdict` of a pull request when a workflow, or a shell or PowerShell script under `.github/` other than the CI checks themselves, runs `curl` without `--proto '=https'` or with another protocol allowed, whether or not it follows redirects and also when the command spans several lines. The failure SHALL name the file and the line.

#### Scenario: Download that follows redirects to HTTP
- **WHEN** a pull request adds `curl -sL -f -o SHA256SUMS "$URL"` to a workflow
- **THEN** `Tests verdict` fails and the log names the file and the line

#### Scenario: Command in several lines
- **WHEN** a `curl` command continues on the next line with a backslash and has `--proto '=https'` on that second line
- **THEN** the check passes

#### Scenario: Restriction overridden
- **WHEN** a `curl` command has `--proto '=https'` and later `--proto '=http,https'`
- **THEN** `Tests verdict` fails

#### Scenario: Two commands on one line
- **WHEN** one line runs two `curl` commands and only one has `--proto '=https'`
- **THEN** `Tests verdict` fails

### Requirement: Release candidates install the winget tool
The `Release candidate` workflow SHALL download, verify and start the same version of the winget tool the release uses, without any secret, and SHALL fail when it can't.

#### Scenario: Version changed without its checksum
- **WHEN** a release branch has a new version of the tool with the previous checksum
- **THEN** the release candidate fails before anything is published

#### Scenario: Tool ready
- **WHEN** the version and the checksum match the official release
- **THEN** the tool prints its version and the job passes

### Requirement: A page a test reads doesn't count as documentation
The system SHALL run the full test suite for a pull request that changes a documentation file a test of the suite reads, which today are `docs/guide/cli.md` and `docs/guide/cli.es.md`. The test suite SHALL fail, naming the file, when a test reads a documentation file that would skip the suite or whose edits wouldn't run that test again, or when a file is kept as an exception and no test reads it.

#### Scenario: Pull request that only changes a page a test reads
- **WHEN** a pull request targeting `develop` changes only `docs/guide/cli.es.md`
- **THEN** the full test suite runs for that pull request

#### Scenario: A test starts reading another page
- **WHEN** a change adds a test that reads a page under `docs/` which isn't one of the exceptions
- **THEN** the test suite fails and names that page

#### Scenario: No test reads an exception any more
- **WHEN** a change removes the last test that reads one of those pages and leaves it as an exception
- **THEN** the test suite fails and names that page
