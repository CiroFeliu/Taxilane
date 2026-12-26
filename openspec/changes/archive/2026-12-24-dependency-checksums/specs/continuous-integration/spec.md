# Spec Delta

## MODIFIED Requirements

### Requirement: Tests run on every pull request to develop
The system SHALL run the full test suite in CI for every pull request targeting `develop` that changes at least one file other than documentation, and report the result on the pull request. Documentation is the files under `docs/`, `openspec/`, `scripts/mkdocs/` and `.github/release-notes/`, `mkdocs.yml`, `requirements-docs.in`, `requirements-docs.txt` and Markdown files anywhere; no test reads them. Pull requests to `epic/**` and `release/**` branches follow the same rule.

#### Scenario: Pull request with passing tests
- **WHEN** a pull request targeting `develop` is opened or updated and every test passes
- **THEN** the CI check for that pull request succeeds

#### Scenario: Pull request with a failing test
- **WHEN** a pull request targeting `develop` is opened or updated and at least one test fails
- **THEN** the CI check for that pull request fails visibly

#### Scenario: Pull request that only changes documentation
- **WHEN** a pull request targeting `develop` changes only pages under `docs/` and an OpenSpec change
- **THEN** the test suite does not run for that pull request

#### Scenario: Pull request that changes documentation and code
- **WHEN** a pull request targeting `develop` changes a page under `docs/` and a Kotlin source
- **THEN** the full test suite runs for that pull request

#### Scenario: Pull request that turns a source into documentation
- **WHEN** a pull request targeting `develop` only moves a Kotlin source to a page under `docs/`
- **THEN** the full test suite runs for that pull request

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
