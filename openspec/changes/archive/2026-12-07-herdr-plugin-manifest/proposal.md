# Proposal

## Why

Herdr's Discord bot builds a plugin card from `integrations/herdr/herdr-plugin.toml`, and Taxilane 1.0 was just announced there. The card is stale. Its `description` lists only part of what a worktree gets from Taxilane, and its `version` (`0.2.0`) has nothing to do with the Taxilane release the plugin calls. Nothing in the release process keeps the manifest in step, so it drifts again with every release.

## What Changes

- Rewrite the manifest's `description` as one English sentence that covers what `taxilane hook herdr` gives a worktree today, without promising more than the hook does: its own Docker Compose project and capped build daemons join the list. The Android emulator and iOS simulator stay out, because the hook doesn't provide them.
- Set the manifest's `version` to Taxilane's current published version (`1.2.0`, the latest `v*` tag), and keep it equal to Taxilane's version from now on.
- The `Release candidate` workflow fails on a `release/X.Y.Z` branch whose manifest `version` isn't `X.Y.Z`, naming both values.
- The release process (`docs/process/release.md` and `release.es.md`) says to bump the manifest's version on `develop` right before cutting `release/X.Y.Z`. Herdr installs and updates the plugin from the default branch (`develop`), and release branches never merge back into `develop`, so a bump made only on the release branch would never reach Herdr users.
- A unit test checks that the manifest's `version` is a plain `X.Y.Z` version.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-integration`: a new requirement that the plugin manifest's version follows Taxilane's release version and its description covers only what the hook does.
- `release-integrity`: a release candidate fails when the Herdr plugin manifest's version doesn't match the release branch's version.

## Impact

- `integrations/herdr/herdr-plugin.toml`
- `.github/workflows/release-candidate.yml`
- `cli/src/test/kotlin/dev/taxilane/cli/HerdrPluginManifestTest.kt`
- `docs/process/release.md`, `docs/process/release.es.md`
- No code or runtime behaviour changes. Existing installs pick up the new card with `herdr plugin update`.
