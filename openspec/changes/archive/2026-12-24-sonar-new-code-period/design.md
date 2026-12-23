# Design

## Context

See proposal.md for the motivation.

- The build has no version of its own: `appVersion` is a Gradle property only the packaging workflows pass, and it falls back to `0.0.0`.
- The SonarQube plugin always sends `sonar.projectVersion`. When the root project has no version it sends `unspecified`, so a missing version never shows up as a missing property.
- `integrations/herdr/herdr-plugin.toml` declares the app's version on `develop`. A pull request to `develop` bumps it right before each release branch is cut, and `Release candidate` fails when it isn't the version being released (`docs/process/release.md`).

## Goals / Non-Goals

**Goals:**

- The version changes on `develop` once per release, with no new step in the release process.

**Non-Goals:**

- Turning the quality gate green: the known findings are handled by the Sonar reviews.
- Changing the new code definition, which stays `previous_version` in SonarQube Cloud.

## Decisions

### The version is read from the Herdr plugin's manifest

It is the only place on `develop` that holds the app's version, and a release can't go out with it wrong.
It changes when the release branch is cut, so the new code period holds what was merged for the next version.
The build reads it lazily, only when the `sonar` task is configured, so other builds never open the file.

Discarded:

- `appVersion`: `develop` would send `0.0.0` in every analysis, and passing it from `quality.yml` needs a source for the value anyway.
- The latest Git tag: the pull request check clones without tags, and a release's tag isn't always an ancestor of `develop`.
- The newest file in `.github/release-notes/`: it reaches `develop` with a back-merge that can land days after the release (1.3.0's did a day later).
- A new version file: one more place to bump on each release.

### An unreadable version is left to the check

When the manifest has no `X.Y.Z` version, the property isn't set and the plugin sends `unspecified`. `sonarConfigCheck` fails unless the version is `X.Y.Z`, which covers both a missing property and the plugin's fallback.
Failing while configuring would stop the analysis on `develop` for a problem that only affects the new code period.
The manifest is added to the workflow's path filter, so a pull request that breaks its version runs the check.

### Only coverage leaves `.github/` out

`sonar.coverage.exclusions` is `.github/**`. `sonar.exclusions` would also hide the security findings on workflows and scripts, which are worth keeping.

### Barrier

The extended `sonarConfigCheck` is the barrier for the version. The coverage exclusion has none: losing it only changes an informative figure.

## Risks / Trade-offs

- [The period can only be seen starting again at the next release] → The dump shows the version now, and the pull request says that criterion is pending.
- [The first analysis after merging changes the version from `unspecified` to the current one, so the period starts there and not at that version's release] → Accepted: it corrects itself at the next release.
- [The Herdr manifest moves or goes away] → The check fails on that pull request, since the manifest is in its path filter.
