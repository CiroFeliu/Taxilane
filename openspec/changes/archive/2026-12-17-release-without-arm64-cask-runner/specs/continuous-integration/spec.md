# Spec Delta

## ADDED Requirements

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
