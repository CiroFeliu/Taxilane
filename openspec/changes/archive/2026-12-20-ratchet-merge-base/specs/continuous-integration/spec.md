## MODIFIED Requirements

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
