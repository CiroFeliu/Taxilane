# Spec Delta

## MODIFIED Requirements

### Requirement: Release jobs hold only the privileges they need
The release workflow SHALL grant no repository write permission by default, SHALL grant `contents: write` only to the jobs that create or publish the release, SHALL NOT persist checkout credentials in jobs that don't push, and SHALL reference every external action by a full commit SHA.

#### Scenario: Build job
- **WHEN** the job that runs Gradle to package an installer runs
- **THEN** its token can't write to the repository and its checkout left no credentials in the Git configuration

#### Scenario: Third-party action
- **WHEN** the workflow uses an action that receives a secret, such as the winget publisher
- **THEN** it is referenced by a 40-character commit SHA

#### Scenario: Action that prepares a build
- **WHEN** a job that builds an installer uses `actions/checkout` or `gradle/actions/setup-gradle`
- **THEN** it is referenced by a 40-character commit SHA

## ADDED Requirements

### Requirement: Release downloads only use HTTPS
The release workflow SHALL download the published checksums and Apple's intermediate certificate only over HTTPS with TLS 1.2 or later, redirects included, and SHALL fail the job when a download would use another protocol.

#### Scenario: Redirect to plain HTTP
- **WHEN** the address of `SHA256SUMS` redirects to an `http` address
- **THEN** the job fails and neither the Homebrew cask nor the Scoop manifest is updated

#### Scenario: Redirect within HTTPS
- **WHEN** the address of `SHA256SUMS` redirects to another `https` address
- **THEN** the checksums are downloaded and the package manifests are updated
