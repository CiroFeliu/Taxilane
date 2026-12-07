# Design

## Context

- Herdr reads `integrations/herdr/herdr-plugin.toml` from the repository's default branch, `develop`: `herdr plugin install CiroFeliu/Taxilane/integrations/herdr` records that branch, `herdr plugin update` refetches it, and Herdr's marketplace index tracks the default branch's head. The bot's card in Herdr's Discord comes from the same file.
- Release branches start from `develop`, merge into `main` and never come back to `develop` (`docs/process/branching.md`). A file edited only on `release/X.Y.Z` never reaches `develop`.
- Herdr 0.9.5's plugin docs require `version` but give it no format, and make `description` optional with no length limit.
- The release workflows have no script tests. Their shell steps are inline in the YAML. The manifest already has a Kotlin test (`HerdrPluginManifestTest`) that reads it from the CLI module.

## Goals / Non-Goals

**Goals:**

- The card shows what the plugin really does and the Taxilane version it ships with.
- A forgotten version bump is caught before the release pull request is opened.

**Non-Goals:**

- Changing what `taxilane hook herdr` does, or `min_herdr_version`.
- Having CI write the version into the manifest.
- Tying the manifest to the app's runtime version (`BuildInfo.VERSION`).

## Decisions

### The description says what the hook does, nothing more

New description:

> Provision the worktrees Herdr creates with Taxilane (local files, secrets, reserved ports, environment file, a Docker Compose project of its own and capped build daemons) and delete the merged branch of the ones it removes

What `taxilane hook herdr` does on `worktree.created`, the same as `taxilane provision`:

- It copies the project's local files and secrets and the files `.taxilane.json` and `.worktreeinclude` declare.
- It reserves the declared ports and writes the `envFile` (both only in an approved repository, as today).
- Its provider contributions give the worktree a `COMPOSE_PROJECT_NAME` of its own, with its own ports, and `GRADLE_OPTS`/`MAVEN_OPTS` that cap the Gradle, Kotlin and Maven daemons' memory and idle time.

On `worktree.removed` it only deletes the branch when Git considers it merged.

The Android emulator and the iOS simulator are left out on purpose. Their contributions are on demand: the hook reserves no emulator port, boots nothing and creates no simulator, and the worktree only gets one when a Taxilane command acquires it later. Naming them would promise something the plugin doesn't do. The sentence keeps the current shape (one verb for each event) so the card reads the same.

### Version bumped on `develop`, checked by `Release candidate`

The process bumps the manifest on `develop` right before cutting `release/X.Y.Z`, and `Release candidate` checks it.

- Alternative: bump it on the release branch, like the release title and notes. Rejected: the bump would never reach `develop`, which is what Herdr reads.
- Alternative: have the `Release` workflow commit the bump to `develop` after publishing. Rejected: today only the publishing job writes, and only to the release. Pushing to `develop` needs a token that can bypass branch protection or a pull request a person merges. That's a lot of machinery for one line.
- Trade-off: `develop` shows the new version for the hours between cutting the branch and publishing. The plugin calls whatever `taxilane` is installed, so the number is a label and nothing breaks.

### The check lives in `Release candidate`, not in `Release`

`Release candidate` runs on every push to `release/**`, before the pull request exists. Failing there costs nothing. Failing in `Release`, after the merge, would block a release over a label and force a new release branch. The check is a separate job with a read-only checkout. It runs only when the ref is `refs/heads/release/*`, so manual runs on other branches with version `0.0.0` aren't blocked. It reads `version` with `sed` on the `version = "..."` line, compares it with the version taken from the branch, and fails with both values in the message.

### Tested where the project already tests the manifest

The workflow's inline shell isn't unit tested, like the other release steps. It's checked by the first release branch after merge. `HerdrPluginManifestTest` gains a test that `version` is a plain `X.Y.Z` version, so the check can't be defeated by a malformed value.

## Risks / Trade-offs

- [Someone cuts the release branch before bumping `develop`] → `Release candidate` fails and names both versions. The fix is a pull request to `develop`, and then that one commit is cherry-picked onto the release branch. Merging `develop` into the release branch is not the fix: it would bring in work made after the cut.
- [Herdr starts enforcing a format or length later] → `min_herdr_version` stays put. The plugin link check in `herdr-integration`'s "Manifest accepted by Herdr" scenario catches a rejection.
- [The check doesn't block the merge: `main` has no required checks and `Release` doesn't repeat it] → Accepted. A red `Release candidate` is already a stop signal in the release process, and the worst outcome is a stale label on Herdr's card, fixed by a pull request to `develop`. Making checks required on `main` is a repository setting outside this change.
- [A manifest whose `version` line the check can't read (missing, duplicated)] → The job fails saying it couldn't read a single version, instead of reporting an empty one.
