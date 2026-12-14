## ADDED Requirements

### Requirement: Release candidate checks the Herdr plugin version
The `Release candidate` workflow SHALL fail on a push to a `release/X.Y.Z` branch whose Herdr plugin manifest (`integrations/herdr/herdr-plugin.toml`) declares a `version` other than `X.Y.Z`, with a message naming the manifest's version and the expected one. It SHALL skip this check when started by hand on a branch that isn't `release/X.Y.Z`.

#### Scenario: Manifest in step with the release branch
- **WHEN** `release/1.3.0` is pushed and the manifest declares `version = "1.3.0"`
- **THEN** the check passes and the release candidate packages version `1.3.0`

#### Scenario: Manifest left behind
- **WHEN** `release/1.3.0` is pushed and the manifest still declares `version = "1.2.0"`
- **THEN** the release candidate fails with a message naming `1.2.0` and the expected `1.3.0`

#### Scenario: Manual run on another branch
- **WHEN** the workflow is started by hand on `develop` with version `0.0.0`
- **THEN** the plugin version check doesn't run
